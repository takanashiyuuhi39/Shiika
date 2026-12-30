package me.yuuhi39.shiika.data

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

enum class PackType(val fileName: String, val builtIn: String) {
    POETRY_FULL("poetry_full.db", "poetry_core.db"),
    DICTIONARY("dict_static.db", "dict_seed.db"),
}

data class PackState(val activeSource: String, val sizeBytes: Long, val installed: Boolean)

sealed interface PackOperationResult {
    data class Installed(val state: PackState, val sha256: String) : PackOperationResult
    data object ConsentRequired : PackOperationResult
    data object InvalidUrl : PackOperationResult
    data object HashMismatch : PackOperationResult
    data object InvalidDatabase : PackOperationResult
    data class HttpError(val status: Int) : PackOperationResult
    data object IoError : PackOperationResult
}

internal class PackStorage(private val databases: DatabaseFactory) {
    private val dir = databases.app.filesDir
    private fun inspect() = PackType.entries.associateWith { type ->
        val file = File(dir, type.fileName)
        if (file.isFile && (type != PackType.POETRY_FULL || file.hasCurrentPoetryVersion())) {
            PackState(type.fileName, file.length(), true)
        } else PackState(type.builtIn, 0, false)
    }

    private val states = MutableStateFlow(inspect())
    val state = states.asStateFlow()

    // Serialize just the commit, never the network transfer or integrity check.
    @Synchronized
    fun publish(type: PackType, temp: File?): PackState {
        val target = File(dir, type.fileName).toPath()
        when {
            type == PackType.POETRY_FULL -> databases.publishPoetry(temp)
            temp == null -> Files.deleteIfExists(target)
            else -> Files.move(temp.toPath(), target, ATOMIC_MOVE)
        }
        states.value = inspect()
        return states.value.getValue(type)
    }
}

class OfflinePackManager(
    private val databases: DatabaseFactory,
    private val privacy: PrivacyConsentManager,
) {
    val state = databases.packs.state
    fun status(type: PackType) = state.value.getValue(type)

    /** Caller owns the input stream. Size in PackState counts installed extension bytes only. */
    suspend fun importPack(
        type: PackType, input: InputStream, expectedSha256: String? = null,
    ): PackOperationResult = operation {
        install(type, input, expectedSha256, null) { _, _ -> }
    }

    suspend fun downloadPack(
        type: PackType, url: String, expectedSha256: String? = null,
        onProgress: (Long, Long?) -> Unit = { _, _ -> },
    ): PackOperationResult = operation {
        if (!privacy.isConsented()) return@operation PackOperationResult.ConsentRequired
        val uri = httpEndpoint(url) ?: return@operation PackOperationResult.InvalidUrl
        privacy.request(uri, { PackOperationResult.ConsentRequired }) { connection ->
            val code = connection.responseCode
            if (code != 200) return@request PackOperationResult.HttpError(code)
            val total = connection.contentLengthLong.takeIf { it >= 0 }
            connection.inputStream.use { install(type, it, expectedSha256, total, onProgress) }
        }
    }

    suspend fun removePack(type: PackType): Boolean = withContext(Dispatchers.IO) {
        try {
            !databases.packs.publish(type, null).installed
        } catch (_: IOException) {
            false
        }
    }

    private suspend inline fun operation(crossinline block: suspend () -> PackOperationResult) =
        withContext(Dispatchers.IO) {
            try {
                block()
            } catch (_: IOException) {
                PackOperationResult.IoError
            }
        }

    private suspend fun install(
        type: PackType, input: InputStream, expected: String?, total: Long?,
        progress: (Long, Long?) -> Unit,
    ): PackOperationResult {
        val temp = File.createTempFile("pack-", ".tmp", databases.app.filesDir)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            var count = 0L
            temp.outputStream().use { output ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(buffer)
                    if (n < 0) break
                    output.write(buffer, 0, n)
                    digest.update(buffer, 0, n)
                    count += n
                    progress(count, total)
                }
                output.fd.sync()
            }
            if (total != null && count != total) return PackOperationResult.IoError
            val sha = digest.digest().joinToString("") { "%02x".format(it) }
            if (expected != null && !sha.equals(expected, ignoreCase = true)) {
                return PackOperationResult.HashMismatch
            }
            if (!validDatabase(temp, type)) return PackOperationResult.InvalidDatabase
            currentCoroutineContext().ensureActive()
            return PackOperationResult.Installed(databases.packs.publish(type, temp), sha)
        } finally {
            temp.delete()
        }
    }
}

private fun SQLiteConnection.scalar(sql: String) =
    prepare(sql).use { if (it.step()) it.getText(0) else null }

private fun validDatabase(file: File, type: PackType): Boolean = try {
    BundledSQLiteDriver().open(file.path, SQLITE_OPEN_READONLY).use { db ->
        if (db.scalar("PRAGMA quick_check") != "ok") return false
        val version = db.scalar("PRAGMA user_version")?.toIntOrNull() ?: return false
        val tables = db.prepare("SELECT name FROM sqlite_master WHERE type='table'").use { rows ->
            buildSet { while (rows.step()) add(rows.getText(0)) }
        }
        when (type) {
            PackType.POETRY_FULL -> {
                // A read-only Room connection cannot create its own identity table.
                if (version != POETRY_VERSION || !tables.containsAll(listOf(
                        "poems", "authors", "poem_fts", "featured_lines", "dynasties", "cipai_info",
                        "collections", "poem_collections", "poem_variants", "poem_commentaries", "author_aliases",
                        "cipai_aliases", "cipai_patterns", "entity_redirects", "room_master_table",
                    ))) return false
                // A stale identity row alone would not reveal a damaged projection.
                db.prepare("""
                    SELECT id, poem_id, kind, source_work, source_author, content_simp, content_trad, sort_order
                    FROM poem_commentaries LIMIT 0
                """).close()
                if (db.scalar("""
                    SELECT 1 FROM poem_commentaries c LEFT JOIN poems p ON p.id=c.poem_id
                    WHERE p.id IS NULL OR c.kind NOT IN ('TITLE_NOTE','COMMENTARY')
                       OR trim(c.source_work)='' OR trim(c.content_simp)='' OR trim(c.content_trad)=''
                    LIMIT 1
                """) != null) return false
                db.prepare("""
                    SELECT p.id, p.author_id, p.title_simp, p.title_trad, p.content_simp,
                           p.content_trad, p.dynasty_id, p.form_category, a.name_simp,
                           a.name_trad, f.id, f.text_simp, f.text_trad
                    FROM poems p JOIN authors a ON a.id=p.author_id
                    JOIN featured_lines f ON f.poem_id=p.id LIMIT 0
                """).close()
                db.prepare("""
                    SELECT poem_id, title_tokens, content_tokens, author_tokens, collection_tokens
                    FROM poem_fts WHERE poem_fts MATCH '月' ORDER BY rank LIMIT 0
                """).close()
                db.scalar("SELECT identity_hash FROM room_master_table WHERE id=42") ==
                    "e52ab895f9169e3aca1751bbe2d55470"
            }
            PackType.DICTIONARY -> {
                if (version < 0 || !tables.containsAll(listOf("moedict_entries", "kangxi_entries"))) return false
                db.prepare("""
                    SELECT id, headword_trad, headword_simp, pinyin, bopomofo, definitions_json
                    FROM moedict_entries LIMIT 0
                """).close()
                db.prepare("""
                    SELECT char_trad, char_simp, radical, strokes, explanation FROM kangxi_entries LIMIT 0
                """).close()
                if ("idiom_entries" in tables) db.prepare(IDIOM_SELECT + " LIMIT 0").close()
                if ("shuowen_entries" in tables) db.prepare(SHUOWEN_SELECT + " LIMIT 0").close()
                if ("shuowen_variants" in tables) {
                    if ("shuowen_entries" !in tables) return false
                    db.prepare(VARIANT_SELECT + " LIMIT 0").close()
                }
                true
            }
        }
    }
} catch (_: android.database.SQLException) {
    false
}
