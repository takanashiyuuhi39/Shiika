package me.yuuhi39.shiika.data

import java.io.IOException
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

sealed interface AppUpdateResult {
    data object UpToDate : AppUpdateResult
    data class UpdateAvailable(
        val latestTag: String,
        val releaseUrl: String,
        val apkDownloadUrl: String?,
        val releaseNotes: String,
    ) : AppUpdateResult
    data class NetworkError(val message: String) : AppUpdateResult
}

private const val REPO = "takanashiyuuhi39/Shiika"
private val latest = URI("https://api.github.com/repos/$REPO/releases/latest")

class AppUpdateChecker internal constructor(
    private val privacy: PrivacyConsentManager,
    private val endpoint: URI,
) {
    constructor(privacy: PrivacyConsentManager) : this(privacy, latest)

    /** Manual action only. No polling, startup check or automatic asset download. */
    suspend fun check(currentVersion: String): AppUpdateResult = withContext(Dispatchers.IO) {
        try {
            privacy.request(endpoint, { AppUpdateResult.NetworkError("请先同意隐私政策") }) { connection ->
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty("User-Agent", "Shiika")
                val status = connection.responseCode
                if (status != 200) return@request AppUpdateResult.NetworkError("检查更新失败（$status）")
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                parseRelease(currentVersion, body)
            }
        } catch (_: IOException) {
            AppUpdateResult.NetworkError("网络连接失败，请稍后重试")
        } catch (_: JSONException) {
            AppUpdateResult.NetworkError("无法读取版本信息")
        } catch (_: IllegalArgumentException) {
            AppUpdateResult.NetworkError("版本信息无效")
        }
    }

    private fun releaseLink(value: String): Boolean {
        val uri = httpEndpoint(value) ?: return false
        return uri.scheme == "https" && uri.host == "github.com" &&
            uri.normalize().path.startsWith("/$REPO/releases/")
    }

    internal fun parseRelease(current: String, json: String): AppUpdateResult {
        val release = JSONObject(json)
        val tag = release.getString("tag_name")
        if (compareVersions(tag, current) <= 0) return AppUpdateResult.UpToDate
        val page = release.getString("html_url")
        require(releaseLink(page))
        val assets = release.optJSONArray("assets")
        val apk = (0 until (assets?.length() ?: 0)).firstNotNullOfOrNull { i ->
            val item = assets?.optJSONObject(i) ?: return@firstNotNullOfOrNull null
            val link = item.optString("browser_download_url")
            link.takeIf { item.optString("name").endsWith(".apk", true) &&
                it.endsWith(".apk", true) && releaseLink(it) }
        }
        val notes = if (release.isNull("body")) "" else release.getString("body")
        return AppUpdateResult.UpdateAvailable(tag, page, apk, notes)
    }
}

// SemVer identifiers are unbounded. Compare decimal lengths before digits to avoid overflow.
private val versionPattern = Regex(
    """v?((?:0|[1-9][0-9]*)(?:\.(?:0|[1-9][0-9]*)){2})""" +
        """(?:-([0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*))?(?:\+[0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*)?"""
)

internal fun compareVersions(left: String, right: String): Int {
    fun parts(version: String): List<String> {
        val match = requireNotNull(versionPattern.matchEntire(version))
        val pre = match.groupValues[2]
        val ids = if (pre.isEmpty()) emptyList() else pre.split('.')
        require(ids.none { it.length > 1 && it.startsWith('0') && it.all(Char::isDigit) })
        return match.groupValues[1].split('.') + ids
    }
    val a = parts(left)
    val b = parts(right)
    for (i in 0 until minOf(a.size, b.size)) {
        val x = a[i]
        val y = b[i]
        if (x == y) continue
        val numericX = x.all(Char::isDigit)
        val numericY = y.all(Char::isDigit)
        return when {
            numericX != numericY -> if (numericX) -1 else 1
            numericX && x.length != y.length -> x.length.compareTo(y.length)
            else -> x.compareTo(y)
        }
    }
    // A release beats any pre-release. Otherwise longer identical prefixes win.
    return if (a.size == 3 || b.size == 3) b.size.compareTo(a.size) else a.size.compareTo(b.size)
}
