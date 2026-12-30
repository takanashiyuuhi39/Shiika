package me.yuuhi39.shiika.data

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.RoomRawQuery
import androidx.room.Transaction
import org.json.JSONArray

enum class Scope(internal val column: String) {
    ALL(""),
    TITLE_ONLY("title_tokens:"),
    CONTENT_ONLY("content_tokens:"),
    COLLECTION("collection_tokens:"),
}

internal object Unigram {
    // Use the same first-choice character map as ETL, including supplementary characters.
    private val simplified by lazy {
        val input = checkNotNull(javaClass.getResourceAsStream("/shiika/TSCharacters.txt"))
        input.bufferedReader().useLines { lines ->
            lines.associate { line ->
                line.codePointAt(0) to line.substringAfter('\t').substringBefore(' ')
            }
        }
    }

    private fun simplify(codePoint: Int) = simplified[codePoint] ?: String(Character.toChars(codePoint))

    fun normalize(text: String) = text.codePoints().toArray().joinToString("", transform = ::simplify)

    fun phrase(text: String): String = text.codePoints().filter { Character.isLetterOrDigit(it) }
        .toArray().joinToString(" ", transform = ::simplify)
}

// Keep both paging paths on the same projection; neither loads the entire body into Kotlin.
private const val SUMMARY = """
    SELECT p.id, p.title_simp AS titleSimp, p.title_trad AS titleTrad,
           a.id AS authorId, a.name_simp AS authorNameSimp, a.name_trad AS authorNameTrad,
           d.id AS dynastyId, d.name_simp AS dynastyNameSimp, d.name_trad AS dynastyNameTrad,
           p.form_category AS formCategory, p.subgenre,
           c.id AS cipaiId, c.canonical_name_simp AS cipaiNameSimp, c.canonical_name_trad AS cipaiNameTrad,
           substr(p.content_simp, 1, instr(p.content_simp || char(10), char(10)) - 1) AS firstLineSimp,
           substr(p.content_trad, 1, instr(p.content_trad || char(10), char(10)) - 1) AS firstLineTrad
    FROM poems p
    JOIN authors a ON a.id = p.author_id
    JOIN dynasties d ON d.id = p.dynasty_id
    LEFT JOIN cipai_info c ON c.id = p.cipai_id
"""

private const val POEM_ID = """
    COALESCE((SELECT new_id FROM entity_redirects WHERE old_id = :id AND entity_type = 'POEM'), :id)
"""
private const val AUTHOR_ID = """
    COALESCE((SELECT new_id FROM entity_redirects WHERE old_id = :id AND entity_type = 'AUTHOR'), :id)
"""

internal data class PoemHeader(
    @Embedded val poem: Poem,
    @Embedded(prefix = "a_") val author: Author,
    @Embedded(prefix = "d_") val dynasty: Dynasty,
    @Embedded(prefix = "c_") val cipai: CipaiInfo?,
)

private fun parseChenzi(json: String?): List<ChenziSpan> {
    if (json.isNullOrBlank()) return emptyList()
    val spans = JSONArray(json)
    return List(spans.length()) { index ->
        val span = spans.getJSONObject(index)
        ChenziSpan(span.getInt("paragraph_index"), span.getInt("start_offset"), span.getInt("end_offset"))
    }
}

@Dao
internal abstract class PoemDao {
    @Query("SELECT count(*) FROM featured_lines")
    abstract suspend fun featuredLineCount(): Int

    @Query("""
        SELECT f.id, f.poem_id AS poemId, p.author_id AS authorId,
               f.text_simp AS textSimp, f.text_trad AS textTrad,
               p.title_simp AS titleSimp, p.title_trad AS titleTrad,
               a.name_simp AS authorNameSimp, a.name_trad AS authorNameTrad,
               d.name_simp AS dynastyNameSimp, d.name_trad AS dynastyNameTrad
        FROM featured_lines f
        JOIN poems p ON p.id = f.poem_id
        JOIN authors a ON a.id = p.author_id
        JOIN dynasties d ON d.id = p.dynasty_id
        ORDER BY f.id LIMIT 1 OFFSET :offset
    """)
    protected abstract suspend fun featuredLineAt(offset: Long): FeaturedLineDetail?

    suspend fun featuredLine(seed: Long): FeaturedLineDetail? {
        // Both reads use this DAO's immutable database, even when the full pack changes.
        val count = featuredLineCount().toLong()
        return if (count == 0L) null else featuredLineAt(Math.floorMod(seed, count))
    }

    @RawQuery(observedEntities = [Poem::class])
    protected abstract fun matches(query: RoomRawQuery): PagingSource<Int, Poem>

    @RawQuery(observedEntities = [Poem::class, Author::class, Dynasty::class, CipaiInfo::class])
    protected abstract fun summaryMatches(query: RoomRawQuery): PagingSource<Int, PoemSummary>

    @Query("SELECT * FROM poems WHERE id = " + POEM_ID)
    abstract suspend fun find(id: String): Poem?

    @Query(SUMMARY + " WHERE p.id IN (:ids)")
    protected abstract suspend fun summaryBatch(ids: List<String>): List<PoemSummary>

    suspend fun summariesByIds(ids: List<String>): List<PoemSummary> {
        if (ids.isEmpty()) return emptyList()
        if (ids.size <= 900) return summaryBatch(ids)
        // Preserve IN's set semantics even when the same ID spans multiple batches.
        return ids.distinct().chunked(900).flatMap { summaryBatch(it) }
    }

    private fun searchQuery(select: String, keyword: String, scope: Scope): RoomRawQuery {
        val phrase = Unigram.phrase(keyword)
        if (phrase.isEmpty()) return RoomRawQuery("$select WHERE 0")
        // Broad single-character queries favour works attested in multiple collections.
        val priority = if (scope == Scope.ALL && ' ' !in phrase) {
            "(SELECT count(*) FROM poem_collections pc WHERE pc.poem_id = p.id) DESC, "
        } else ""
        return RoomRawQuery(
            """
            $select JOIN poem_fts ON poem_fts.poem_id = p.id
            WHERE poem_fts MATCH ? ORDER BY ${priority}poem_fts.rank, p.id
            """.trimIndent(),
        ) { it.bindText(1, "${scope.column}\"$phrase\"") }
    }

    fun search(keyword: String, scope: Scope) =
        matches(searchQuery("SELECT p.* FROM poems p", keyword, scope))

    fun searchSummaries(keyword: String, scope: Scope) =
        summaryMatches(searchQuery(SUMMARY, keyword, scope))

    @Query(SUMMARY + """
        WHERE (:dynastyId IS NULL OR d.id = :dynastyId OR d.parent_id = :dynastyId)
          AND (:formCategory IS NULL OR p.form_category = :formCategory)
          AND (:subgenre IS NULL OR p.subgenre = :subgenre)
          AND (:cipaiId IS NULL OR p.cipai_id = :cipaiId)
          AND (:collectionId IS NULL OR EXISTS (
              SELECT 1 FROM poem_collections pc
              WHERE pc.poem_id = p.id AND pc.collection_id = :collectionId
          ))
          AND (:id IS NULL OR p.author_id = """ + AUTHOR_ID + """)
        ORDER BY d.sort_order, p.id
    """)
    abstract fun browse(
        dynastyId: String?, formCategory: FormCategory?, subgenre: String?,
        cipaiId: String?, collectionId: String?, id: String?,
    ): PagingSource<Int, PoemSummary>

    @Query("""
        SELECT d.id, d.name_simp AS nameSimp, d.name_trad AS nameTrad,
               d.parent_id AS parentId, d.sort_order AS sortOrder,
               d.start_year AS startYear, d.end_year AS endYear, count(p.id) AS poemCount
        FROM dynasties d
        LEFT JOIN dynasties member ON member.id = d.id OR member.parent_id = d.id
        LEFT JOIN poems p ON p.dynasty_id = member.id
        GROUP BY d.id ORDER BY d.sort_order, d.id
    """)
    abstract suspend fun listDynasties(): List<DynastyWithCount>

    @Query("""
        SELECT form_category AS formCategory, count(*) AS poemCount
        FROM poems GROUP BY form_category ORDER BY form_category
    """)
    abstract suspend fun listFormCategories(): List<FormCategoryCount>

    @Query("""
        SELECT c.id, c.name_simp AS nameSimp, c.name_trad AS nameTrad, c.description,
               c.dynasty_hint AS dynastyHint, count(pc.poem_id) AS poemCount
        FROM collections c LEFT JOIN poem_collections pc ON pc.collection_id = c.id
        GROUP BY c.id ORDER BY c.name_simp, c.id
    """)
    abstract suspend fun listCollections(): List<CollectionWithCount>

    @Transaction
    @Query("""
        SELECT c.id, c.canonical_name_simp AS canonicalNameSimp,
               c.canonical_name_trad AS canonicalNameTrad, count(p.id) AS poemCount
        FROM cipai_info c LEFT JOIN poems p ON p.cipai_id = c.id
        GROUP BY c.id ORDER BY c.canonical_name_simp, c.id
    """)
    abstract suspend fun listCipai(): List<CipaiWithCount>

    @Query("""
        SELECT a.id, a.name_simp AS nameSimp, a.name_trad AS nameTrad, a.dynasty_span AS dynastySpan,
               d.id AS primaryDynastyId, d.name_simp AS primaryDynastyNameSimp,
               d.name_trad AS primaryDynastyNameTrad, count(p.id) AS poemCount
        FROM authors a JOIN dynasties d ON d.id = a.primary_dynasty_id
        LEFT JOIN poems p ON p.author_id = a.id
        WHERE :dynastyId IS NULL OR d.id = :dynastyId OR d.parent_id = :dynastyId
        GROUP BY a.id ORDER BY d.sort_order, a.name_simp, a.id
    """)
    abstract suspend fun listAuthors(dynastyId: String?): List<AuthorSummary>

    @Transaction
    @Query("""
        SELECT a.*, (SELECT count(*) FROM poems p WHERE p.author_id = a.id) AS poemCount
        FROM authors a WHERE a.id = """ + AUTHOR_ID)
    abstract suspend fun authorDetail(id: String): AuthorDetail?

    @Transaction
    @Query("""
        SELECT a.*, (SELECT count(*) FROM poems p WHERE p.author_id = a.id) AS poemCount
        FROM authors a WHERE a.name_simp = :term OR a.name_trad = :term OR a.courtesy_name = :term
            OR a.id IN (SELECT author_id FROM author_aliases WHERE alias_simp = :term OR alias_trad = :term)
        ORDER BY a.name_simp, a.id
    """)
    abstract suspend fun matchingAuthors(term: String): List<AuthorDetail>

    @Transaction
    @Query("""
        SELECT c.*, (SELECT count(*) FROM cipai_patterns p WHERE p.cipai_id = c.id) AS variantCount
        FROM cipai_info c WHERE c.canonical_name_simp = :term OR c.canonical_name_trad = :term
            OR c.id IN (SELECT cipai_id FROM cipai_aliases WHERE alias_simp = :term OR alias_trad = :term)
        ORDER BY c.canonical_name_simp, c.id
    """)
    abstract suspend fun matchingCipai(term: String): List<CipaiMatch>

    @Transaction
    @Query("""
        SELECT c.*, (SELECT count(*) FROM poems p WHERE p.cipai_id = c.id) AS poemCount
        FROM cipai_info c WHERE c.id = :id
    """)
    abstract suspend fun cipaiDetail(id: String): CipaiDetail?

    @Query("""
        SELECT p.*,
               a.id AS a_id, a.name_simp AS a_name_simp, a.name_trad AS a_name_trad,
               a.primary_dynasty_id AS a_primary_dynasty_id, a.dynasty_span AS a_dynasty_span,
               a.wiki_title AS a_wiki_title, a.courtesy_name AS a_courtesy_name,
               a.birth_year AS a_birth_year, a.death_year AS a_death_year, a.local_bio AS a_local_bio,
               d.id AS d_id, d.name_simp AS d_name_simp, d.name_trad AS d_name_trad,
               d.parent_id AS d_parent_id, d.sort_order AS d_sort_order,
               d.start_year AS d_start_year, d.end_year AS d_end_year,
               c.id AS c_id, c.canonical_name_simp AS c_canonical_name_simp,
               c.canonical_name_trad AS c_canonical_name_trad, c.origin AS c_origin, c.notes AS c_notes
        FROM poems p JOIN authors a ON a.id = p.author_id
        JOIN dynasties d ON d.id = p.dynasty_id
        LEFT JOIN cipai_info c ON c.id = p.cipai_id
        WHERE p.id = """ + POEM_ID)
    protected abstract suspend fun header(id: String): PoemHeader?

    @Query("""
        SELECT c.*, pc.note FROM poem_collections pc JOIN collections c ON c.id = pc.collection_id
        WHERE pc.poem_id = :poemId ORDER BY c.name_simp, c.id
    """)
    protected abstract suspend fun collections(poemId: String): List<PoemCollectionEntry>

    @Query("""
        SELECT * FROM poem_variants WHERE poem_id = :poemId
        ORDER BY paragraph_index, start_offset, id
    """)
    protected abstract suspend fun variants(poemId: String): List<PoemVariant>

    @Query("SELECT * FROM poem_commentaries WHERE poem_id = " + POEM_ID +
        " ORDER BY kind DESC, sort_order, id")
    abstract suspend fun commentaries(id: String): List<PoemCommentary>

    // Fetch each child list once using the resolved ID, avoiding collections × variants fan-out.
    @Transaction
    open suspend fun poemDetail(id: String): PoemDetail? {
        val (poem, author, dynasty, cipai) = header(id) ?: return null
        return PoemDetail(
            poem, author, dynasty, cipai, collections(poem.id), variants(poem.id),
            parseChenzi(poem.chenziSpansJson), commentaries(poem.id),
        )
    }
}
