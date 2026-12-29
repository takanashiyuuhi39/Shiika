package app.shiika.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class FolderType { POEM, AUTHOR, MIXED }
enum class BookmarkType { POEM, AUTHOR }
enum class NoteType { WHOLE, ANNOTATION }
enum class WikiSource { WIKIPEDIA, WIKISOURCE }

@Entity(tableName = "folders")
data class Folder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "target_type") val targetType: FolderType,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = Folder::class, parentColumns = ["id"], childColumns = ["folder_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["folder_id", "target_type", "target_id"], unique = true)],
)
data class Bookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "folder_id") val folderId: Long,
    @ColumnInfo(name = "target_type") val targetType: BookmarkType,
    @ColumnInfo(name = "target_id") val targetId: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(tableName = "excerpts", indices = [Index("poem_id")])
data class Excerpt(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "poem_id") val poemId: Long,
    @ColumnInfo(name = "paragraph_index") val paragraphIndex: Int,
    @ColumnInfo(name = "start_offset") val startOffset: Int,
    @ColumnInfo(name = "end_offset") val endOffset: Int,
    @ColumnInfo(name = "quoted_text") val quotedText: String,
    @ColumnInfo(name = "is_trad") val isTrad: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(tableName = "notes", indices = [Index("poem_id")])
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "poem_id") val poemId: Long,
    @ColumnInfo(name = "note_type") val noteType: NoteType,
    @ColumnInfo(name = "paragraph_index") val paragraphIndex: Int?,
    @ColumnInfo(name = "start_offset") val startOffset: Int?,
    @ColumnInfo(name = "end_offset") val endOffset: Int?,
    @ColumnInfo(name = "quoted_text") val quotedText: String?,
    val body: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "wiki_cache")
data class WikiCache(
    @PrimaryKey @ColumnInfo(name = "cache_key") val cacheKey: String,
    val source: WikiSource,
    val title: String,
    val summary: String,
    val url: String,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
)
