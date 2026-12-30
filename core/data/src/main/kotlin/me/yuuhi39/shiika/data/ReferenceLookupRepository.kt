package me.yuuhi39.shiika.data

import androidx.room.Embedded
import androidx.room.Relation

data class CipaiMatch(
    @Embedded val cipai: CipaiInfo,
    @Relation(parentColumn = "id", entityColumn = "cipai_id")
    val aliases: List<CipaiAlias>,
    val variantCount: Int,
)

data class ReferenceLookupResult(
    val dictionary: DictionaryLookupResult,
    val authors: List<AuthorDetail>,
    val cipai: List<CipaiMatch>,
)

interface ReferenceLookupRepository {
    suspend fun lookup(query: String): ReferenceLookupResult
}

class LocalReferenceLookupRepository(
    private val databases: DatabaseFactory,
    private val dictionary: DictionaryRepository = LocalDictionaryRepository(databases.app),
) : ReferenceLookupRepository {
    override suspend fun lookup(query: String): ReferenceLookupResult {
        val entries = dictionary.lookup(query)
        val term = entries.normalizedQuery
        if (term.isBlank()) return ReferenceLookupResult(entries, emptyList(), emptyList())
        // Pin one poetry generation across both matches, even during a pack swap.
        return databases.read {
            ReferenceLookupResult(entries, matchingAuthors(term), matchingCipai(term))
        }
    }
}
