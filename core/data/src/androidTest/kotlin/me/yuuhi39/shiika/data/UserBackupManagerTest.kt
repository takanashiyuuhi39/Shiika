package me.yuuhi39.shiika.data

import androidx.room.useWriterConnection
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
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
            for (table in listOf("bookmarks", "folders", "excerpts", "notes")) {
                connection.usePrepared("DELETE FROM $table WHERE owner_user_id=?") {
                    it.bindText(1, auth.userId)
                    it.step()
                }
            }
        }
    }

    private fun JSONObject.row(key: String) = getJSONArray(key).getJSONObject(0)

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
