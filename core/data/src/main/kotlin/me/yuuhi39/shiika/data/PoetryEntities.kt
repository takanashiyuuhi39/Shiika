package me.yuuhi39.shiika.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class FormCategory { SHI, CI, QU, FU, MODERN }
enum class SourceScript { TRAD, SIMP }
enum class Granularity { INLINE, NOTE_ONLY }
enum class PatternSource { QINDING, LONGPU }
enum class CommentaryKind { TITLE_NOTE, COMMENTARY }

@Entity(
    tableName = "poem_commentaries",
    foreignKeys = [ForeignKey(entity = Poem::class, parentColumns = ["id"], childColumns = ["poem_id"])],
    indices = [Index("poem_id", "kind", "sort_order")],
)
data class PoemCommentary(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "poem_id") val poemId: String,
    val kind: CommentaryKind,
    @ColumnInfo(name = "source_work") val sourceWork: String,
    @ColumnInfo(name = "source_author") val sourceAuthor: String? = null,
    @ColumnInfo(name = "content_simp") val contentSimp: String,
    @ColumnInfo(name = "content_trad") val contentTrad: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
)

@Entity(
    tableName = "dynasties",
    foreignKeys = [ForeignKey(entity = Dynasty::class, parentColumns = ["id"], childColumns = ["parent_id"])],
    indices = [Index("parent_id")],
)
data class Dynasty(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "name_simp") val nameSimp: String,
    @ColumnInfo(name = "name_trad") val nameTrad: String,
    @ColumnInfo(name = "parent_id") val parentId: String?,
    @ColumnInfo(name = "sort_order") val sortOrder: Int,
    @ColumnInfo(name = "start_year") val startYear: Int?,
    @ColumnInfo(name = "end_year") val endYear: Int?,
)

@Entity(
    tableName = "authors",
    foreignKeys = [ForeignKey(entity = Dynasty::class, parentColumns = ["id"], childColumns = ["primary_dynasty_id"])],
    indices = [Index("primary_dynasty_id")],
)
data class Author(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "name_simp") val nameSimp: String,
    @ColumnInfo(name = "name_trad") val nameTrad: String,
    @ColumnInfo(name = "primary_dynasty_id") val primaryDynastyId: String,
    @ColumnInfo(name = "dynasty_span") val dynastySpan: String?,
    @ColumnInfo(name = "wiki_title") val wikiTitle: String?,
    @ColumnInfo(name = "courtesy_name") val courtesyName: String?,
    @ColumnInfo(name = "birth_year") val birthYear: Int?,
    @ColumnInfo(name = "death_year") val deathYear: Int?,
    @ColumnInfo(name = "local_bio") val localBio: String?,
)

@Entity(
    tableName = "author_aliases",
    foreignKeys = [ForeignKey(entity = Author::class, parentColumns = ["id"], childColumns = ["author_id"])],
    indices = [Index("author_id")],
)
data class AuthorAlias(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "author_id") val authorId: String,
    @ColumnInfo(name = "alias_simp") val aliasSimp: String,
    @ColumnInfo(name = "alias_trad") val aliasTrad: String,
    @ColumnInfo(name = "alias_type") val aliasType: String,
)

@Entity(tableName = "cipai_info")
data class CipaiInfo(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "canonical_name_simp") val canonicalNameSimp: String,
    @ColumnInfo(name = "canonical_name_trad") val canonicalNameTrad: String,
    val origin: String?,
    val notes: String?,
)

@Entity(
    tableName = "cipai_aliases",
    foreignKeys = [ForeignKey(entity = CipaiInfo::class, parentColumns = ["id"], childColumns = ["cipai_id"])],
    indices = [Index("cipai_id")],
)
data class CipaiAlias(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "cipai_id") val cipaiId: String,
    @ColumnInfo(name = "alias_simp") val aliasSimp: String,
    @ColumnInfo(name = "alias_trad") val aliasTrad: String,
)

@Entity(
    tableName = "cipai_patterns",
    foreignKeys = [ForeignKey(entity = CipaiInfo::class, parentColumns = ["id"], childColumns = ["cipai_id"])],
    indices = [Index("cipai_id")],
)
data class CipaiPattern(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "cipai_id") val cipaiId: String,
    val source: PatternSource,
    @ColumnInfo(name = "variant_name") val variantName: String,
    @ColumnInfo(name = "char_count") val charCount: Int,
    @ColumnInfo(name = "pattern_text") val patternText: String,
    @ColumnInfo(name = "example_author") val exampleAuthor: String?,
)

@Entity(tableName = "collections")
data class PoetryCollection(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "name_simp") val nameSimp: String,
    @ColumnInfo(name = "name_trad") val nameTrad: String,
    val description: String?,
    @ColumnInfo(name = "dynasty_hint") val dynastyHint: String?,
)

@Entity(
    tableName = "poems",
    foreignKeys = [
        ForeignKey(entity = Dynasty::class, parentColumns = ["id"], childColumns = ["dynasty_id"]),
        ForeignKey(entity = Author::class, parentColumns = ["id"], childColumns = ["author_id"]),
        ForeignKey(entity = CipaiInfo::class, parentColumns = ["id"], childColumns = ["cipai_id"]),
    ],
    indices = [Index("author_id"), Index("cipai_id"), Index("dynasty_id")],
)
data class Poem(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "title_simp") val titleSimp: String,
    @ColumnInfo(name = "title_trad") val titleTrad: String,
    @ColumnInfo(name = "author_id") val authorId: String,
    @ColumnInfo(name = "dynasty_id") val dynastyId: String,
    @ColumnInfo(name = "form_category") val formCategory: FormCategory,
    val subgenre: String,
    val gongdiao: String?,
    @ColumnInfo(name = "qupai_name") val qupaiName: String?,
    @ColumnInfo(name = "preface_simp") val prefaceSimp: String?,
    @ColumnInfo(name = "preface_trad") val prefaceTrad: String?,
    @ColumnInfo(name = "attribution_note") val attributionNote: String?,
    @ColumnInfo(name = "source_script") val sourceScript: SourceScript,
    @ColumnInfo(name = "chenzi_spans_json") val chenziSpansJson: String?,
    @ColumnInfo(name = "cipai_id") val cipaiId: String?,
    @ColumnInfo(name = "year_hint") val yearHint: String?,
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
    @ColumnInfo(name = "poem_id") val poemId: String,
    @ColumnInfo(name = "collection_id") val collectionId: String,
    val note: String?,
)

@Entity(
    tableName = "poem_variants",
    foreignKeys = [ForeignKey(entity = Poem::class, parentColumns = ["id"], childColumns = ["poem_id"])],
    indices = [Index("poem_id")],
)
data class PoemVariant(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "poem_id") val poemId: String,
    val granularity: Granularity,
    @ColumnInfo(name = "paragraph_index") val paragraphIndex: Int?,
    @ColumnInfo(name = "start_offset") val startOffset: Int?,
    @ColumnInfo(name = "end_offset") val endOffset: Int?,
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
    @PrimaryKey val id: String,
    @ColumnInfo(name = "poem_id") val poemId: String,
    @ColumnInfo(name = "text_simp") val textSimp: String,
    @ColumnInfo(name = "text_trad") val textTrad: String,
    @ColumnInfo(name = "author_name") val authorName: String,
    val title: String,
)

@Entity(tableName = "entity_redirects")
data class EntityRedirect(
    @PrimaryKey @ColumnInfo(name = "old_id") val oldId: String,
    @ColumnInfo(name = "new_id") val newId: String,
    @ColumnInfo(name = "entity_type") val entityType: String,
)
