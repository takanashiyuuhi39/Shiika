package me.yuuhi39.shiika.data

import java.net.HttpURLConnection
import java.net.URI
import java.net.URISyntaxException

// Validate without DNS. Never follow a redirect to a different scheme or forward credentials.
internal fun httpEndpoint(value: String): URI? {
    val uri = try {
        URI(value)
    } catch (_: URISyntaxException) {
        return null
    }
    if (uri.host.isNullOrEmpty() || uri.rawUserInfo != null || uri.fragment != null ||
        uri.port !in -1..65535 || uri.port == 0
    ) return null
    val local = uri.host == "127.0.0.1" || uri.host.equals("localhost", true)
    return uri.takeIf { it.scheme == "https" || (local && it.scheme == "http") }
}

internal inline fun <T> PrivacyConsentManager.request(
    uri: URI,
    denied: () -> T,
    action: (HttpURLConnection) -> T,
): T {
    if (!isConsented()) return denied()
    val connection = uri.toURL().openConnection() as HttpURLConnection
    return try {
        connection.instanceFollowRedirects = false
        connection.useCaches = false
        connection.connectTimeout = 10_000
        connection.readTimeout = 30_000
        action(connection)
    } finally {
        connection.disconnect()
    }
}
