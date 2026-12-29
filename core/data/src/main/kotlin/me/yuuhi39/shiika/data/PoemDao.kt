package me.yuuhi39.shiika.data

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.RoomRawQuery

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

    fun phrase(text: String): String = text.codePoints().filter { Character.isLetterOrDigit(it) }
        .toArray().joinToString(" ") {
            simplified[it] ?: String(Character.toChars(it))
        }
}

@Dao
abstract class PoemDao {
    @RawQuery(observedEntities = [Poem::class])
    protected abstract fun matches(query: RoomRawQuery): PagingSource<Int, Poem>

    @Query("""
        SELECT * FROM poems WHERE id = COALESCE(
            (SELECT new_id FROM entity_redirects WHERE old_id = :id AND entity_type = 'POEM'), :id
        )
    """)
    abstract suspend fun find(id: String): Poem?

    fun search(keyword: String, scope: Scope = Scope.ALL): PagingSource<Int, Poem> {
        val phrase = Unigram.phrase(keyword)
        if (phrase.isEmpty()) return matches(RoomRawQuery("SELECT * FROM poems WHERE 0"))
        return matches(
            RoomRawQuery(
                """
                SELECT p.* FROM poem_fts JOIN poems AS p ON p.id = poem_fts.poem_id
                WHERE poem_fts MATCH ? ORDER BY poem_fts.rank, p.id
                """.trimIndent(),
            ) { it.bindText(1, "${scope.column}\"$phrase\"") },
        )
    }
}
