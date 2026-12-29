package app.shiika.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "authors")
data class Author(
    @PrimaryKey val id: Long,
    @ColumnInfo(name = "name_simp") val nameSimp: String,
    @ColumnInfo(name = "name_trad") val nameTrad: String,
    @ColumnInfo(name = "dynasty_id") val dynastyId: Int,
    @ColumnInfo(name = "courtesy_name") val courtesyName: String?,
    @ColumnInfo(name = "birth_year") val birthYear: Int?,
    @ColumnInfo(name = "death_year") val deathYear: Int?,
    @ColumnInfo(name = "local_bio") val localBio: String?,
)

@Entity(tableName = "cipai_info")
data class CipaiInfo(
    @PrimaryKey val id: Long,
    @ColumnInfo(name = "name_simp") val nameSimp: String,
    @ColumnInfo(name = "name_trad") val nameTrad: String,
    val origin: String?,
    @ColumnInfo(name = "qinding_pattern") val qindingPattern: String?,
    @ColumnInfo(name = "longpu_pattern") val longpuPattern: String?,
    val notes: String?,
)

@Entity(tableName = "collections")
data class PoetryCollection(
    @PrimaryKey val id: Long,
    @ColumnInfo(name = "name_simp") val nameSimp: String,
    @ColumnInfo(name = "name_trad") val nameTrad: String,
    val description: String?,
    @ColumnInfo(name = "dynasty_hint") val dynastyHint: String?,
)

@Entity(
    tableName = "poems",
    foreignKeys = [
        ForeignKey(entity = Author::class, parentColumns = ["id"], childColumns = ["author_id"]),
        ForeignKey(entity = CipaiInfo::class, parentColumns = ["id"], childColumns = ["cipai_id"]),
    ],
    indices = [Index("author_id"), Index("cipai_id")],
)
data class Poem(
    @PrimaryKey val id: Long,
    @ColumnInfo(name = "title_simp") val titleSimp: String,
    @ColumnInfo(name = "title_trad") val titleTrad: String,
    @ColumnInfo(name = "author_id") val authorId: Long,
    @ColumnInfo(name = "dynasty_id") val dynastyId: Int,
    val genre: String,
    @ColumnInfo(name = "cipai_id") val cipaiId: Long?,
    @ColumnInfo(name = "year_hint") val yearHint: String,
    @ColumnInfo(name = "content_simp") val contentSimp: String,
    @ColumnInfo(name = "content_trad") val contentTrad: String,
    val notes: String?,
    val translation: String?,
    val appreciation: String?,
    @ColumnInfo(name = "is_featured") val isFeatured: Boolean,
)

@Entity(
    tableName = "poem_collections",
    primaryKeys = ["poem_id", "collection_id"],
    foreignKeys = [
        ForeignKey(entity = Poem::class, parentColumns = ["id"], childColumns = ["poem_id"]),
        ForeignKey(entity = PoetryCollection::class, parentColumns = ["id"], childColumns = ["collection_id"]),
    ],
    indices = [Index("collection_id")],
)
data class PoemCollection(
    @ColumnInfo(name = "poem_id") val poemId: Long,
    @ColumnInfo(name = "collection_id") val collectionId: Long,
    val note: String?,
)

@Entity(
    tableName = "poem_variants",
    foreignKeys = [ForeignKey(entity = Poem::class, parentColumns = ["id"], childColumns = ["poem_id"])],
    indices = [Index("poem_id")],
)
data class PoemVariant(
    @PrimaryKey val id: Long,
    @ColumnInfo(name = "poem_id") val poemId: Long,
    @ColumnInfo(name = "paragraph_index") val paragraphIndex: Int,
    @ColumnInfo(name = "start_offset") val startOffset: Int,
    @ColumnInfo(name = "end_offset") val endOffset: Int,
    @ColumnInfo(name = "base_text") val baseText: String,
    @ColumnInfo(name = "variant_text") val variantText: String,
    @ColumnInfo(name = "source_note") val sourceNote: String?,
)

@Entity(
    tableName = "featured_lines",
    foreignKeys = [ForeignKey(entity = Poem::class, parentColumns = ["id"], childColumns = ["poem_id"])],
    indices = [Index("poem_id")],
)
data class FeaturedLine(
    @PrimaryKey val id: Long,
    @ColumnInfo(name = "poem_id") val poemId: Long,
    @ColumnInfo(name = "text_simp") val textSimp: String,
    @ColumnInfo(name = "text_trad") val textTrad: String,
    @ColumnInfo(name = "author_name") val authorName: String,
    val title: String,
)
