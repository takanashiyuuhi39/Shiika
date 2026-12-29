package me.yuuhi39.shiika.data

import androidx.room.execSQL
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class UserLibraryRepositoryTest {
    private val factory = DatabaseFactory(InstrumentationRegistry.getInstrumentation().targetContext)
    private val auth = object : AuthProvider { override val userId = UUID.randomUUID().toString() }
    private val repo: UserLibraryRepository = LocalUserLibraryRepository(factory, auth)
    private val other = LocalUserLibraryRepository(factory, GuestAuthProvider)
    private val poem = "poem:tang:du_mu:qiu_xi"
    private val sync = SyncMetadata(auth.userId, createdAt = 1, syncStatus = SyncStatus.SYNCED)
    private val folder = Folder(sync = sync, name = "诗选", targetType = FolderType.MIXED)
    private val bookmark = Bookmark(sync = sync, folderId = folder.id, targetType = BookmarkType.POEM, targetId = poem)

    @After
    fun close() = factory.close()

    @Test
    fun folderFlowTracksNamesSortOrderAndActiveCounts() = runBlocking {
        val rows = repo.observeFolders().produceIn(this)
        try {
            withTimeout(5000) {
                assertTrue(rows.receive().isEmpty())
                repo.add(folder)
                assertEquals(FolderWithCount(folder, 0), rows.receive().single())
                assertFalse(other.renameFolder(folder.id, "other"))
                assertTrue(repo.renameFolder(folder.id, "唐诗"))
                val renamed = rows.receive().single().folder
                assertEquals("唐诗", renamed.name)
                assertEquals(SyncStatus.DIRTY, renamed.sync.syncStatus)
                assertTrue(renamed.sync.updatedAt > sync.updatedAt)
                repo.add(bookmark)
                assertEquals(1, rows.receive().single().itemCount)
                assertTrue(repo.deleteBookmark(bookmark.id))
                assertEquals(0, rows.receive().single().itemCount)
                val first = Folder(sync = sync.copy(createdAt = 2), name = "置顶",
                    targetType = FolderType.AUTHOR, sortOrder = -1)
                repo.add(first)
                assertEquals(listOf(first, renamed), rows.receive().map { it.folder })
            }
        } finally {
            rows.cancel()
        }
    }

    @Test
    fun cascadeMarksOnlyActiveOwnedRowsAndHidesHistoricalOrphans() = runBlocking {
        repo.add(folder)
        repo.add(bookmark)
        val second = Bookmark(sync = sync, folderId = folder.id, targetType = BookmarkType.AUTHOR, targetId = "du")
        repo.add(second)
        val deleted = Bookmark(sync = sync.copy(deletedAt = 42), folderId = folder.id,
            targetType = BookmarkType.POEM, targetId = "old")
        repo.add(deleted)
        val foreign = Folder(name = "other", targetType = FolderType.MIXED)
        other.add(foreign)
        val sql = """
            INSERT INTO bookmarks(id, owner_user_id, created_at, updated_at, folder_id, target_type, target_id)
            VALUES (?, ?, 1, 1, ?, 'POEM', ?)
        """
        suspend fun insertDirect(id: String, owner: String, parent: String) {
            factory.user.useWriterConnection { conn ->
                conn.usePrepared(sql) {
                    it.bindText(1, id)
                    it.bindText(2, owner)
                    it.bindText(3, parent)
                    it.bindText(4, poem)
                    it.step()
                }
            }
        }
        val wrongChild = UUID.randomUUID().toString()
        val wrongParent = UUID.randomUUID().toString()
        insertDirect(wrongChild, LOCAL_GUEST, folder.id)
        insertDirect(wrongParent, auth.userId, foreign.id)
        assertEquals(2, repo.observeFolders().first().single().itemCount)
        assertNull(repo.bookmark(wrongChild))
        assertNull(repo.bookmark(wrongParent))
        assertEquals(listOf(bookmark), repo.observeBookmarksForTarget(BookmarkType.POEM, poem).first())
        assertFalse(other.deleteFolder(folder.id))
        assertTrue(repo.deleteFolder(folder.id))
        assertFalse(repo.deleteFolder(folder.id))
        assertFalse(repo.renameFolder(folder.id, "deleted"))
        assertTrue(repo.observeFolders().first().isEmpty())

        factory.user.useReaderConnection { conn ->
            var timestamp = 0L
            for ((table, id) in listOf("folders" to folder.id, "bookmarks" to bookmark.id, "bookmarks" to second.id)) {
                conn.usePrepared("SELECT deleted_at, updated_at, sync_status FROM $table WHERE id=?") {
                    it.bindText(1, id)
                    assertTrue(it.step())
                    assertFalse(it.isNull(0))
                    if (timestamp == 0L) timestamp = it.getLong(0)
                    assertEquals(timestamp, it.getLong(0))
                    assertEquals(timestamp, it.getLong(1))
                    assertEquals("DIRTY", it.getText(2))
                }
            }
            conn.usePrepared("SELECT deleted_at FROM bookmarks WHERE id=?") {
                it.bindText(1, deleted.id)
                assertTrue(it.step())
                assertEquals(42L, it.getLong(0))
                it.reset()
                it.bindText(1, wrongChild)
                assertTrue(it.step())
                assertTrue(it.isNull(0))
            }
        }
        // The FK is satisfied, but the parent is a tombstone.
        val orphan = UUID.randomUUID().toString()
        insertDirect(orphan, auth.userId, folder.id)
        assertNull(repo.bookmark(orphan))
        assertTrue(repo.observeBookmarksInFolder(folder.id).first().isEmpty())
        assertTrue(repo.observeBookmarksForTarget(BookmarkType.POEM, poem).first().isEmpty())
    }

    @Test
    fun failedChildUpdateRollsBackFolderDeletion() = runBlocking {
        repo.add(folder)
        repo.add(bookmark)
        factory.user.useWriterConnection { conn ->
            conn.execSQL("""
                CREATE TRIGGER fail_cascade BEFORE UPDATE OF deleted_at ON bookmarks
                WHEN OLD.id = '${bookmark.id}' BEGIN SELECT RAISE(ABORT, 'blocked'); END
            """)
        }
        try {
            assertTrue(runCatching { repo.deleteFolder(folder.id) }.isFailure)
            assertEquals(folder, repo.folder(folder.id))
            assertEquals(bookmark, repo.bookmark(bookmark.id))
        } finally {
            factory.user.useWriterConnection { it.execSQL("DROP TRIGGER fail_cascade") }
        }
    }

    @Test
    fun toggleValidatesTypeAndSerializesConcurrentChanges() = runBlocking {
        val poems = Folder(sync = sync, name = "诗", targetType = FolderType.POEM)
        val authors = Folder(sync = sync, name = "作者", targetType = FolderType.AUTHOR)
        for (item in listOf(poems, authors, folder)) repo.add(item)
        suspend fun rejected(id: String, type: BookmarkType) {
            val failure = runCatching { repo.toggleBookmark(id, type, poem) }.exceptionOrNull()
            assertTrue(failure is IllegalArgumentException)
        }
        rejected(poems.id, BookmarkType.AUTHOR)
        rejected(authors.id, BookmarkType.POEM)
        rejected("unknown", BookmarkType.POEM)
        assertTrue(repo.toggleBookmark(authors.id, BookmarkType.AUTHOR, "du"))
        assertTrue(repo.toggleBookmark(folder.id, BookmarkType.AUTHOR, "du"))
        assertTrue(repo.toggleBookmark(folder.id, BookmarkType.POEM, poem))
        assertEquals(2, repo.observeBookmarksForTarget(BookmarkType.AUTHOR, "du").first().size)
        assertTrue(repo.deleteFolder(folder.id))
        rejected(folder.id, BookmarkType.POEM)

        val toggles = List(5) { async { repo.toggleBookmark(poems.id, BookmarkType.POEM, poem) } }.awaitAll()
        assertEquals(3, toggles.count { it })
        val saved = repo.observeBookmarksInFolder(poems.id).first().single()
        assertEquals(7, UUID.fromString(saved.id).version())
        assertEquals(auth.userId, saved.sync.ownerUserId)
        assertFalse(repo.toggleBookmark(poems.id, BookmarkType.POEM, poem))
        assertNull(repo.bookmark(saved.id))
        assertTrue(repo.toggleBookmark(poems.id, BookmarkType.POEM, poem))
        assertNotEquals(saved.id, repo.observeBookmarksForTarget(BookmarkType.POEM, poem).first().single().id)
    }

    @Test
    fun excerptsAndNotesAreScopedSortedEditableAndSoftDeleted() = runBlocking {
        val anchor = TextAnchor.from("银烛秋光", 0, 0, 2)
        fun excerpt(time: Long, paragraph: Int, start: Int, id: String = poem) = Excerpt(
            sync = sync.copy(createdAt = time), poemId = id, isTrad = false,
            anchor = TextAnchor.from("银烛秋光", paragraph, start, start + 2),
        )
        val excerpts = listOf(excerpt(4, 0, 0), excerpt(5, 0, 0), excerpt(2, 0, 2), excerpt(3, 1, 0))
        val elsewhere = excerpt(6, 0, 0, "another")
        for (item in excerpts + elsewhere) repo.add(item)
        other.add(Excerpt(poemId = poem, anchor = anchor, isTrad = true))
        assertEquals(excerpts, repo.observeExcerptsForPoem(poem).first())
        assertEquals((excerpts + elsewhere).sortedByDescending { it.sync.createdAt }, repo.observeAllExcerpts().first())
        assertTrue(repo.deleteExcerpt(excerpts.first().id))
        assertEquals(excerpts.drop(1), repo.observeExcerptsForPoem(poem).first())
        assertEquals(4, repo.observeAllExcerpts().first().size)

        val whole = Note(sync = sync, poemId = poem, noteType = NoteType.WHOLE, body = "全诗")
        val annotation = Note(sync = sync.copy(createdAt = 2), poemId = poem,
            noteType = NoteType.ANNOTATION, anchor = anchor, body = "批注")
        val another = Note(sync = sync.copy(createdAt = 3), poemId = "another", noteType = NoteType.WHOLE, body = "另")
        for (item in listOf(whole, annotation, another)) repo.add(item)
        other.add(Note(poemId = poem, noteType = NoteType.WHOLE, body = "other"))
        assertEquals(listOf(annotation, whole), repo.observeNotesForPoem(poem).first())
        assertEquals(listOf(another, annotation, whole), repo.observeAllNotes().first())
        assertFalse(other.updateNoteBody(annotation.id, "other"))
        assertTrue(repo.updateNoteBody(annotation.id, "新批注"))
        val edited = repo.observeNotesForPoem(poem).first().first()
        assertEquals("新批注", edited.body)
        assertEquals(anchor, edited.anchor)
        assertEquals(SyncStatus.DIRTY, edited.sync.syncStatus)
        assertTrue(edited.sync.updatedAt > annotation.sync.updatedAt)
        assertTrue(repo.deleteNote(annotation.id))
        assertFalse(repo.updateNoteBody(annotation.id, "deleted"))
        assertEquals(listOf(whole), repo.observeNotesForPoem(poem).first())
        assertEquals(listOf(another, whole), repo.observeAllNotes().first())
    }

    @Test
    fun summariesHandleEmptyMissingAndRepeatedIdsAcrossBatches() = runBlocking {
        val poetry: PoetryRepository = LocalPoetryRepository(factory)
        assertTrue(poetry.summariesByIds(emptyList()).isEmpty())
        val expected = poetry.browsePoems(PoemFilter()).rows()
        val ids = expected.map { it.id }
        assertEquals(expected.toSet(), poetry.summariesByIds(ids).toSet())
        val large = listOf(ids.first()) + List(1800) { "missing:$it" } + ids
        val actual = poetry.summariesByIds(large)
        assertEquals(expected.size, actual.size)
        assertEquals(expected.toSet(), actual.toSet())
        assertTrue(actual.none { '\n' in it.firstLineSimp || '\n' in it.firstLineTrad })
    }
}
