package me.yuuhi39.shiika.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
internal interface LibraryDao {
    @Insert
    suspend fun insert(item: Folder)

    @Query("SELECT * FROM folders WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL")
    suspend fun folder(id: String, owner: String): Folder?

    @Query("""
        UPDATE folders SET deleted_at = :now, updated_at = :now,
        sync_status = CASE WHEN sync_status = 'SYNCED' THEN 'DIRTY' ELSE sync_status END
        WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL
    """)
    suspend fun deleteFolder(id: String, owner: String, now: Long): Int

    @Insert
    suspend fun insert(item: Bookmark)

    @Query("SELECT * FROM bookmarks WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL")
    suspend fun bookmark(id: String, owner: String): Bookmark?

    @Query("""
        UPDATE bookmarks SET deleted_at = :now, updated_at = :now,
        sync_status = CASE WHEN sync_status = 'SYNCED' THEN 'DIRTY' ELSE sync_status END
        WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL
    """)
    suspend fun deleteBookmark(id: String, owner: String, now: Long): Int

    @Insert
    suspend fun insert(item: Excerpt)

    @Query("SELECT * FROM excerpts WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL")
    suspend fun excerpt(id: String, owner: String): Excerpt?

    @Query("""
        UPDATE excerpts SET deleted_at = :now, updated_at = :now,
        sync_status = CASE WHEN sync_status = 'SYNCED' THEN 'DIRTY' ELSE sync_status END
        WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL
    """)
    suspend fun deleteExcerpt(id: String, owner: String, now: Long): Int

    @Insert
    suspend fun insert(item: Note)

    @Query("SELECT * FROM notes WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL")
    suspend fun note(id: String, owner: String): Note?

    @Query("""
        UPDATE notes SET deleted_at = :now, updated_at = :now,
        sync_status = CASE WHEN sync_status = 'SYNCED' THEN 'DIRTY' ELSE sync_status END
        WHERE id = :id AND owner_user_id = :owner AND deleted_at IS NULL
    """)
    suspend fun deleteNote(id: String, owner: String, now: Long): Int

    @Query("SELECT * FROM wiki_cache WHERE cache_key = :key")
    suspend fun cached(key: String): WikiCache?
}
