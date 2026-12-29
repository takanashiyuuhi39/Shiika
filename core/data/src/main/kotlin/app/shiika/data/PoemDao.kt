package app.shiika.data

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.RawQuery
import androidx.room.RoomRawQuery

enum class Scope(internal val columns: String) {
    ALL(""),
    TITLE_ONLY("{title_simp title_trad}:"),
    CONTENT_ONLY("{content_simp content_trad}:"),
    COLLECTION("collection_names:"),
}

@Dao
abstract class PoemDao {
    @RawQuery(observedEntities = [Poem::class])
    protected abstract fun matches(query: RoomRawQuery): PagingSource<Int, Poem>

    fun search(keyword: String, scope: Scope = Scope.ALL): PagingSource<Int, Poem> {
        if (keyword.isBlank()) return matches(RoomRawQuery("SELECT * FROM poems WHERE 0"))
        // Match the ETL's one-code-point tokens. Keep the entire user input inside a literal phrase.
        val phrase = keyword.codePoints().toArray().joinToString(" ") {
            String(Character.toChars(it))
        }.replace("\"", "\"\"")
        return matches(
            RoomRawQuery(
                """
                SELECT p.* FROM poem_fts JOIN poems AS p ON p.id = poem_fts.rowid
                WHERE poem_fts MATCH ? ORDER BY poem_fts.rank, p.id
                """.trimIndent(),
            ) { it.bindText(1, "${scope.columns}\"$phrase\"") },
        )
    }
}
