package me.yuuhi39.shiika.data

import androidx.room.Embedded
import androidx.room.Relation

/** Lightweight row for both search and browsing. Dynasty refers to the work, not the author. */
data class PoemSummary(
    val id: String,
    val titleSimp: String,
    val titleTrad: String,
    val authorId: String,
    val authorNameSimp: String,
    val authorNameTrad: String,
    val dynastyId: String,
    val dynastyNameSimp: String,
    val dynastyNameTrad: String,
    val formCategory: FormCategory,
    val subgenre: String,
    val cipaiId: String?,
    val cipaiNameSimp: String?,
    val cipaiNameTrad: String?,
    val firstLineSimp: String,
    val firstLineTrad: String,
)

/** Resolved from the active static library, including the original poem's dynasty. */
data class FeaturedLineDetail(
    val id: String,
    val poemId: String,
    val authorId: String,
    val textSimp: String,
    val textTrad: String,
    val titleSimp: String,
    val titleTrad: String,
    val authorNameSimp: String,
    val authorNameTrad: String,
    val dynastyNameSimp: String,
    val dynastyNameTrad: String,
)

/** Non-null filters are combined with AND. A parent dynasty includes its immediate children. */
data class PoemFilter(
    val dynastyId: String? = null,
    val formCategory: FormCategory? = null,
    val subgenre: String? = null,
    val cipaiId: String? = null,
    val collectionId: String? = null,
    val authorId: String? = null,
)

data class DynastyWithCount(
    val id: String,
    val nameSimp: String,
    val nameTrad: String,
    val parentId: String?,
    val sortOrder: Int,
    val startYear: Int?,
    val endYear: Int?,
    val poemCount: Int,
)

data class FormCategoryCount(val formCategory: FormCategory, val poemCount: Int)

data class CollectionWithCount(
    val id: String,
    val nameSimp: String,
    val nameTrad: String,
    val description: String?,
    val dynastyHint: String?,
    val poemCount: Int,
)

data class CipaiWithCount(
    val id: String,
    val canonicalNameSimp: String,
    val canonicalNameTrad: String,
    @Relation(parentColumn = "id", entityColumn = "cipai_id")
    val aliases: List<CipaiAlias>,
    val poemCount: Int,
)

data class AuthorSummary(
    val id: String,
    val nameSimp: String,
    val nameTrad: String,
    val primaryDynastyId: String,
    val primaryDynastyNameSimp: String,
    val primaryDynastyNameTrad: String,
    val dynastySpan: String?,
    val poemCount: Int,
)

data class PoemCollectionEntry(@Embedded val collection: PoetryCollection, val note: String?)

/** Zero-based paragraph and half-open UTF-16 offsets within that paragraph. */
data class ChenziSpan(val paragraphIndex: Int, val startOffset: Int, val endOffset: Int)

data class PoemDetail(
    val poem: Poem,
    val author: Author,
    val dynasty: Dynasty,
    val cipai: CipaiInfo?,
    val collections: List<PoemCollectionEntry>,
    val variants: List<PoemVariant>,
    val chenziSpans: List<ChenziSpan>,
    val commentaries: List<PoemCommentary> = emptyList(),
)

data class AuthorDetail(
    @Embedded val author: Author,
    @Relation(parentColumn = "primary_dynasty_id", entityColumn = "id")
    val primaryDynasty: Dynasty,
    @Relation(parentColumn = "id", entityColumn = "author_id")
    val aliases: List<AuthorAlias>,
    val poemCount: Int,
)

data class CipaiDetail(
    @Embedded val cipai: CipaiInfo,
    @Relation(parentColumn = "id", entityColumn = "cipai_id")
    val aliases: List<CipaiAlias>,
    @Relation(parentColumn = "id", entityColumn = "cipai_id")
    val patterns: List<CipaiPattern>,
    val poemCount: Int,
)
