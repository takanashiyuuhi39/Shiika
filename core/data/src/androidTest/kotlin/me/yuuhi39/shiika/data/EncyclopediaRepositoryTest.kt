package me.yuuhi39.shiika.data

import androidx.test.platform.app.InstrumentationRegistry
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class EncyclopediaRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val factory = DatabaseFactory(context)
    private val privacy = LocalPrivacyConsentManager()
    private val query = EncyclopediaQuery(UUID.randomUUID().toString(), "蘇軾", listOf("北宋", "诗人"))
    private val raw = RawWikiSummary("蘇軾", "北宋文學家", "字子瞻，號東坡居士。", "https://example.org/su", "standard")
    private var response: RawWikiSummary? = raw
    private var fail = false
    private val calls = mutableListOf<EncyclopediaQuery>()
    private val fetcher = EncyclopediaFetcher {
        calls.add(it)
        if (fail) throw IOException("offline")
        response
    }
    private val repo: EncyclopediaRepository =
        LocalEncyclopediaRepository(RemoteEncyclopediaProvider(factory, privacy, fetcher))
    private val cache = LocalEncyclopediaRepository(CacheOnlyProvider(factory))

    @After
    fun close() = factory.close()

    @Test
    fun noConsentOnMissOrExpiredCacheNeverFetches() = runBlocking {
        assertNull(repo.lookup(query))
        val stale = WikiCache(query.cacheKey, query.source, raw.title, "old", raw.url, 1L)
        factory.user.library().upsertWikiCache(stale)
        assertNull(repo.lookup(query))
        assertEquals(stale, cache.lookup(query))
        assertTrue(calls.isEmpty())
        privacy.setConsent(true)
        assertEquals(raw.extract, repo.lookup(query)?.summary)
        assertEquals(listOf(query), calls)
        assertEquals(raw.extract, cache.lookup(query.cacheKey)?.summary)
    }

    @Test
    fun consentedFetchPersistsAndFreshCacheWorksAfterRevocation() = runBlocking {
        privacy.setConsent(true)
        val saved = checkNotNull(repo.lookup(query))
        assertEquals(raw.title, saved.title)
        assertEquals(raw.extract, saved.summary)
        assertEquals(raw.url, saved.url)
        assertEquals(query.source, saved.source)
        assertEquals(saved, repo.lookup(query))
        privacy.setConsent(false)
        assertEquals(saved, repo.lookup(query))
        assertEquals(saved, repo.lookup(query.cacheKey))
        assertNull(repo.lookup(query.copy(source = WikiSource.WIKISOURCE)))
        assertEquals(listOf(query), calls)
        factory.close()
        DatabaseFactory(context).use {
            assertEquals(saved, LocalEncyclopediaRepository(CacheOnlyProvider(it)).lookup(query))
        }
    }

    @Test
    fun sourceAndKeywordsArePassedToFetcherAndCache() = runBlocking {
        privacy.setConsent(true)
        val source = query.copy(source = WikiSource.WIKISOURCE, expectedKeywords = listOf("东坡"))
        val saved = checkNotNull(repo.lookup(source))
        assertEquals(WikiSource.WIKISOURCE, saved.source)
        assertEquals(listOf(source), calls)
        assertNull(cache.lookup(query))
        assertEquals(saved, cache.lookup(source))
    }

    @Test
    fun disambiguationTypeAndMarkersAreRejectedBeforeCaching() = runBlocking {
        privacy.setConsent(true)
        for (item in listOf(
            raw.copy(pageType = "Disambiguation"),
            raw.copy(extract = "蘇軾可以指多個人物"),
            raw.copy(description = "北宋消歧义"),
            raw.copy(extract = "消歧義頁面"),
        )) {
            response = item
            assertNull(repo.lookup(query))
            assertNull(cache.lookup(query.cacheKey))
        }
        assertEquals(4, calls.size)
    }

    @Test
    fun unrelatedNamesakeNeverEntersCache() = runBlocking {
        privacy.setConsent(true)
        response = raw.copy(description = "足球运动员", extract = "效力于当地俱乐部。")
        assertNull(repo.lookup(query))
        assertNull(cache.lookup(query.cacheKey))
        assertEquals(listOf(query), calls)
    }

    @Test
    fun failedOrEmptyResponseIsSilentAndRetryable() = runBlocking {
        privacy.setConsent(true)
        fail = true
        assertNull(repo.lookup(query))
        assertNull(cache.lookup(query.cacheKey))
        fail = false
        response = null
        assertNull(repo.lookup(query))
        assertNull(cache.lookup(query.cacheKey))
        assertEquals(2, calls.size)
    }
}
