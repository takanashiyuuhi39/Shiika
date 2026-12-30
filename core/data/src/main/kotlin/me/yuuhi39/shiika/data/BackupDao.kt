package me.yuuhi39.shiika.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update

internal data class BackupRows(
    val folders: List<Folder>,
    val bookmarks: List<Bookmark>,
    val excerpts: List<Excerpt>,
    val notes: List<Note>,
    val creations: List<Creation>,
)

data class MergeCounts(val inserted: Int, val updated: Int, val skipped: Int)

data class BackupImportStats(
    val folders: MergeCounts,
    val bookmarks: MergeCounts,
    val excerpts: MergeCounts,
    val notes: MergeCounts,
    val cascadedBookmarks: Int,
    val creations: MergeCounts,
) {
    val inserted get() = folders.inserted + bookmarks.inserted + excerpts.inserted + notes.inserted + creations.inserted
    val updated get() = folders.updated + bookmarks.updated + excerpts.updated + notes.updated + creations.updated
    val skipped get() = folders.skipped + bookmarks.skipped + excerpts.skipped + notes.skipped + creations.skipped
}

@Dao
internal abstract class BackupDao {
    @Query("SELECT * FROM folders WHERE owner_user_id = :owner ORDER BY id")
    protected abstract suspend fun folders(owner: String): List<Folder>

    // Include tombstones for replication, but never expose a live orphan.
    @Query("""
        SELECT b.* FROM bookmarks b JOIN folders f ON f.id = b.folder_id
        WHERE b.owner_user_id = :owner AND f.owner_user_id = :owner
          AND (b.deleted_at IS NOT NULL OR (b.deleted_at IS NULL AND f.deleted_at IS NULL))
        ORDER BY b.id
    """)
    protected abstract suspend fun bookmarks(owner: String): List<Bookmark>

    @Query("SELECT * FROM excerpts WHERE owner_user_id = :owner ORDER BY id")
    protected abstract suspend fun excerpts(owner: String): List<Excerpt>

    @Query("SELECT * FROM notes WHERE owner_user_id = :owner ORDER BY id")
    protected abstract suspend fun notes(owner: String): List<Note>

    @Query("SELECT * FROM creations WHERE owner_user_id = :owner ORDER BY id")
    protected abstract suspend fun creations(owner: String): List<Creation>

    @Transaction
    open suspend fun snapshot(owner: String) =
        BackupRows(folders(owner), bookmarks(owner), excerpts(owner), notes(owner), creations(owner))

    @Insert protected abstract suspend fun insert(row: Creation)
    @Update protected abstract suspend fun update(row: Creation)
    @Insert protected abstract suspend fun insert(row: Folder)
    @Insert protected abstract suspend fun insert(row: Bookmark)
    @Insert protected abstract suspend fun insert(row: Excerpt)
    @Insert protected abstract suspend fun insert(row: Note)
    @Update protected abstract suspend fun update(row: Folder)
    @Update protected abstract suspend fun update(row: Bookmark)
    @Update protected abstract suspend fun update(row: Excerpt)
    @Update protected abstract suspend fun update(row: Note)

    @Query("""
        UPDATE bookmarks SET
          deleted_at = (SELECT deleted_at FROM folders WHERE id = bookmarks.folder_id),
          updated_at = max(updated_at, (SELECT updated_at FROM folders WHERE id = bookmarks.folder_id)),
          sync_status = CASE WHEN sync_status = 'SYNCED' THEN 'DIRTY' ELSE sync_status END
        WHERE owner_user_id = :owner AND deleted_at IS NULL AND folder_id IN (
            SELECT id FROM folders WHERE owner_user_id = :owner AND deleted_at IS NOT NULL
        )
    """)
    protected abstract suspend fun cascade(owner: String): Int

    @Query("""
        SELECT EXISTS(SELECT 1 FROM bookmarks b JOIN folders f ON f.id = b.folder_id
            WHERE b.owner_user_id = :owner AND f.owner_user_id = :owner
              AND b.deleted_at IS NULL AND f.deleted_at IS NULL
              AND f.target_type != 'MIXED' AND b.target_type != f.target_type)
    """)
    protected abstract suspend fun hasTypeConflict(owner: String): Boolean

    @Transaction
    open suspend fun merge(owner: String, incoming: BackupRows): BackupImportStats {
        // Repair historical orphans before a newer folder can make them visible.
        var cascaded = cascade(owner)
        val local = snapshot(owner)
        // A legacy tombstone must not delete a live default and cascade into local bookmarks.
        val eligible = incoming.folders.filterNot { row ->
            isDefaultFolderId(row.id) && row.sync.deletedAt != null &&
                local.folders.any { it.id == row.id && it.sync.deletedAt == null }
        }
        val merged = mergeRows(local.folders, eligible, Folder::id, Folder::sync, ::insert, ::update)
        val folders = merged.copy(skipped = merged.skipped + (incoming.folders.size - eligible.size))
        val bookmarks = mergeRows(local.bookmarks, incoming.bookmarks,
            Bookmark::id, Bookmark::sync, ::insert, ::update)
        // A winning folder tombstone dominates even a newer live bookmark.
        cascaded += cascade(owner)
        require(!hasTypeConflict(owner)) { "Incompatible bookmark type" }
        val excerpts = mergeRows(local.excerpts, incoming.excerpts, Excerpt::id, Excerpt::sync, ::insert, ::update)
        val notes = mergeRows(local.notes, incoming.notes, Note::id, Note::sync, ::insert, ::update)
        val creations = mergeRows(local.creations, incoming.creations,
            Creation::id, Creation::sync, ::insert, ::update)
        return BackupImportStats(folders, bookmarks, excerpts, notes, cascaded, creations)
    }

    // Updates are restricted to IDs in the owner's snapshot. A foreign primary
    // key collision on insert aborts the transaction instead of taking ownership.
    private suspend fun <T> mergeRows(
        local: List<T>, incoming: List<T>, id: (T) -> String, sync: (T) -> SyncMetadata,
        insert: suspend (T) -> Unit, update: suspend (T) -> Unit,
    ): MergeCounts {
        val existing = local.associateBy(id)
        var inserted = 0
        var updated = 0
        for (row in incoming) {
            val current = existing[id(row)]
            if (current == null) {
                insert(row)
                inserted++
            } else if (sync(row).updatedAt > sync(current).updatedAt ||
                (sync(row).updatedAt == sync(current).updatedAt &&
                    sync(row).deletedAt != null && sync(current).deletedAt == null)
            ) {
                update(row)
                updated++
            }
        }
        return MergeCounts(inserted, updated, incoming.size - inserted - updated)
    }
}
