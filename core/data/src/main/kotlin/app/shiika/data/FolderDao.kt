package app.shiika.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface FolderDao {
    @Insert
    suspend fun insert(folder: Folder): Long

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun find(id: Long): Folder?
}
