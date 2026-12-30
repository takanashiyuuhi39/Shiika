package me.yuuhi39.shiika.data

import java.net.URI
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class AppUpdateCheckerTest {
    private val releases = "https://github.com/takanashiyuuhi39/Shiika/releases"
    private val page = "$releases/tag/v1.1.0"
    private val apk = "$releases/download/v1.1.0/Shiika.apk"
    private val json = """{"tag_name":"v1.1.0","html_url":"$page","body":"更新说明","assets":[
        {"name":"dict_static.db","browser_download_url":"$releases/download/v1.1.0/dict_static.db"},
        {"name":"Shiika.apk","browser_download_url":"$apk"}]}"""

    @Test fun semVerPrecedenceAndOptionalPrefix() {
        val order = listOf("0.1.0", "1.0.0", "1.1.0-rc.2", "1.1.0-rc.10", "v1.1.0", "1.10.0", "2.0.0")
        order.zipWithNext().forEach { (older, newer) ->
            assertTrue(compareVersions(older, newer) < 0)
            assertTrue(compareVersions(newer, older) > 0)
        }
        assertEquals(0, compareVersions("v1.1.0+build.1", "1.1.0"))
        assertTrue(runCatching { compareVersions("v1.01.0", "0.1.0") }.isFailure)
    }

    @Test fun parsesReleaseAndAllowsMissingApkOrNotes() {
        val checker = AppUpdateChecker(LocalPrivacyConsentManager())
        assertEquals(AppUpdateResult.UpdateAvailable("v1.1.0", page, apk, "更新说明"),
            checker.parseRelease("1.0.0", json))
        assertEquals(AppUpdateResult.UpToDate, checker.parseRelease("1.1.0", json))
        assertEquals(AppUpdateResult.UpToDate, checker.parseRelease("1.2.0", json))
        assertEquals(AppUpdateResult.UpdateAvailable("v1.1.0", page, null, ""),
            checker.parseRelease("0.1.0", """{"tag_name":"v1.1.0","html_url":"$page","body":null}"""))
    }

    @Test fun explicitRequestRequiresConsentAndHandlesFailures() = runBlocking {
        LoopbackServer().use { server ->
            val privacy = LocalPrivacyConsentManager()
            val checker = AppUpdateChecker(privacy, URI(server.url))
            assertTrue(checker.check("0.1.0") is AppUpdateResult.NetworkError)
            privacy.setConsent(true)
            assertEquals(0, server.requests.get())
            server.body = json.toByteArray()
            assertTrue(checker.check("0.1.0") is AppUpdateResult.UpdateAvailable)
            assertEquals(1, server.requests.get())
            server.body = "{}".toByteArray()
            assertTrue(checker.check("0.1.0") is AppUpdateResult.NetworkError)
            server.status = 403
            assertTrue(checker.check("0.1.0") is AppUpdateResult.NetworkError)
        }
    }
}
