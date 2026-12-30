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

data class IdiomEntry(
    val headwordTrad: String,
    val headwordSimp: String,
    val pinyin: String?,
    val definition: String,
    val source: String?,
    val sourceText: String?,
    val examples: String?,
    val sourceComment: String?,
    val sourceReference: String?,
    val allusion: String?,
    val citations: String?,
)

data class ShuowenVariant(val charTrad: String?, val charSimp: String?, val explanation: String)

data class ShuowenEntry(
    val charTrad: String,
    val charSimp: String,
    val radical: String?,
    val explanation: String,
    val variants: List<ShuowenVariant> = emptyList(),
)

internal const val IDIOM_SELECT = """
    SELECT headword_trad, headword_simp, pinyin, definition, source, source_text, examples,
           source_comment, source_reference, allusion, citations FROM idiom_entries
"""
internal const val SHUOWEN_SELECT = """
    SELECT char_trad, char_simp, radical, explanation, id FROM shuowen_entries
"""
internal const val VARIANT_SELECT = """
    SELECT char_trad, char_simp, explanation FROM shuowen_variants WHERE entry_id=? ORDER BY id
"""

data class DictionaryLookupResult(
    val query: String,
    val normalizedQuery: String,
    val status: DictionaryStatus,
    val moedictEntries: List<MoedictEntry> = emptyList(),
    val kangxiEntries: List<KangxiEntry> = emptyList(),
    val idiomEntries: List<IdiomEntry> = emptyList(),
    val shuowenEntries: List<ShuowenEntry> = emptyList(),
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

        // Resolve the pack for each lookup and keep all layers on the same read-only handle.
        fun read(file: File, status: DictionaryStatus): DictionaryLookupResult? = try {
            driver.open(file.absolutePath, SQLITE_OPEN_READONLY).use { db ->
                val words = db.words(text, normalized)
                val first = text.codePoints().filter { Character.isIdeographic(it) }.findFirst()
                val single = text.codePointCount(0, text.length) == 1
                val idioms = if (!single && text.isNotEmpty() && db.hasTable("idiom_entries")) {
                    db.queryEntries(IDIOM_SELECT + " WHERE headword_simp=? OR headword_trad=? ORDER BY id",
                        text, normalized) {
                        IdiomEntry(getText(0), getText(1), optionalText(2), getText(3), optionalText(4),
                            optionalText(5), optionalText(6), optionalText(7), optionalText(8),
                            optionalText(9), optionalText(10))
                    }
                } else emptyList()
                val char = if (first.isPresent && (single || (words.isEmpty() && idioms.isEmpty()))) {
                    String(Character.toChars(first.asInt))
                } else null
                val key = char?.let(Unigram::normalize).orEmpty()
                val kangxi = if (char != null) db.characters(char, key) else emptyList()
                val shuowen = if (char != null && db.hasTable("shuowen_entries")) {
                    db.shuowen(char, key)
                } else emptyList()
                DictionaryLookupResult(query, normalized, status, words, kangxi, idioms, shuowen)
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

    private fun SQLiteConnection.hasTable(name: String) =
        prepare("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?").use {
            it.bindText(1, name)
            it.step()
        }

    private fun <T> SQLiteConnection.queryEntries(
        sql: String, text: String, normalized: String, decode: SQLiteStatement.() -> T,
    ): List<T> = prepare(sql).use { row ->
        row.bindText(1, normalized)
        row.bindText(2, text)
        buildList { while (row.step()) add(row.decode()) }
    }

    private fun SQLiteConnection.words(text: String, normalized: String) = queryEntries("""
        SELECT id, headword_trad, headword_simp, pinyin, bopomofo, definitions_json
        FROM moedict_entries WHERE headword_simp = ? OR headword_trad = ? ORDER BY id
    """, text, normalized) {
        val definitions = JSONArray(getText(5))
        MoedictEntry(getText(0), getText(1), getText(2), optionalText(3), optionalText(4),
            List(definitions.length()) { definitions.getString(it) })
    }

    private fun SQLiteConnection.characters(text: String, normalized: String) = queryEntries("""
        SELECT char_trad, char_simp, radical, strokes, explanation
        FROM kangxi_entries WHERE char_simp = ? OR char_trad = ? ORDER BY char_trad
    """, text, normalized) {
        KangxiEntry(getText(0), getText(1), optionalText(2),
            if (isNull(3)) null else getLong(3).toInt(), getText(4))
    }

    private fun SQLiteConnection.shuowen(text: String, normalized: String): List<ShuowenEntry> {
        val variants = hasTable("shuowen_variants")
        val related = if (variants) """
            OR id IN (SELECT entry_id FROM shuowen_variants WHERE char_simp=?1 OR char_trad=?2)
        """ else ""
        return queryEntries(SHUOWEN_SELECT + " WHERE char_simp=?1 OR char_trad=?2 $related ORDER BY id",
            text, normalized) {
            val forms = if (variants) prepare(VARIANT_SELECT).use { row ->
                row.bindText(1, getText(4))
                buildList {
                    while (row.step()) add(ShuowenVariant(row.optionalText(0), row.optionalText(1), row.getText(2)))
                }
            } else emptyList()
            ShuowenEntry(getText(0), getText(1), optionalText(2), getText(3), forms)
        }
    }

    private fun SQLiteStatement.optionalText(index: Int) = if (isNull(index)) null else getText(index)
}
