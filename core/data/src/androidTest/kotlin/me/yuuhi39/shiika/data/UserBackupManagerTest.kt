package me.yuuhi39.shiika.data

import androidx.room.useWriterConnection
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class UserBackupManagerTest {
    private val db = DatabaseFactory(InstrumentationRegistry.getInstrumentation().targetContext)
    private val auth = object : AuthProvider { override val userId = UUID.randomUUID().toString() }
    private val backups = UserBackupManager(db, auth)
    private val repo = LocalUserLibraryRepository(db, auth)
    private val sync = SyncMetadata(auth.userId, 1, 2, syncStatus = SyncStatus.SYNCED)
    private val folder = Folder(sync = sync, name = "我的诗选", targetType = FolderType.MIXED)
    private val bookmark = Bookmark(sync = sync, folderId = folder.id, targetType = BookmarkType.POEM, targetId = "诗")
    private val anchor = TextAnchor.from("一𠮷二", 3, 1, 3)
    private val excerpt = Excerpt(sync = sync, poemId = "诗", anchor = anchor, isTrad = true)
    private val note = Note(sync = sync, poemId = "诗", noteType = NoteType.ANNOTATION, anchor = anchor, body = "批注\n原文")
    private val deleted = Note(sync = sync.copy(updatedAt = 3, deletedAt = 3),
        poemId = "诗", noteType = NoteType.WHOLE, body = "已删")

    @After fun close() = db.close()

    private suspend fun seed() {
        repo.add(folder)
        repo.add(bookmark)
        repo.add(excerpt)
        repo.add(note)
        repo.add(deleted)
    }

    private suspend fun clearOwner() {
        db.user.useWriterConnection { connection ->
            for (table in listOf("bookmarks", "folders", "excerpts", "notes", "creations")) {
                connection.usePrepared("DELETE FROM $table WHERE owner_user_id=?") {
                    it.bindText(1, auth.userId)
                    it.step()
                }
            }
        }
    }

    private fun JSONObject.row(key: String) = getJSONArray(key).getJSONObject(0)

    @Test fun defaultsAreTransactionalOwnerScopedAndStableAcrossRestore() = runBlocking {
        try {
            val poem = repo.defaultFolderId(BookmarkType.POEM)
            val author = repo.defaultFolderId(BookmarkType.AUTHOR)
            assertEquals("default_folder_poem", poem)
            assertEquals("default_folder_author", author)
            assertTrue(isDefaultFolderId(poem) && isDefaultFolderId(author))
            assertFalse(isDefaultFolderId(folder.id))
            val quick = List(12) { async { repo.quickBookmarkToDefault(BookmarkType.POEM, "诗") } }.awaitAll()
            assertEquals(poem, quick.distinct().single().id)
            assertEquals(author, repo.quickBookmarkToDefault(BookmarkType.AUTHOR, "诗").id)
            val before = backups.exportJson(100)
            repo.ensureDefaultFolders()
            for (id in listOf(poem, author)) assertFalse(repo.deleteFolder(id))
            assertEquals(before, backups.exportJson(100))
            val rows = repo.observeFolders().first()
            assertEquals(listOf(-100, -99), rows.map { it.folder.sortOrder })
            assertEquals(listOf(FolderType.POEM, FolderType.AUTHOR), rows.map { it.folder.targetType })
            assertTrue(rows.all { it.itemCount == 1 && it.folder.name == "默认收藏夹" })
            val other = LocalUserLibraryRepository(db, GuestAuthProvider)
            assertTrue(runCatching { other.ensureDefaultFolders() }.isFailure)
            assertNull(other.folder(poem))
            clearOwner()
            assertEquals(4, backups.importJson(before).inserted)
            assertEquals(4, backups.importJson(before).skipped)
            val stale = JSONObject(before)
            val parent = stale.row("folders")
            parent.put("updatedAt", parent.getLong("updatedAt") + 1).put("deletedAt", 8)
            assertEquals(4, backups.importJson(stale.toString()).skipped)
            parent.put("targetType", "MIXED")
            assertTrue(runCatching { backups.importJson(stale.toString()) }.isFailure)
            repo.quickBookmarkToDefault(BookmarkType.POEM, "诗")
            assertEquals(before, backups.exportJson(100))
            val first = repo.observeBookmarksInFolder(poem).first().single()
            assertTrue(repo.deleteBookmark(first.id))
            repo.quickBookmarkToDefault(BookmarkType.POEM, "诗")
            assertNotEquals(first.id, repo.observeBookmarksInFolder(poem).first().single().id)
        } finally {
            clearOwner()
        }
    }

    @Test fun restoringDefaultDoesNotResurrectHistoricalOrphans() = runBlocking {
        try {
            val id = DEFAULT_POEM_FOLDER_ID
            val original = Folder(id, sync, "默认收藏夹", FolderType.POEM, -100)
            repo.add(original)
            repo.add(bookmark.copy(folderId = id))
            db.user.useWriterConnection { connection ->
                connection.usePrepared("UPDATE folders SET deleted_at=8, updated_at=8 WHERE id=?") {
                    it.bindText(1, id)
                    it.step()
                }
            }
            repo.ensureDefaultFolders()
            val restored = checkNotNull(repo.folder(id))
            assertEquals(original.sync.createdAt, restored.sync.createdAt)
            assertTrue(restored.sync.updatedAt > 8)
            assertEquals(SyncStatus.DIRTY, restored.sync.syncStatus)
            assertNull(repo.bookmark(bookmark.id))
            assertNotNull(db.user.backup().snapshot(auth.userId).bookmarks.single().sync.deletedAt)
            assertEquals(2, repo.observeFolders().first().size)
        } finally {
            clearOwner()
        }
    }

    @Test fun creationCrudFiltersOwnersAndRejectsStaleSaves() = runBlocking {
        val essay = Creation(sync = sync, kind = CreationKind.ESSAY, title = "春", content = "初稿")
        val poem = Creation(sync = sync, kind = CreationKind.POEM, title = "秋", content = "秋风")
        assertTrue(repo.saveCreation(essay))
        assertTrue(repo.saveCreation(poem))
        assertEquals(2, repo.observeCreations().first().size)
        assertEquals(listOf(poem), repo.observeCreations(CreationKind.POEM).first())
        val other = LocalUserLibraryRepository(db, GuestAuthProvider)
        assertNull(other.creation(essay.id))
        assertFalse(other.saveCreation(essay.copy(sync = SyncMetadata())))
        assertFalse(other.deleteCreation(essay.id))
        assertTrue(repo.saveCreation(essay.copy(content = "再改")))
        val edited = checkNotNull(repo.creation(essay.id))
        assertEquals("再改", edited.content)
        assertEquals(sync.createdAt, edited.sync.createdAt)
        assertEquals(SyncStatus.DIRTY, edited.sync.syncStatus)
        assertTrue(repo.deleteCreation(essay.id))
        assertFalse(repo.deleteCreation(essay.id))
        assertFalse(repo.saveCreation(edited))
        assertNull(repo.creation(essay.id))
        assertTrue(repo.observeCreations(CreationKind.ESSAY).first().isEmpty())
        assertNotNull(db.user.backup().snapshot(auth.userId).creations.single { it.id == essay.id }.sync.deletedAt)
    }

    @Test fun v2RestoreLeavesExistingCreationsAlone() = runBlocking {
        seed()
        val legacy = JSONObject(backups.exportJson()).put("schemaVersion", 2)
        legacy.remove("creations")
        clearOwner()
        val essay = Creation(sync = sync, kind = CreationKind.ESSAY, title = "", content = "手记")
        assertTrue(repo.saveCreation(essay))
        assertEquals(5, backups.importJson(legacy.toString()).inserted)
        assertEquals(essay, repo.creation(essay.id))
        assertEquals(note, repo.note(note.id))
        assertEquals(5, backups.importJson(legacy.toString()).skipped)
        legacy.put("schemaVersion", 3)
        assertTrue(runCatching { backups.importJson(legacy.toString()) }.isFailure)
    }

    @Test fun v3CreationRoundTripLwwAndTombstoneTie() = runBlocking {
        val poem = Creation(sync = sync, kind = CreationKind.POEM, title = "题", content = "𠮷\n月",
            cipaiId = "如梦令", rhymeSystem = "CILIN", linkedPoemId = "诗", tagsJson = """["春"]""")
        assertTrue(repo.saveCreation(poem))
        val original = backups.exportJson(100)
        assertEquals(3, JSONObject(original).getInt("schemaVersion"))
        clearOwner()
        assertEquals(1, backups.importJson(original).creations.inserted)
        assertEquals(poem, repo.creation(poem.id))
        assertEquals(original, backups.exportJson(100))
        val newer = JSONObject(original)
        newer.row("creations").put("content", "改").put("updatedAt", 9)
        val live = newer.toString()
        assertEquals(1, backups.importJson(live).updated)
        assertEquals("改", repo.creation(poem.id)?.content)
        newer.row("creations").put("deletedAt", 9)
        assertEquals(1, backups.importJson(newer.toString()).updated)
        assertEquals(1, backups.importJson(live).skipped)
        assertEquals(1, backups.importJson(original).skipped)
        assertNull(repo.creation(poem.id))
        val tombstone = backups.exportJson(100)
        clearOwner()
        assertEquals(1, backups.importJson(tombstone).inserted)
        assertEquals(1, backups.importJson(tombstone).skipped)
        assertEquals(tombstone, backups.exportJson(100))
    }

    @Test fun deterministicExportAndLwwRestoreAllTypesAndTombstones() = runBlocking {
        seed()
        val json = backups.exportJson(100)
        assertEquals(json, backups.exportJson(100))
        clearOwner()
        assertNull(repo.note(note.id))
        assertEquals(5, backups.importJson(json).inserted)
        assertEquals(folder, repo.folder(folder.id))
        assertEquals(bookmark, repo.bookmark(bookmark.id))
        assertEquals(excerpt, repo.excerpt(excerpt.id))
        assertEquals(note, repo.note(note.id))
        assertNull(repo.note(deleted.id))
        assertEquals(json, backups.exportJson(100))
        assertEquals(5, backups.importJson(json).skipped)

        val newer = JSONObject(json)
        newer.row("folders").put("name", "远端").put("updatedAt", 7)
        newer.row("bookmarks").put("updatedAt", 1).put("targetId", "旧")
        newer.row("excerpts").put("updatedAt", 7).put("deletedAt", 7)
        val stats = backups.importJson(newer.toString())
        assertEquals(2, stats.updated)
        assertEquals(3, stats.skipped)
        assertEquals(5, backups.importJson(json).skipped)
        assertEquals("远端", repo.folder(folder.id)?.name)
        assertNull(repo.excerpt(excerpt.id))
        assertEquals(bookmark, repo.bookmark(bookmark.id))
    }

    @Test fun deletedFolderCascadesToLocalAndNewerRemoteBookmarks() = runBlocking {
        seed()
        val backup = JSONObject(backups.exportJson())
        val localOnly = bookmark.copy(id = UUID.randomUUID().toString(), targetId = "另一首")
        repo.add(localOnly)
        backup.row("folders").put("updatedAt", 8).put("deletedAt", 8)
        backup.row("bookmarks").put("updatedAt", 9)
        val stats = backups.importJson(backup.toString())
        assertEquals(2, stats.cascadedBookmarks)
        assertNull(repo.folder(folder.id))
        assertNull(repo.bookmark(bookmark.id))
        assertTrue(repo.observeBookmarksInFolder(folder.id).first().isEmpty())
        val rows = db.user.backup().snapshot(auth.userId).bookmarks
        assertEquals(2, rows.size)
        assertTrue(rows.all { it.sync.deletedAt == 8L && it.sync.syncStatus == SyncStatus.DIRTY })
        assertEquals(9L, rows.single { it.id == bookmark.id }.sync.updatedAt)
        assertEquals(5, backups.importJson(backup.toString()).skipped)
    }

    @Test fun restoringAParentDoesNotReviveHistoricalOrphans() = runBlocking {
        seed()
        val live = JSONObject(backups.exportJson())
        live.row("folders").put("updatedAt", 12)
        db.user.useWriterConnection { connection ->
            connection.usePrepared("UPDATE folders SET deleted_at=8, updated_at=8 WHERE id=?") {
                it.bindText(1, folder.id)
                it.step()
            }
        }
        assertTrue(JSONObject(backups.exportJson()).getJSONArray("bookmarks").length() == 0)
        val stats = backups.importJson(live.toString())
        assertEquals(1, stats.cascadedBookmarks)
        assertNotNull(repo.folder(folder.id))
        assertNull(repo.bookmark(bookmark.id))
        assertEquals(8L, db.user.backup().snapshot(auth.userId).bookmarks.single().sync.deletedAt)
        assertEquals(5, backups.importJson(live.toString()).skipped)
    }

    @Test fun malformedAndCrossOwnerBackupsAreRejectedAndLateFailureRollsBack() = runBlocking {
        seed()
        val original = backups.exportJson(100)
        val backup = JSONObject(original)
        backup.row("folders").put("name", "未提交").put("updatedAt", 8)
        val candidate = backup.toString()
        for (invalid in listOf(
            "$candidate trailing", JSONObject(candidate).put("schemaVersion", 99).toString(),
            JSONObject(candidate).put("ownerUserId", LOCAL_GUEST).toString(),
            JSONObject(candidate).also { it.row("notes").put("updatedAt", "9") }.toString(),
            JSONObject(candidate).also { it.row("notes").put("ownerUserId", LOCAL_GUEST) }.toString(),
            JSONObject(candidate).also { it.row("bookmarks").put("folderId", "missing") }.toString(),
            JSONObject(candidate).also { it.getJSONArray("folders").put(it.row("folders")) }.toString(),
            JSONObject(candidate).also { it.row("excerpts").getJSONObject("anchor").put("endOffset", 2) }.toString(),
        )) {
            assertTrue(runCatching { backups.importJson(invalid) }.exceptionOrNull() is IllegalArgumentException)
        }
        val foreign = Note(poemId = "诗", noteType = NoteType.WHOLE, body = "其他用户")
        val other = LocalUserLibraryRepository(db, GuestAuthProvider)
        other.add(foreign)
        backup.row("notes").put("id", foreign.id)
        assertTrue(runCatching { backups.importJson(backup.toString()) }.isFailure)
        assertEquals(foreign, other.note(foreign.id))
        assertEquals(original, backups.exportJson(100))
    }

    @Test fun webDavUsesBasicAuthAndGatesOptionsPutAndGet() = runBlocking {
        val privacy = LocalPrivacyConsentManager()
        val client = WebDavBackupClient(backups, privacy)
        seed()
        LoopbackServer().use { server ->
            val config = WebDavConfig(server.url, "user", "pass")
            assertEquals(WebDavResult.ConsentRequired, client.testConnection(config))
            assertEquals(WebDavResult.ConsentRequired, client.uploadBackup(config))
            assertEquals(WebDavResult.ConsentRequired, client.restoreBackup(config))
            privacy.setConsent(true)
            assertEquals(WebDavResult.InvalidConfig,
                client.testConnection(WebDavConfig("http://example.org", "u", "p")))
            assertEquals(WebDavResult.InvalidConfig,
                client.uploadBackup(WebDavConfig(server.url, "u", "p", "../other")))
            assertEquals(0, server.requests.get())
            assertEquals(WebDavResult.Success, client.testConnection(config))
            assertTrue(server.requestLine.startsWith("OPTIONS /dav "))
            assertEquals("Basic dXNlcjpwYXNz", server.authorization)
            server.status = 201
            assertEquals(WebDavResult.Success, client.uploadBackup(config))
            assertTrue(server.requestLine.startsWith("PUT /dav/shiika_backup.json "))
            assertEquals(auth.userId, JSONObject(String(server.body)).getString("ownerUserId"))
            clearOwner()
            server.status = 200
            val result = client.restoreBackup(config)
            assertTrue(server.requestLine.startsWith("GET /dav/shiika_backup.json "))
            assertEquals(5, (result as WebDavResult.Restored).stats.inserted)
            assertEquals(note, repo.note(note.id))
            assertEquals(5, (client.restoreBackup(config) as WebDavResult.Restored).stats.skipped)
            server.body = "{}".toByteArray()
            assertEquals(WebDavResult.InvalidBackup, client.restoreBackup(config))
            server.status = 401
            assertEquals(WebDavResult.Unauthorized, client.restoreBackup(config))
            server.status = 404
            assertEquals(WebDavResult.NotFound, client.restoreBackup(config))
            server.status = 503
            assertEquals(WebDavResult.HttpError(503), client.testConnection(config))
        }
        val closed = LoopbackServer().use { it.url }
        assertEquals(WebDavResult.NetworkError, client.testConnection(WebDavConfig(closed, "u", "p")))
    }
}
