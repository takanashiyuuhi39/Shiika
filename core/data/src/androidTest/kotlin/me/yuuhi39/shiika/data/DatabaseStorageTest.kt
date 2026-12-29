package me.yuuhi39.shiika.data

import androidx.room.execSQL
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class DatabaseStorageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private suspend fun assertReadOnly(db: PoetryCoreDatabase) {
        db.useWriterConnection { connection ->
            val error = runCatching {
                connection.execSQL("UPDATE poems SET title_simp = title_simp")
            }.exceptionOrNull()
            assertTrue(error.toString(), error?.message?.contains("readonly", ignoreCase = true) == true)
        }
    }

    @Test
    fun singleActiveCoreFullCoreIncludesBothSongBranches() = runBlocking {
        val full = File(context.filesDir, "poetry_full.db")
        check(!full.exists()) { "Test requires a fresh installation" }
        val temp = File.createTempFile("full", ".db", context.filesDir)
        try {
            DatabaseFactory(context).use { factory ->
                val repo: PoetryRepository = LocalPoetryRepository(factory)
                val core = factory.poetry()
                val original = repo.browsePoems(PoemFilter(dynastyId = "song")).rows()
                assertEquals(2, original.size)
                assertReadOnly(core)
                context.assets.open("databases/poetry_core.db").use { input ->
                    temp.outputStream().use { input.copyTo(it) }
                }
                // In the bundled sample both poems are Northern Song. Change only this temporary
                // copy to test a split across both children without reclassifying the source.
                BundledSQLiteDriver().open(temp.absolutePath).use {
                    it.execSQL("""
                        UPDATE poems SET dynasty_id='song_south', notes='full-marker'
                        WHERE id='poem:song:li_qing_zhao:ru_meng_ling_zuo_ye'
                    """)
                }
                Files.move(temp.toPath(), full.toPath(), ATOMIC_MOVE)
                val split = repo.browsePoems(PoemFilter(dynastyId = "song")).rows()
                assertFalse(core.isOpen)
                val active = factory.poetry()
                assertSame(active, factory.poetry())
                assertReadOnly(active)
                assertEquals(listOf("song_north", "song_south"), split.map { it.dynastyId })
                assertEquals(listOf("苏轼", "李清照"), split.map { it.authorNameSimp })
                val counts = repo.listDynasties().associate { it.id to it.poemCount }
                assertEquals(2, counts["song"])
                for (row in split) {
                    assertEquals(1, counts[row.dynastyId])
                    assertEquals(listOf(row), repo.browsePoems(PoemFilter(dynastyId = row.dynastyId)).rows())
                }
                val li = split.last()
                assertEquals(li, repo.searchSummaries("易安居士").rows().single())
                assertEquals("full-marker", repo.poemDetail(li.id)?.poem?.notes)
                assertTrue(full.delete())
                assertNull(repo.poem(li.id)?.notes)
                assertFalse(active.isOpen)
                assertEquals(original, repo.browsePoems(PoemFilter(dynastyId = "song")).rows())
                assertReadOnly(factory.poetry())
            }
        } finally {
            temp.delete()
            full.delete()
        }
    }

    @Test
    fun featuredLinesAreFromBodyAndQuFillerIsNotAVariant() = runBlocking {
        DatabaseFactory(context).use { factory ->
            factory.poetry().useReaderConnection { connection ->
                connection.usePrepared("""
                    SELECT (SELECT count(*) FROM poem_variants WHERE poem_id = ?),
                           (SELECT count(*) FROM featured_lines f JOIN poems p ON f.poem_id=p.id
                            WHERE instr(p.content_simp, f.text_simp)=0)
                """) {
                    it.bindText(1, "poem:yuan:guan_han_qing:si_kuai_yu_xian_shi_1")
                    assertTrue(it.step())
                    assertEquals(0L, it.getLong(0))
                    assertEquals(0L, it.getLong(1))
                }
            }
        }
    }

    @Test
    fun softDeletesKeepTombstonesAndDirtySyncedRows() = runBlocking {
        val poem = "poem:tang:du_mu:qiu_xi"
        val folder = Folder(name = "诗选", targetType = FolderType.POEM)
        val bookmark = Bookmark(folderId = folder.id, targetType = BookmarkType.POEM, targetId = poem)
        val excerpt = Excerpt(poemId = poem, anchor = TextAnchor.from("银烛秋光", 0, 0, 2), isTrad = false)
        val note = Note(poemId = poem, noteType = NoteType.WHOLE, body = "校记",
            sync = SyncMetadata(syncStatus = SyncStatus.SYNCED))
        val ids = listOf(folder.id, bookmark.id, excerpt.id, note.id)
        DatabaseFactory(context).use { factory ->
            val library = LocalUserLibraryRepository(factory, GuestAuthProvider)
            library.add(folder)
            library.add(bookmark)
            library.add(excerpt)
            library.add(note)
            assertTrue(library.deleteNote(note.id))
            assertTrue(library.deleteExcerpt(excerpt.id))
            assertTrue(library.deleteBookmark(bookmark.id))
            assertTrue(library.deleteFolder(folder.id))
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
}
