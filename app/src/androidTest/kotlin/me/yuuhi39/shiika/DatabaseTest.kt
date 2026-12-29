package me.yuuhi39.shiika

import androidx.paging.PagingSource
import androidx.room.execSQL
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.util.UUID
import kotlinx.coroutines.runBlocking
import me.yuuhi39.shiika.data.*
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class DatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val autumn = "poem:tang:du_mu:qiu_xi"
    private val moon = "水调歌头·明月几时有"

    @Test
    fun unigramScopeScriptAndAliases() = runBlocking {
        DatabaseFactory(context).use { factory ->
            val repo: PoetryRepository = LocalPoetryRepository(factory)
            suspend fun titles(text: String, scope: Scope = Scope.ALL): List<String> {
                val page = repo.search(text, scope).load(PagingSource.LoadParams.Refresh(null, 20, false))
                if (page is PagingSource.LoadResult.Error) throw page.throwable
                return (page as PagingSource.LoadResult.Page).data.map { it.titleSimp }
            }
            assertTrue("秋夕" in titles("秋", Scope.TITLE_ONLY))
            assertTrue(moon in titles("月"))
            assertEquals(listOf("秋夕"), titles("天阶"))
            assertEquals(listOf("秋夕"), titles("臥看", Scope.CONTENT_ONLY))
            assertEquals(listOf("登鹳雀楼"), titles("鹳雀", Scope.TITLE_ONLY))
            assertEquals(listOf("登鹳雀楼"), titles("鸛雀", Scope.TITLE_ONLY))
            assertEquals(listOf(moon), titles("東坡樂府", Scope.COLLECTION))
            assertEquals(2, titles("全宋词", Scope.COLLECTION).size)
            assertEquals(listOf(moon), titles("子瞻"))
            assertEquals(listOf(moon), titles("東坡居士"))
            assertEquals(listOf(moon), titles("蘇軾"))
            assertTrue(titles("子瞻", Scope.COLLECTION).isEmpty())
            assertTrue(titles("天阶", Scope.TITLE_ONLY).isEmpty())
            assertTrue(titles("秋夕", Scope.CONTENT_ONLY).isEmpty())
            assertTrue(titles("天阶", Scope.COLLECTION).isEmpty())
            assertTrue(titles("\" OR *").isEmpty())
            assertTrue(titles(" ").isEmpty())
            assertTrue(titles("。！？").isEmpty())
        }
    }

    @Test
    fun stableIdsAnnotationsAndPreface() = runBlocking {
        DatabaseFactory(context).use { factory ->
            val repo = LocalPoetryRepository(factory)
            val poem = checkNotNull(repo.poem("${autumn}_old"))
            assertEquals(autumn, poem.id)
            val qu = checkNotNull(repo.poem("poem:yuan:guan_han_qing:si_kuai_yu_xian_shi_1"))
            val spans = JSONArray(qu.chenziSpansJson!!)
            assertEquals(2, spans.length())
            repeat(spans.length()) {
                val span = spans.getJSONObject(it)
                val text = qu.contentSimp.lines()[span.getInt("paragraph_index")]
                assertEquals("时", text.substring(span.getInt("start_offset"), span.getInt("end_offset")))
            }
            val ci = checkNotNull(repo.poem("poem:song_north:su_shi:shui_diao_ge_tou_ming_yue"))
            assertTrue(ci.prefaceSimp!!.startsWith("丙辰中秋"))
            assertFalse(ci.contentSimp.contains("丙辰中秋"))
            factory.poetry().useReaderConnection { connection ->
                connection.usePrepared("""
                    SELECT paragraph_index,start_offset,end_offset,base_text FROM poem_variants
                    WHERE poem_id = ? AND granularity = 'INLINE'
                """) { rows ->
                    rows.bindText(1, poem.id)
                    val bases = mutableSetOf<String>()
                    while (rows.step()) {
                        val text = poem.contentSimp.lines()[rows.getLong(0).toInt()]
                        val base = text.substring(rows.getLong(1).toInt(), rows.getLong(2).toInt())
                        assertEquals(rows.getText(3), base)
                        bases.add(base)
                    }
                    assertEquals(setOf("天阶", "卧"), bases)
                }
                connection.usePrepared("""
                    SELECT (SELECT count(*) FROM poem_variants WHERE poem_id = ?),
                           (SELECT count(*) FROM featured_lines f JOIN poems p ON f.poem_id=p.id
                            WHERE instr(p.content_simp, f.text_simp)=0)
                """) {
                    it.bindText(1, qu.id)
                    assertTrue(it.step())
                    assertEquals(0L, it.getLong(0))
                    assertEquals(0L, it.getLong(1))
                }
            }
        }
    }

    private suspend fun assertReadOnly(db: PoetryCoreDatabase) {
        db.useWriterConnection { connection ->
            val error = runCatching {
                connection.execSQL("UPDATE poems SET title_simp = title_simp")
            }.exceptionOrNull()
            assertTrue(error.toString(), error?.message?.contains("readonly", ignoreCase = true) == true)
        }
    }

    @Test
    fun singleActiveCoreFullCore() = runBlocking {
        val full = File(context.filesDir, "poetry_full.db")
        check(!full.exists()) { "Test requires a fresh installation" }
        val temp = File.createTempFile("full", ".db", context.filesDir)
        try {
            DatabaseFactory(context).use { factory ->
                val repo = LocalPoetryRepository(factory)
                val core = factory.poetry()
                assertEquals("秋夕", repo.poem(autumn)?.titleSimp)
                assertReadOnly(core)
                context.assets.open("databases/poetry_core.db").use { input ->
                    temp.outputStream().use { input.copyTo(it) }
                }
                BundledSQLiteDriver().open(temp.absolutePath).use {
                    it.execSQL("UPDATE poems SET notes='full-marker' WHERE id='$autumn'")
                }
                Files.move(temp.toPath(), full.toPath(), ATOMIC_MOVE)
                assertEquals("full-marker", repo.poem(autumn)?.notes)
                assertFalse(core.isOpen)
                val active = factory.poetry()
                assertSame(active, factory.poetry())
                assertReadOnly(active)
                assertTrue(full.delete())
                assertNull(repo.poem(autumn)?.notes)
                assertFalse(active.isOpen)
                assertReadOnly(factory.poetry())
            }
        } finally {
            temp.delete()
            full.delete()
        }
    }

    @Test
    fun userIdsAnchorsPersistenceAndTombstones() = runBlocking {
        val text = "前𠮷一二三四五六七明月八九十甲乙丙丁戊后"
        val start = text.indexOf("明月")
        val anchor = TextAnchor.from(text, 1, start, start + 2)
        assertEquals("𠮷一二三四五六七", anchor.prefixContext)
        assertEquals("八九十甲乙丙丁戊", anchor.suffixContext)
        assertEquals("明月", anchor.quotedText)
        val folder = Folder(name = "诗选", targetType = FolderType.POEM)
        val bookmark = Bookmark(folderId = folder.id, targetType = BookmarkType.POEM, targetId = autumn)
        val excerpt = Excerpt(poemId = autumn, anchor = anchor, isTrad = false)
        val note = Note(poemId = autumn, noteType = NoteType.ANNOTATION, anchor = anchor,
            body = "校记", sync = SyncMetadata(syncStatus = SyncStatus.SYNCED))
        val ids = listOf(folder.id, bookmark.id, excerpt.id, note.id)
        assertEquals(4, ids.toSet().size)
        for (id in ids) {
            assertEquals(7, UUID.fromString(id).version())
            assertEquals(2, UUID.fromString(id).variant())
        }
        DatabaseFactory(context).use {
            val library: UserLibraryRepository = LocalUserLibraryRepository(it, GuestAuthProvider)
            library.add(folder)
            library.add(bookmark)
            library.add(excerpt)
            library.add(note)
        }
        DatabaseFactory(context).use { factory ->
            val library = LocalUserLibraryRepository(factory, GuestAuthProvider)
            assertEquals(folder, library.folder(folder.id))
            assertEquals(bookmark, library.bookmark(bookmark.id))
            assertEquals(excerpt, library.excerpt(excerpt.id))
            assertEquals(note, library.note(note.id))
            assertTrue(library.deleteNote(note.id))
            assertFalse(library.deleteNote(note.id))
            assertTrue(library.deleteExcerpt(excerpt.id))
            assertTrue(library.deleteBookmark(bookmark.id))
            assertTrue(library.deleteFolder(folder.id))
            assertNull(library.note(note.id))
            assertNull(library.excerpt(excerpt.id))
            assertNull(library.bookmark(bookmark.id))
            assertNull(library.folder(folder.id))
            factory.user.useReaderConnection { connection ->
                listOf("folders", "bookmarks", "excerpts", "notes").zip(ids).forEach { (table, id) ->
                    connection.usePrepared("""
                        SELECT owner_user_id, sync_status, deleted_at, updated_at, created_at
                        FROM $table WHERE id=?
                    """) {
                        it.bindText(1, id)
                        assertTrue(it.step())
                        assertEquals("local_guest", it.getText(0))
                        assertEquals(if (table == "notes") "DIRTY" else "LOCAL_ONLY", it.getText(1))
                        assertEquals(it.getLong(2), it.getLong(3))
                        assertTrue(it.getLong(2) >= it.getLong(4))
                    }
                }
            }
        }
    }

    @Test
    fun guestCacheAndPrivacyAreOffline() = runBlocking {
        val privacy: PrivacyConsentManager = LocalPrivacyConsentManager()
        var calls = 0
        assertTrue(runCatching { privacy.withConsent { calls++ } }.isFailure)
        assertEquals(0, calls)
        privacy.setConsent(true)
        privacy.withConsent { calls++ }
        assertEquals(1, calls)
        privacy.setConsent(false)
        assertFalse(privacy.consented)
        assertEquals("local_guest", GuestAuthProvider.userId)
        DatabaseFactory(context).use {
            assertNull(LocalEncyclopediaRepository(CacheOnlyProvider(it)).lookup("unavailable"))
        }
    }
}
