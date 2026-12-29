package me.yuuhi39.shiika.data

import android.content.Context
import android.database.SQLException
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.driver.bundled.SQLITE_OPEN_READONLY
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

enum class DictionaryStatus { INSTALLED_FULL, INSTALLED_SEED, NOT_INSTALLED }

data class MoedictEntry(
    val id: String,
    val headwordTrad: String,
    val headwordSimp: String,
    val pinyin: String?,
    val bopomofo: String?,
    val definitions: List<String>,
)

data class KangxiEntry(
    val charTrad: String,
    val charSimp: String,
    val radical: String?,
    val strokes: Int?,
    val explanation: String,
)

data class DictionaryLookupResult(
    val query: String,
    val normalizedQuery: String,
    val status: DictionaryStatus,
    val moedictEntries: List<MoedictEntry> = emptyList(),
    val kangxiEntries: List<KangxiEntry> = emptyList(),
)

interface DictionaryRepository {
    suspend fun lookup(query: String): DictionaryLookupResult
}

class LocalDictionaryRepository(
    context: Context,
    private val useSeedAsset: Boolean = true,
) : DictionaryRepository {
    private val app = context.applicationContext
    private val driver = BundledSQLiteDriver()
    private val edges = Regex("""^[\p{P}\p{Z}\s]+|[\p{P}\p{Z}\s]+$""")

    override suspend fun lookup(query: String): DictionaryLookupResult = withContext(Dispatchers.IO) {
        val text = query.replace(edges, "")
        val normalized = Unigram.normalize(text)
        val full = File(app.filesDir, "dict_static.db")
        val seed = File(app.noBackupFilesDir, "dict_seed.db")

        // Resolve the pack for each lookup and keep both layers on the same read-only handle.
        fun read(file: File, status: DictionaryStatus): DictionaryLookupResult? = try {
            driver.open(file.absolutePath, SQLITE_OPEN_READONLY).use { db ->
                val words = db.words(text, normalized)
                val first = text.codePoints().filter { Character.isIdeographic(it) }.findFirst()
                val characters = if (first.isPresent &&
                    (words.isEmpty() || text.codePointCount(0, text.length) == 1)
                ) {
                    val char = String(Character.toChars(first.asInt))
                    db.characters(char, Unigram.normalize(char))
                } else emptyList()
                DictionaryLookupResult(query, normalized, status, words, characters)
            }
        } catch (_: SQLException) {
            null // A pack can disappear between the existence check and open.
        }

        if (full.isFile) read(full, DictionaryStatus.INSTALLED_FULL)?.let { return@withContext it }
        if (useSeedAsset) {
            try {
                installSeed(seed)
                read(seed, DictionaryStatus.INSTALLED_SEED)?.let { return@withContext it }
            } catch (_: IOException) {
                // Asset missing or insufficient space to install it.
            }
        }
        DictionaryLookupResult(query, normalized, DictionaryStatus.NOT_INSTALLED)
    }

    private fun installSeed(seed: File) {
        if (seed.isFile && seed.lastModified() >= File(app.applicationInfo.sourceDir).lastModified()) return
        val temp = File.createTempFile("dict", ".tmp", seed.parentFile)
        try {
            app.assets.open("databases/${seed.name}").use { input ->
                temp.outputStream().use { input.copyTo(it) }
            }
            Files.move(temp.toPath(), seed.toPath(), ATOMIC_MOVE)
        } finally {
            temp.delete()
        }
    }

    private fun SQLiteConnection.words(text: String, normalized: String) = prepare("""
        SELECT id, headword_trad, headword_simp, pinyin, bopomofo, definitions_json
        FROM moedict_entries WHERE headword_simp = ? OR headword_trad = ? ORDER BY id
    """).use { row ->
        row.bindText(1, normalized)
        row.bindText(2, text)
        buildList {
            while (row.step()) {
                val definitions = JSONArray(row.getText(5))
                add(MoedictEntry(
                    row.getText(0), row.getText(1), row.getText(2), row.optionalText(3), row.optionalText(4),
                    List(definitions.length()) { definitions.getString(it) },
                ))
            }
        }
    }

    private fun SQLiteConnection.characters(text: String, normalized: String) = prepare("""
        SELECT char_trad, char_simp, radical, strokes, explanation
        FROM kangxi_entries WHERE char_simp = ? OR char_trad = ? ORDER BY char_trad
    """).use { row ->
        row.bindText(1, normalized)
        row.bindText(2, text)
        buildList {
            while (row.step()) {
                add(KangxiEntry(
                    row.getText(0), row.getText(1), row.optionalText(2),
                    if (row.isNull(3)) null else row.getLong(3).toInt(), row.getText(4),
                ))
            }
        }
    }

    private fun SQLiteStatement.optionalText(index: Int) = if (isNull(index)) null else getText(index)
}
