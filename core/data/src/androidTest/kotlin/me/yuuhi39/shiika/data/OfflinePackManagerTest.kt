package me.yuuhi39.shiika.data

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class OfflinePackManagerTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val factory = DatabaseFactory(context)
    private val repo: PoetryRepository = LocalPoetryRepository(factory)
    private val privacy = LocalPrivacyConsentManager()
    private val manager = OfflinePackManager(factory, privacy)
    private val poetry = PackType.POETRY_FULL
    private val dictionary = PackType.DICTIONARY
    private val id = "poem:tang:du_mu:qiu_xi"

    @After fun clean() {
        runBlocking { manager.removePack(poetry) }
        factory.close()
        PackType.entries.forEach { File(context.filesDir, it.fileName).delete() }
    }

    @Test fun fullDictionaryChecksumAtomicInstallLookupAndFallback() = runBlocking {
        val file = dictionary.fileName
        assumeTrue("Run tools/etl/build_full_dict.py for release verification",
            context.assets.list("")!!.contains(file))
        val sha = context.assets.open("$file.sha256").bufferedReader().use { it.readLine().substringBefore(' ') }
        assertEquals(64, sha.length)
        val repo = LocalReferenceLookupRepository(factory)
        val result = context.assets.open(file).use { manager.importPack(dictionary, it, sha) }
        assertEquals(sha, (result as PackOperationResult.Installed).sha256)
        val installed = File(context.filesDir, file)
        val digest = MessageDigest.getInstance("SHA-256")
        installed.inputStream().use { stream ->
            val buffer = ByteArray(65536)
            while (true) {
                val count = stream.read(buffer)
                if (count == -1) break
                digest.update(buffer, 0, count)
            }
        }
        assertEquals(sha, digest.digest().joinToString("") { "%02x".format(it) })
        assertEquals(PackOperationResult.HashMismatch, context.assets.open("databases/dict_seed.db").use {
            manager.importPack(dictionary, it, sha)
        })
        val idiom = repo.lookup("一毛不拔").dictionary.idiomEntries.single()
        assertTrue(idiom.source!!.contains("孟子"))
        assertTrue(idiom.sourceText!!.isNotBlank())
        assertTrue(idiom.examples!!.isNotBlank())
        assertTrue(idiom.definition.isNotBlank())
        assertTrue(idiom.pinyin!!.isNotBlank())
        val wind = repo.lookup("风").dictionary
        assertEquals(DictionaryStatus.INSTALLED_FULL, wind.status)
        assertTrue(wind.moedictEntries.isNotEmpty())
        assertTrue(wind.kangxiEntries.any { it.charTrad == "風" })
        assertEquals("風", wind.shuowenEntries.single().radical)
        assertTrue(wind.shuowenEntries.single().explanation.isNotBlank())
        val parent = repo.lookup("弌").dictionary.shuowenEntries.single { it.charTrad == "一" }
        assertTrue(parent.variants.any { it.charTrad == "弌" && it.explanation.isNotBlank() })
        assertTrue(manager.removePack(dictionary))
        assertEquals(DictionaryStatus.INSTALLED_SEED, repo.lookup("风").dictionary.status)
    }

    private suspend fun install(sql: String, type: PackType = poetry): PackOperationResult {
        val file = File.createTempFile("fixture", ".db", context.cacheDir)
        try {
            context.assets.open("databases/${type.builtIn}").use { input ->
                file.outputStream().use { input.copyTo(it) }
            }
            BundledSQLiteDriver().open(file.path).use { it.execSQL(sql) }
            return file.inputStream().use { manager.importPack(type, it) }
        } finally {
            file.delete()
        }
    }

    private suspend fun activate(marker: String) {
        val result = install("UPDATE poems SET notes='$marker' WHERE id='$id'")
        assertTrue(result.toString(), result is PackOperationResult.Installed)
        assertEquals(marker, repo.poem(id)?.notes)
    }

    @Test fun concurrentReadersAndPagingSurviveCoreFullReplacementAndRemoval() = runBlocking {
        withTimeout(90_000) {
            val reads = AtomicInteger()
            val original = repo.poem(id)
            val jobs = List(4) { worker ->
                launch(Dispatchers.Default) {
                    while (isActive) {
                        if (worker % 2 == 0) {
                            assertEquals(id, repo.poemDetail(id)?.poem?.id)
                        } else {
                            val source = repo.browsePoems(PoemFilter())
                            when (val page = source.load(PagingSource.LoadParams.Refresh(null, 12, false))) {
                                is PagingSource.LoadResult.Error -> throw page.throwable
                                is PagingSource.LoadResult.Invalid -> Unit
                                is PagingSource.LoadResult.Page -> assertTrue(page.data.isNotEmpty())
                            }
                        }
                        reads.incrementAndGet()
                    }
                }
            }
            try {
                repeat(2) { round ->
                    val core = repo.search("月")
                    activate("A")
                    assertTrue(core.invalid)
                    val full = repo.searchSummaries("月")
                    val old = File(context.filesDir, poetry.fileName).canonicalFile
                    val entered = CompletableDeferred<Unit>()
                    val resume = CompletableDeferred<Unit>()
                    val pending = async(Dispatchers.IO) {
                        factory.read {
                            entered.complete(Unit)
                            resume.await()
                            find(id)?.notes
                        }
                    }
                    entered.await()
                    val before = reads.get()
                    try {
                        activate("B")
                        assertTrue(full.invalid)
                        assertTrue(old.isFile)
                    } finally {
                        resume.complete(Unit)
                    }
                    assertEquals("A", pending.await())
                    assertTrue(full.load(PagingSource.LoadParams.Refresh(null, 5, false))
                        is PagingSource.LoadResult.Invalid)
                    val source = repo.browsePoems(PoemFilter())
                    assertTrue(manager.removePack(poetry))
                    assertTrue(source.invalid)
                    assertEquals(original, repo.poem(id))
                    assertEquals((round + 1) * 3L, repo.libraryGeneration.value)
                    assertTrue(reads.get() > before)
                    assertEquals(poetry.builtIn, manager.status(poetry).activeSource)
                }
            } finally {
                jobs.forEach { it.cancel() }
                jobs.forEach { it.join() }
            }
            val dir = File(context.noBackupFilesDir, "poetry-readers")
            assertTrue("$dir -> ${dir.canonicalPath}: ${dir.list()?.toList()}", dir.listFiles().orEmpty().isEmpty())
        }
    }

    @Test fun pagerAutomaticallyRebuildsAndInstalledGenerationSurvivesReopen() = runBlocking {
        withTimeout(30_000) {
            val pages = Channel<PagingSource<Int, PoemSummary>>(Channel.UNLIMITED)
            val collection = launch {
                Pager(PagingConfig(pageSize = 10)) {
                    repo.searchSummaries("月").also { pages.trySend(it) }
                }.flow.take(4).collect {}
            }
            val original = pages.receive()
            activate("first")
            val first = pages.receive()
            assertTrue(original.invalid)
            activate("second")
            val second = pages.receive()
            assertTrue(first.invalid)
            assertFalse(second.invalid)
            DatabaseFactory(context).use { reopened ->
                assertEquals("second", LocalPoetryRepository(reopened).poem(id)?.notes)
                val state = OfflinePackManager(reopened, privacy).status(poetry)
                assertTrue(state.installed && state.sizeBytes > 0)
            }
            assertTrue(manager.removePack(poetry))
            assertFalse(pages.receive().invalid)
            assertTrue(second.invalid)
            collection.join()
        }
    }

    @Test fun invalidInputsNeverReplaceTheActiveLibrary() = runBlocking {
        activate("intact")
        val source = repo.search("月")
        val corrupt = ByteArray(512) { 1 }
        assertEquals(PackOperationResult.InvalidDatabase, manager.importPack(poetry, corrupt.inputStream()))
        assertEquals(PackOperationResult.HashMismatch,
            manager.importPack(poetry, corrupt.inputStream(), "0".repeat(64)))
        assertEquals(PackOperationResult.InvalidDatabase, install("DROP TABLE featured_lines"))
        assertEquals(PackOperationResult.InvalidDatabase, install("PRAGMA user_version = 2"))
        assertEquals(PackOperationResult.InvalidDatabase, install("DROP TABLE poem_commentaries"))
        assertEquals(PackOperationResult.InvalidDatabase, install("UPDATE poem_commentaries SET kind='OTHER'"))
        assertEquals(PackOperationResult.InvalidDatabase, install("UPDATE poem_commentaries SET source_work=''"))
        assertEquals(PackOperationResult.InvalidDatabase, install("ALTER TABLE poem_commentaries RENAME COLUMN kind TO x"))
        assertEquals(PackOperationResult.InvalidDatabase, install("PRAGMA user_version = 1"))
        assertEquals(PackOperationResult.InvalidDatabase, install("ALTER TABLE poems RENAME COLUMN title_simp TO x"))
        assertEquals(PackOperationResult.InvalidDatabase, install("DROP TABLE kangxi_entries", dictionary))
        assertFalse(source.invalid)
        assertEquals(1L, repo.libraryGeneration.value)
        assertEquals("intact", repo.poem(id)?.notes)
        assertFalse(context.filesDir.listFiles().orEmpty().any { it.name.startsWith("pack-") })
    }

    @Test fun staleStaticCopiesFallBackToBundledV3WithoutWritingTheOldPack() = runBlocking {
        val full = File(context.filesDir, poetry.fileName)
        val core = File(context.noBackupFilesDir, poetry.builtIn)
        context.assets.open("databases/${poetry.builtIn}").use { input ->
            full.outputStream().use { input.copyTo(it) }
        }
        BundledSQLiteDriver().open(full.path).use {
            it.execSQL("DROP TABLE poem_commentaries")
            it.execSQL("PRAGMA user_version=2")
        }
        full.copyTo(core, overwrite = true)
        DatabaseFactory(context).use { fresh ->
            assertFalse(OfflinePackManager(fresh, privacy).status(poetry).installed)
            assertEquals(2, LocalPoetryRepository(fresh).commentaries("poem:pre_qin:anonymous:tao_yao").size)
            assertTrue(core.hasCurrentPoetryVersion())
            assertFalse(full.hasCurrentPoetryVersion())
        }
    }

    @Test fun realPoetryPackChecksumSearchAndFallback() = runBlocking {
        val file = poetry.fileName
        assumeTrue("Run tools/etl/build_full_poetry.py for release verification", file in context.assets.list("")!!)
        val sha = context.assets.open("$file.sha256").bufferedReader().use { it.readLine().substringBefore(' ') }
        val original = repo.poemDetail("poem:pre_qin:anonymous:tao_yao")
        val source = repo.search("月")
        val generation = repo.libraryGeneration.value
        val result = context.assets.open(file).use { manager.importPack(poetry, it, sha) }
        assertEquals(sha, (result as PackOperationResult.Installed).sha256)
        assertTrue(source.invalid)
        assertEquals(generation + 1, repo.libraryGeneration.value)
        assertEquals(original, repo.poemDetail("poem:pre_qin:anonymous:tao_yao"))
        assertTrue(repo.listFormCategories().sumOf { it.poemCount } > 300000)
        assertTrue(repo.searchSummaries("秦川雄帝宅").rows().isNotEmpty())
        val travel = repo.searchSummaries("商山早行", Scope.TITLE_ONLY).rows().single { it.authorNameSimp == "温庭筠" }
        assertTrue(repo.commentaries(travel.id).any { it.sourceWork == "六一诗话" && it.sourceAuthor == "宋·欧阳修" })
        assertTrue(repo.searchSummaries("对酒当歌人生几何").rows().any { it.authorNameSimp == "曹操" })
        assertTrue(repo.searchSummaries("山一程水一程").rows().any { it.authorNameSimp == "纳兰性德" })
        val fullSource = repo.search("月")
        assertTrue(manager.removePack(poetry))
        assertTrue(fullSource.invalid)
        assertEquals(generation + 2, repo.libraryGeneration.value)
        assertNull(repo.poemDetail(travel.id))
        assertEquals(1414, repo.listFormCategories().sumOf { it.poemCount })
    }

    @Test fun streamedPoetryDownloadAndRollbackPreserveUserData() = runBlocking {
        val library = LocalUserLibraryRepository(factory, GuestAuthProvider)
        val note = Note(poemId = id, noteType = NoteType.WHOLE, body = "保留")
        library.add(note)
        val original = repo.poem(id)
        activate("local")
        privacy.setConsent(true)
        LoopbackServer().use { server ->
            server.body = "broken".toByteArray()
            assertEquals(PackOperationResult.InvalidDatabase, manager.downloadPack(poetry, server.url))
            assertEquals("local", repo.poem(id)?.notes)
            val old = repo.search("月")
            server.body = context.assets.open("databases/poetry_core.db").use { it.readBytes() }
            var chunks = 0
            val result = manager.downloadPack(poetry, server.url) { _, _ -> chunks++ }
            assertTrue(result is PackOperationResult.Installed)
            assertTrue(chunks > 1 && old.invalid)
            assertEquals(original, repo.poem(id))
            assertEquals(note, library.note(note.id))
            assertTrue(manager.removePack(poetry))
            assertFalse(File(context.filesDir, poetry.fileName).exists())
            assertEquals(note, library.note(note.id))
        }
    }

    @Test fun loopbackDownloadIsGatedVerifiedAndReversible() = runBlocking {
        LoopbackServer().use { server ->
            val repo = LocalDictionaryRepository(context)
            server.body = context.assets.open("databases/dict_seed.db").use { it.readBytes() }
            val hash = MessageDigest.getInstance("SHA-256").digest(server.body).joinToString("") { "%02x".format(it) }
            assertEquals(PackOperationResult.ConsentRequired, manager.downloadPack(dictionary, server.url))
            privacy.setConsent(true)
            assertEquals(PackOperationResult.InvalidUrl, manager.downloadPack(dictionary, "http://example.org"))
            assertEquals(0, server.requests.get())
            assertEquals(PackOperationResult.HashMismatch, manager.downloadPack(dictionary, server.url, "bad"))
            var size = 0L
            val result = manager.downloadPack(dictionary, server.url, hash) { done, total ->
                assertEquals(server.body.size.toLong(), total)
                assertTrue(done > size)
                size = done
            }
            assertTrue(result.toString(), result is PackOperationResult.Installed)
            assertEquals(server.body.size.toLong(), size)
            assertEquals(PackState(dictionary.fileName, size, true), manager.state.value[dictionary])
            assertEquals(DictionaryStatus.INSTALLED_FULL, repo.lookup("明月").status)
            assertEquals(0L, factory.libraryGeneration.value)
            assertTrue(manager.removePack(dictionary))
            assertFalse(manager.status(dictionary).installed)
            assertEquals(DictionaryStatus.INSTALLED_SEED, repo.lookup("明月").status)
        }
    }
}
