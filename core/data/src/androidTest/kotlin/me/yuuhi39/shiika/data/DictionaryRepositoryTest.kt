package me.yuuhi39.shiika.data

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DictionaryRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repo: DictionaryRepository = LocalDictionaryRepository(context)

    @Test fun aggregateResolvesAliasesAndOldTwoTableSeed() = runBlocking {
        DatabaseFactory(context).use { factory ->
            val reference: ReferenceLookupRepository = LocalReferenceLookupRepository(factory)
            val author = reference.lookup("「東坡」").authors.single()
            assertEquals("苏轼", author.author.nameSimp)
            assertTrue(author.aliases.any { it.aliasSimp == "子瞻" })
            assertEquals(author, reference.lookup("苏轼").authors.single())
            val tune = reference.lookup("憶仙姿").cipai.single()
            assertEquals("如梦令", tune.cipai.canonicalNameSimp)
            assertEquals(7, tune.variantCount)
            assertTrue(tune.aliases.any { it.aliasSimp == "宴桃源" })
            assertEquals(tune, reference.lookup("如夢令").cipai.single())
            val seed = reference.lookup("風").dictionary
            assertTrue(seed.kangxiEntries.isNotEmpty())
            assertTrue(seed.shuowenEntries.isEmpty())
            assertTrue(reference.lookup("一毛不拔").dictionary.idiomEntries.isEmpty())
            assertTrue(reference.lookup("春风").dictionary.moedictEntries.isNotEmpty())
        }
    }

    @Test
    fun seedMatchesExactWordsAcrossScriptsAndPunctuation() = runBlocking {
        for ((trad, simp) in listOf("宮闕" to "宫阙", "銀燭" to "银烛", "流螢" to "流萤", "明月" to "明月")) {
            val input = "  「$trad」！\n"
            val result = repo.lookup(input)
            assertEquals(DictionaryStatus.INSTALLED_SEED, result.status)
            assertEquals(input, result.query)
            assertEquals(simp, result.normalizedQuery)
            assertEquals(repo.lookup(simp).moedictEntries, result.moedictEntries)
            val word = result.moedictEntries.single()
            assertEquals(trad, word.headwordTrad)
            assertEquals(simp, word.headwordSimp)
            assertFalse(word.pinyin.isNullOrBlank())
            assertFalse(word.bopomofo.isNullOrBlank())
            assertTrue(word.definitions.single().isNotBlank())
            assertTrue(result.kangxiEntries.isEmpty())
        }
        assertTrue(repo.lookup("明，月").moedictEntries.isEmpty())
        assertTrue(File(context.noBackupFilesDir, "dict_seed.db").isFile)
    }

    @Test
    fun singleCharacterAndFirstIdeographFallback() = runBlocking {
        val wind = repo.lookup("風")
        assertEquals("风", wind.moedictEntries.single().headwordSimp)
        val kangxi = wind.kangxiEntries.single()
        assertEquals("風", kangxi.charTrad)
        assertEquals("风", kangxi.charSimp)
        assertEquals(9, kangxi.strokes)
        assertTrue(kangxi.explanation.isNotBlank())
        assertEquals(wind.kangxiEntries, repo.lookup("风").kangxiEntries)
        val fallback = repo.lookup("123風雨")
        assertTrue(fallback.moedictEntries.isEmpty())
        assertEquals(wind.kangxiEntries, fallback.kangxiEntries)
        assertTrue(repo.lookup("𠮷風").kangxiEntries.isEmpty())
        assertTrue(repo.lookup(" 。！？ ").kangxiEntries.isEmpty())
    }

    @Test
    fun fullPackageTakesPrecedenceUntilRemoved() = runBlocking {
        val full = File(context.filesDir, "dict_static.db")
        check(!full.exists())
        val original = repo.lookup("明月")
        assertEquals(DictionaryStatus.INSTALLED_SEED, original.status)
        val temp = File.createTempFile("full", ".db", context.filesDir)
        try {
            File(context.noBackupFilesDir, "dict_seed.db").copyTo(temp, overwrite = true)
            BundledSQLiteDriver().open(temp.absolutePath).use {
                it.execSQL("""UPDATE moedict_entries SET definitions_json='["full"]' WHERE headword_simp='明月'""")
            }
            Files.move(temp.toPath(), full.toPath(), ATOMIC_MOVE)
            val result = repo.lookup("明月")
            assertEquals(DictionaryStatus.INSTALLED_FULL, result.status)
            assertEquals(listOf("full"), result.moedictEntries.single().definitions)
            assertEquals(result, LocalDictionaryRepository(context, useSeedAsset = false).lookup("明月"))
            assertTrue(full.delete())
            assertEquals(original, repo.lookup("明月"))
        } finally {
            temp.delete()
            full.delete()
        }
    }

    @Test
    fun disabledSeedIgnoresPreviouslyInstalledCopy() = runBlocking {
        assertEquals(DictionaryStatus.INSTALLED_SEED, repo.lookup("月").status)
        val missing = LocalDictionaryRepository(context, useSeedAsset = false).lookup(" 風。")
        assertEquals(DictionaryStatus.NOT_INSTALLED, missing.status)
        assertEquals("风", missing.normalizedQuery)
        assertTrue(missing.moedictEntries.isEmpty())
        assertTrue(missing.kangxiEntries.isEmpty())
    }
}
