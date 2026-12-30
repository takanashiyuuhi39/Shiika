package me.yuuhi39.shiika.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

const val LOCAL_GUEST = "local_guest"
const val DEFAULT_POEM_FOLDER_ID = "default_folder_poem"
const val DEFAULT_AUTHOR_FOLDER_ID = "default_folder_author"

internal fun defaultFolderType(id: String): FolderType? = when (id) {
    DEFAULT_POEM_FOLDER_ID -> FolderType.POEM
    DEFAULT_AUTHOR_FOLDER_ID -> FolderType.AUTHOR
    else -> null
}

fun isDefaultFolderId(id: String): Boolean = defaultFolderType(id) != null

internal val BookmarkType.defaultId: String
    get() = when (this) {
        BookmarkType.POEM -> DEFAULT_POEM_FOLDER_ID
        BookmarkType.AUTHOR -> DEFAULT_AUTHOR_FOLDER_ID
    }

enum class FolderType { POEM, AUTHOR, MIXED }
enum class BookmarkType { POEM, AUTHOR }
enum class CreationKind { POEM, ESSAY }
enum class NoteType { WHOLE, ANNOTATION }
enum class WikiSource { WIKIPEDIA, WIKISOURCE }
enum class SyncStatus { LOCAL_ONLY, DIRTY, SYNCED }

// UUIDv7: 48-bit Unix milliseconds, version 7, 12 random bits, RFC variant + 62 random bits.
private fun uuidV7(): String {
    val random = UUID.randomUUID()
    val high = (System.currentTimeMillis() shl 16) or 0x7000L or (random.mostSignificantBits and 0xfffL)
    return UUID(high, random.leastSignificantBits).toString()
}

data class SyncMetadata(
    @ColumnInfo(name = "owner_user_id", defaultValue = "'local_guest'") val ownerUserId: String = LOCAL_GUEST,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = createdAt,
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "sync_status", defaultValue = "'LOCAL_ONLY'") val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
)

data class TextAnchor(
    @ColumnInfo(name = "paragraph_index") val paragraphIndex: Int,
    @ColumnInfo(name = "start_offset") val startOffset: Int,
    @ColumnInfo(name = "end_offset") val endOffset: Int,
    @ColumnInfo(name = "prefix_context") val prefixContext: String,
    @ColumnInfo(name = "quoted_text") val quotedText: String,
    @ColumnInfo(name = "suffix_context") val suffixContext: String,
) {
    companion object {
        // Selection offsets are UTF-16. Count context in code points to avoid splitting surrogate pairs.
        fun from(text: String, paragraphIndex: Int, start: Int, end: Int): TextAnchor {
            require(paragraphIndex >= 0 && start in 0 until end && end <= text.length)
            require(!text[start].isLowSurrogate() && !text[end - 1].isHighSurrogate())
            val left = text.offsetByCodePoints(start, -minOf(8, text.codePointCount(0, start)))
            val right = text.offsetByCodePoints(end, minOf(8, text.codePointCount(end, text.length)))
            return TextAnchor(
                paragraphIndex, start, end,
                text.substring(left, start), text.substring(start, end), text.substring(end, right),
            )
        }
    }
}

@Entity(tableName = "folders")
data class Folder(
    @PrimaryKey val id: String = uuidV7(),
    @Embedded val sync: SyncMetadata = SyncMetadata(),
    val name: String,
    @ColumnInfo(name = "target_type") val targetType: FolderType,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
)

@Entity(
    tableName = "bookmarks",
    foreignKeys = [ForeignKey(entity = Folder::class, parentColumns = ["id"], childColumns = ["folder_id"])],
    indices = [Index("folder_id", "target_type", "target_id")],
)
data class Bookmark(
    @PrimaryKey val id: String = uuidV7(),
    @Embedded val sync: SyncMetadata = SyncMetadata(),
    @ColumnInfo(name = "folder_id") val folderId: String,
    @ColumnInfo(name = "target_type") val targetType: BookmarkType,
    @ColumnInfo(name = "target_id") val targetId: String,
)

@Entity(tableName = "excerpts", indices = [Index("poem_id")])
data class Excerpt(
    @PrimaryKey val id: String = uuidV7(),
    @Embedded val sync: SyncMetadata = SyncMetadata(),
    @ColumnInfo(name = "poem_id") val poemId: String,
    @Embedded val anchor: TextAnchor,
    @ColumnInfo(name = "is_trad") val isTrad: Boolean,
)

@Entity(tableName = "notes", indices = [Index("poem_id")])
data class Note(
    @PrimaryKey val id: String = uuidV7(),
    @Embedded val sync: SyncMetadata = SyncMetadata(),
    @ColumnInfo(name = "poem_id") val poemId: String,
    @ColumnInfo(name = "note_type") val noteType: NoteType,
    @Embedded val anchor: TextAnchor? = null,
    val body: String,
)

@Entity(
    tableName = "creations",
    indices = [Index("owner_user_id", "deleted_at", "updated_at"), Index("linked_poem_id")],
)
data class Creation(
    @PrimaryKey val id: String = uuidV7(),
    @Embedded val sync: SyncMetadata = SyncMetadata(),
    val kind: CreationKind,
    val title: String,
    val content: String,
    @ColumnInfo(name = "cipai_id") val cipaiId: String? = null,
    @ColumnInfo(name = "rhyme_system") val rhymeSystem: String? = null,
    @ColumnInfo(name = "linked_poem_id") val linkedPoemId: String? = null,
    @ColumnInfo(name = "tags_json") val tagsJson: String = "[]",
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
