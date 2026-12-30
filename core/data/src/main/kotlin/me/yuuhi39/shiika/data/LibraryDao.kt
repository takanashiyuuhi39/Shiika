package me.yuuhi39.shiika.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

private const val VISIBLE_BOOKMARKS = """
    SELECT b.* FROM bookmarks b JOIN folders f ON f.id = b.folder_id
    WHERE f.deleted_at IS NULL AND f.owner_user_id = :owner
      AND b.deleted_at IS NULL AND b.owner_user_id = :owner
"""

private const val DELETE_BOOKMARKS = """
    UPDATE bookmarks SET deleted_at = :now, updated_at = :now,
    sync_status = CASE WHEN sync_status = 'SYNCED' THEN 'DIRTY' ELSE sync_status END
    WHERE owner_user_id = :owner AND deleted_at IS NULL
"""

@Dao
internal abstract class LibraryDao {
    @Query("""
        SELECT * FROM creations WHERE owner_user_id = :owner AND deleted_at IS NULL
        AND (:kind IS NULL OR kind = :kind) ORDER BY updated_at DESC, id
    """)
    abstract fun observeCreations(owner: String, kind: CreationKind?): Flow<List<Creation>>

    @Query("SELECT * FROM creations WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL")
    abstract suspend fun creation(id: String, owner: String): Creation?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    protected abstract suspend fun insertCreation(item: Creation): Long

    @Update
    protected abstract suspend fun updateCreation(item: Creation)

    @Transaction
    open suspend fun saveCreation(item: Creation): Boolean {
        if (insertCreation(item) != -1L) return true
        // A collision with a tombstone or another owner must never replace that row.
        val old = creation(item.id, item.sync.ownerUserId)?.sync ?: return false
        updateCreation(item.copy(sync = old.copy(
            updatedAt = maxOf(System.currentTimeMillis(), old.updatedAt + 1),
            syncStatus = if (old.syncStatus == SyncStatus.SYNCED) SyncStatus.DIRTY else old.syncStatus,
        )))
        return true
    }

    @Query("""
        UPDATE creations SET deleted_at = max(:now, updated_at + 1), updated_at = max(:now, updated_at + 1),
        sync_status = CASE WHEN sync_status = 'SYNCED' THEN 'DIRTY' ELSE sync_status END
        WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL
    """)
    abstract suspend fun deleteCreation(id: String, owner: String, now: Long): Int

    @Insert
    abstract suspend fun insert(item: Folder)

    @Query("SELECT * FROM folders WHERE id = :id AND owner_user_id = :owner")
    protected abstract suspend fun folderIncludingDeleted(id: String, owner: String): Folder?

    @Update
    protected abstract suspend fun updateFolder(item: Folder)

    private suspend fun ensureFolder(id: String, type: FolderType, order: Int, owner: String) {
        val old = folderIncludingDeleted(id, owner)
        if (old == null) {
            // A primary-key collision with another owner must abort, never replace their data.
            insert(Folder(id, SyncMetadata(owner), "默认收藏夹", type, order))
            return
        }
        require(old.targetType == type)
        if (old.sync.deletedAt == null && old.sortOrder == order) return
        val now = maxOf(System.currentTimeMillis(), old.sync.updatedAt + 1)
        // Repair pre-R2 orphans before making a tombstoned folder visible again.
        if (old.sync.deletedAt != null) deleteFolderBookmarks(id, owner, now)
        updateFolder(old.copy(sortOrder = order, sync = old.sync.copy(
            updatedAt = now, deletedAt = null,
            syncStatus = if (old.sync.syncStatus == SyncStatus.SYNCED) SyncStatus.DIRTY else old.sync.syncStatus,
        )))
    }

    @Transaction
    open suspend fun ensureDefaultFolders(owner: String) {
        ensureFolder(DEFAULT_POEM_FOLDER_ID, FolderType.POEM, -100, owner)
        ensureFolder(DEFAULT_AUTHOR_FOLDER_ID, FolderType.AUTHOR, -99, owner)
    }

    @Query("SELECT * FROM folders WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL")
    abstract suspend fun folder(id: String, owner: String): Folder?

    @Query("""
        SELECT f.*, count(b.id) AS itemCount FROM folders f
        LEFT JOIN bookmarks b ON b.folder_id = f.id AND b.owner_user_id = :owner AND b.deleted_at IS NULL
        WHERE f.owner_user_id = :owner AND f.deleted_at IS NULL
        GROUP BY f.id ORDER BY f.sort_order, f.created_at, f.id
    """)
    abstract fun observeFolders(owner: String): Flow<List<FolderWithCount>>

    @Query("""
        UPDATE folders SET name = :name, updated_at = :now,
        sync_status = CASE WHEN sync_status = 'SYNCED' THEN 'DIRTY' ELSE sync_status END
        WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL
    """)
    abstract suspend fun renameFolder(id: String, name: String, owner: String, now: Long): Int

    @Query("""
        UPDATE folders SET deleted_at = :now, updated_at = :now,
        sync_status = CASE WHEN sync_status = 'SYNCED' THEN 'DIRTY' ELSE sync_status END
        WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL
    """)
    protected abstract suspend fun markFolderDeleted(id: String, owner: String, now: Long): Int

    @Query(DELETE_BOOKMARKS + " AND folder_id = :id")
    protected abstract suspend fun deleteFolderBookmarks(id: String, owner: String, now: Long)

    @Transaction
    open suspend fun deleteFolder(id: String, owner: String, now: Long): Int {
        val changed = markFolderDeleted(id, owner, now)
        if (changed == 1) deleteFolderBookmarks(id, owner, now)
        return changed
    }

    @Insert
    protected abstract suspend fun insertBookmark(item: Bookmark)

    private suspend fun requireCompatibleFolder(folderId: String, type: BookmarkType, owner: String) {
        val folder = requireNotNull(folder(folderId, owner)) { "Folder unavailable" }
        require(when (folder.targetType) {
            FolderType.MIXED -> true
            FolderType.POEM -> type == BookmarkType.POEM
            FolderType.AUTHOR -> type == BookmarkType.AUTHOR
        }) { "Incompatible bookmark type" }
    }

    @Transaction
    open suspend fun insert(item: Bookmark) {
        requireCompatibleFolder(item.folderId, item.targetType, item.sync.ownerUserId)
        insertBookmark(item)
    }

    @Query(VISIBLE_BOOKMARKS + " AND b.id = :id")
    abstract suspend fun bookmark(id: String, owner: String): Bookmark?

    @Query("SELECT EXISTS(" + VISIBLE_BOOKMARKS +
        " AND b.folder_id = :folderId AND b.target_type = :type AND b.target_id = :targetId)")
    protected abstract suspend fun containsTarget(
        folderId: String, type: BookmarkType, targetId: String, owner: String,
    ): Boolean

    @Transaction
    open suspend fun quickBookmarkToDefault(type: BookmarkType, targetId: String, owner: String): Folder {
        ensureDefaultFolders(owner)
        val folder = checkNotNull(folder(type.defaultId, owner))
        if (!containsTarget(folder.id, type, targetId, owner)) {
            insertBookmark(Bookmark(
                folderId = folder.id, targetType = type, targetId = targetId, sync = SyncMetadata(owner),
            ))
        }
        return folder
    }

    @Query(VISIBLE_BOOKMARKS + " AND b.folder_id = :folderId ORDER BY b.created_at DESC, b.id")
    abstract fun observeBookmarksInFolder(folderId: String, owner: String): Flow<List<Bookmark>>

    @Query(VISIBLE_BOOKMARKS + """
        AND b.target_type = :targetType AND b.target_id = :targetId ORDER BY f.sort_order, f.created_at, b.id
    """)
    abstract fun observeBookmarksForTarget(
        targetType: BookmarkType, targetId: String, owner: String,
    ): Flow<List<Bookmark>>

    @Query(DELETE_BOOKMARKS + " AND id = :id")
    abstract suspend fun deleteBookmark(id: String, owner: String, now: Long): Int

    @Query(DELETE_BOOKMARKS + " AND folder_id = :folderId AND target_type = :targetType AND target_id = :targetId")
    protected abstract suspend fun removeTarget(
        folderId: String, targetType: BookmarkType, targetId: String, owner: String, now: Long,
    ): Int

    @Transaction
    open suspend fun toggleBookmark(
        folderId: String, targetType: BookmarkType, targetId: String, owner: String,
    ): Boolean {
        requireCompatibleFolder(folderId, targetType, owner)
        // One update also clears any duplicates created by older clients.
        if (removeTarget(folderId, targetType, targetId, owner, System.currentTimeMillis()) > 0) return false
        insertBookmark(Bookmark(
            folderId = folderId, targetType = targetType, targetId = targetId,
            sync = SyncMetadata(ownerUserId = owner),
        ))
        return true
    }

    @Insert
    abstract suspend fun insert(item: Excerpt)

    @Query("SELECT * FROM excerpts WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL")
    abstract suspend fun excerpt(id: String, owner: String): Excerpt?

    @Query("""
        SELECT * FROM excerpts WHERE poem_id = :poemId AND owner_user_id = :owner AND deleted_at IS NULL
        ORDER BY paragraph_index, start_offset, created_at, id
    """)
    abstract fun observeExcerptsForPoem(poemId: String, owner: String): Flow<List<Excerpt>>

    @Query("SELECT * FROM excerpts WHERE owner_user_id = :owner AND deleted_at IS NULL ORDER BY created_at DESC, id")
    abstract fun observeAllExcerpts(owner: String): Flow<List<Excerpt>>

    @Query("""
        UPDATE excerpts SET deleted_at = :now, updated_at = :now,
        sync_status = CASE WHEN sync_status = 'SYNCED' THEN 'DIRTY' ELSE sync_status END
        WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL
    """)
    abstract suspend fun deleteExcerpt(id: String, owner: String, now: Long): Int

    @Insert
    abstract suspend fun insert(item: Note)

    @Query("SELECT * FROM notes WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL")
    abstract suspend fun note(id: String, owner: String): Note?

    @Query("""
        SELECT * FROM notes WHERE poem_id = :poemId AND owner_user_id = :owner AND deleted_at IS NULL
        ORDER BY created_at DESC, id
    """)
    abstract fun observeNotesForPoem(poemId: String, owner: String): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE owner_user_id = :owner AND deleted_at IS NULL ORDER BY created_at DESC, id")
    abstract fun observeAllNotes(owner: String): Flow<List<Note>>

    @Query("""
        UPDATE notes SET body = :body, updated_at = :now,
        sync_status = CASE WHEN sync_status = 'SYNCED' THEN 'DIRTY' ELSE sync_status END
        WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL
    """)
    abstract suspend fun updateNoteBody(id: String, body: String, owner: String, now: Long): Int

    @Query("""
        UPDATE notes SET deleted_at = :now, updated_at = :now,
        sync_status = CASE WHEN sync_status = 'SYNCED' THEN 'DIRTY' ELSE sync_status END
        WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL
    """)
    abstract suspend fun deleteNote(id: String, owner: String, now: Long): Int

    @Query("SELECT * FROM wiki_cache WHERE cache_key = :key")
    abstract suspend fun cached(key: String): WikiCache?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertWikiCache(item: WikiCache)
}
