package me.yuuhi39.shiika.data

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class EncyclopediaQuery(
    val cacheKey: String,
    val wikiTitle: String,
    val expectedKeywords: List<String> = emptyList(),
    val source: WikiSource = WikiSource.WIKIPEDIA,
)

data class RawWikiSummary(
    val title: String,
    val description: String?,
    val extract: String,
    val url: String,
    val pageType: String?,
)

fun interface EncyclopediaFetcher {
    suspend fun fetch(query: EncyclopediaQuery): RawWikiSummary?
}

class HttpEncyclopediaFetcher : EncyclopediaFetcher {
    override suspend fun fetch(query: EncyclopediaQuery): RawWikiSummary? = withContext(Dispatchers.IO) {
        val host = when (query.source) {
            WikiSource.WIKIPEDIA -> "zh.wikipedia.org"
            WikiSource.WIKISOURCE -> "zh.wikisource.org"
        }
        try {
            val title = URLEncoder.encode(query.wikiTitle, "UTF-8").replace("+", "%20")
            val url = URL("https://$host/api/rest_v1/page/summary/$title")
            val connection = url.openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 5_000
                connection.readTimeout = 5_000
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("User-Agent", "Shiika/0.2 (Android, me.yuuhi39.shiika)")
                connection.setRequestProperty("Accept", "application/json")
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
                val json = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
                RawWikiSummary(
                    title = json.getString("title"),
                    description = json.optString("description"),
                    extract = json.getString("extract"),
                    url = json.optJSONObject("content_urls")?.optJSONObject("desktop")
                        ?.optString("page")?.takeIf { it.isNotBlank() } ?: "https://$host/wiki/$title",
                    pageType = json.optString("type"),
                )
            } finally {
                connection.disconnect()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
}

class RemoteEncyclopediaProvider(
    private val databases: DatabaseFactory,
    private val privacy: PrivacyConsentManager,
    private val fetcher: EncyclopediaFetcher,
    private val ttlMs: Long = 30L * 24 * 60 * 60 * 1000,
) : EncyclopediaProvider {
    // A local cache key alone is never a title to send to a third party.
    override suspend fun lookup(cacheKey: String) = databases.user.library().cached(cacheKey)
        ?.takeIf { System.currentTimeMillis() - it.fetchedAt <= ttlMs }

    override suspend fun lookup(query: EncyclopediaQuery): WikiCache? {
        lookup(query.cacheKey)?.takeIf { it.source == query.source }?.let { return it }
        if (!privacy.consented) return null
        val raw = try {
            withContext(Dispatchers.IO) {
                // Start the suspend fetch inside the existing synchronous consent gate.
                privacy.withConsent {
                    async(start = CoroutineStart.UNDISPATCHED) { fetcher.fetch(query) }
                }.await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return null

        if (!raw.matches(query)) return null
        val item = WikiCache(
            query.cacheKey, query.source, raw.title, raw.extract, raw.url, System.currentTimeMillis(),
        )
        databases.user.library().upsertWikiCache(item)
        return item
    }

    private fun RawWikiSummary.matches(query: EncyclopediaQuery): Boolean {
        if (title.isBlank() || extract.isBlank() || pageType.equals("disambiguation", ignoreCase = true)) {
            return false
        }
        val summary = "${description.orEmpty()}\n$extract"
        if (listOf("可以指", "消歧义", "消歧義").any { it in summary }) return false
        if (query.expectedKeywords.isEmpty()) return true
        val text = Unigram.normalize("$title\n$summary")
        return query.expectedKeywords.any { it.isNotBlank() && Unigram.normalize(it) in text }
    }
}
