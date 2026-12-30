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
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class DatabaseStorageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun userMigrationFromExportedV2RetainsRecordsAndAddsCreations() = runBlocking {
        val name = "migration-2-3.db"
        val schema = context.assets.open("me.yuuhi39.shiika.data.UserDataDatabase/2.json")
            .bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }
        context.deleteDatabase(name)
        try {
            context.openOrCreateDatabase(name, 0, null).use { old ->
                val entities = schema.getJSONArray("entities")
                for (i in 0 until entities.length()) {
                    val entity = entities.getJSONObject(i)
                    fun create(obj: JSONObject) {
                        old.execSQL(obj.getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
                    }
                    create(entity)
                    val indices = entity.optJSONArray("indices") ?: continue
                    for (j in 0 until indices.length()) create(indices.getJSONObject(j))
                }
                val setup = schema.getJSONArray("setupQueries")
                for (i in 0 until setup.length()) old.execSQL(setup.getString(i))
                old.execSQL("INSERT INTO folders(id,name,target_type,sort_order,created_at,updated_at) " +
                    "VALUES('f','旧藏','POEM',0,1,2)")
                old.execSQL("INSERT INTO bookmarks(id,folder_id,target_type,target_id,created_at,updated_at) " +
                    "VALUES('b','f','POEM','诗',1,2)")
                old.version = 2
            }
            DatabaseFactory(context).use { factory ->
                val migrated = factory.openUserDatabase(name)
                try {
                    val dao = migrated.library()
                    assertEquals("旧藏", dao.folder("f", LOCAL_GUEST)?.name)
                    assertEquals("诗", dao.bookmark("b", LOCAL_GUEST)?.targetId)
                    val essay = Creation(kind = CreationKind.ESSAY, title = "新", content = "正文")
                    assertTrue(dao.saveCreation(essay))
                    assertEquals(essay, dao.creation(essay.id, LOCAL_GUEST))
                    assertEquals(3, migrated.openHelper.readableDatabase.version)
                } finally {
                    migrated.close()
                }
            }
        } finally {
            context.deleteDatabase(name)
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
    fun singleActiveCoreFullCoreIncludesBothSongBranches() = runBlocking {
        val full = File(context.filesDir, "poetry_full.db")
        check(!full.exists()) { "Test requires a fresh installation" }
        val temp = File.createTempFile("full", ".db", context.filesDir)
        try {
            DatabaseFactory(context).use { factory ->
                val repo: PoetryRepository = LocalPoetryRepository(factory)
                val core = factory.poetry()
                val original = repo.browsePoems(PoemFilter(dynastyId = "song")).rows()
                assertEquals(172, original.size)
                val originalLine = checkNotNull(repo.featuredLine(0))
                val originalCount = repo.featuredLineCount()
                assertReadOnly(core)
                context.assets.open("databases/poetry_core.db").use { input ->
                    temp.outputStream().use { input.copyTo(it) }
                }
                // Only the temporary full pack moves Li Qingzhao and removes the featured selection.
                BundledSQLiteDriver().open(temp.absolutePath).use {
                    it.execSQL("DELETE FROM featured_lines")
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
                assertEquals(0, repo.featuredLineCount())
                assertNull(repo.featuredLine(Long.MIN_VALUE))
                assertEquals(original.map { it.id }.toSet(), split.map { it.id }.toSet())
                val counts = repo.listDynasties().associate { it.id to it.poemCount }
                assertEquals(172, counts["song"])
                assertEquals(94, counts["song_north"])
                assertEquals(78, counts["song_south"])
                for (branch in listOf("song_north", "song_south")) {
                    assertEquals(split.filter { it.dynastyId == branch },
                        repo.browsePoems(PoemFilter(dynastyId = branch)).rows())
                }
                val li = split.single { it.authorNameSimp == "李清照" }
                assertEquals("song_south", li.dynastyId)
                assertEquals("song_north", split.single { it.authorNameSimp == "苏轼" }.dynastyId)
                assertEquals(li, repo.searchSummaries("易安居士").rows().single())
                assertEquals("full-marker", repo.poemDetail(li.id)?.poem?.notes)
                assertTrue(full.delete())
                assertEquals(originalCount, repo.featuredLineCount())
                assertEquals(originalLine, repo.featuredLine(0))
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
