package me.yuuhi39.shiika

import androidx.paging.PagingSource
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.runBlocking
import me.yuuhi39.shiika.data.*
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
    fun summariesOpenDetailsThroughThePublicContract() = runBlocking {
        DatabaseFactory(context).use { factory ->
            val repo: PoetryRepository = LocalPoetryRepository(factory)
            val page = repo.searchSummaries("子瞻").load(PagingSource.LoadParams.Refresh(null, 10, false))
            if (page is PagingSource.LoadResult.Error) throw page.throwable
            val summary = (page as PagingSource.LoadResult.Page).data.single()
            val detail = checkNotNull(repo.poemDetail(summary.id))
            assertEquals(moon, summary.titleSimp)
            assertEquals(detail.author, repo.authorDetail(summary.authorId)?.author)
            assertEquals(detail.cipai, repo.cipaiDetail(checkNotNull(summary.cipaiId))?.cipai)
            assertTrue(detail.poem.prefaceSimp!!.startsWith("丙辰中秋"))
            assertFalse(detail.poem.contentSimp.contains("丙辰中秋"))
            assertEquals(autumn, repo.poem("${autumn}_old")?.id)
        }
    }

    @Test
    fun userIdsAnchorsPersistenceAndSoftDeletion() = runBlocking {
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
