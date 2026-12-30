package me.yuuhi39.shiika.data

import java.io.IOException
import java.io.InputStreamReader
import java.net.URLEncoder
import java.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class WebDavConfig(
    val baseUrl: String,
    val username: String,
    val password: String,
    val remoteFileName: String = "shiika_backup.json",
)

sealed interface WebDavResult {
    data object Success : WebDavResult
    data class Restored(val stats: BackupImportStats) : WebDavResult
    data object ConsentRequired : WebDavResult
    data object InvalidConfig : WebDavResult
    data object Unauthorized : WebDavResult
    data object NotFound : WebDavResult
    data object NetworkError : WebDavResult
    data object InvalidBackup : WebDavResult
    data object StorageError : WebDavResult
    data class HttpError(val status: Int) : WebDavResult
}

class WebDavBackupClient(
    private val backups: UserBackupManager,
    private val privacy: PrivacyConsentManager,
) {
    suspend fun testConnection(config: WebDavConfig) = execute(config, "OPTIONS")
    suspend fun uploadBackup(config: WebDavConfig) = execute(config, "PUT")
    suspend fun restoreBackup(config: WebDavConfig) = execute(config, "GET")

    private suspend fun execute(config: WebDavConfig, method: String): WebDavResult = withContext(Dispatchers.IO) {
        if (!privacy.isConsented()) return@withContext WebDavResult.ConsentRequired
        val base = httpEndpoint(config.baseUrl) ?: return@withContext WebDavResult.InvalidConfig
        val name = config.remoteFileName
        if (base.rawQuery != null || name.isBlank() || name in listOf(".", "..") ||
            '/' in name || '\\' in name || ':' in config.username
        ) return@withContext WebDavResult.InvalidConfig

        val path = URLEncoder.encode(name, "UTF-8").replace("+", "%20")
        val uri = if (method == "OPTIONS") base else
            httpEndpoint("${base.toASCIIString().trimEnd('/')}/$path") ?: return@withContext WebDavResult.InvalidConfig
        val credentials = Base64.getEncoder().encodeToString("${config.username}:${config.password}".toByteArray())
        try {
            val bytes = if (method == "PUT") backups.exportJson().toByteArray() else null
            privacy.request(uri, { WebDavResult.ConsentRequired }) { connection ->
                connection.requestMethod = method
                connection.setRequestProperty("Authorization", "Basic $credentials")
                if (bytes != null) {
                    connection.doOutput = true
                    connection.setFixedLengthStreamingMode(bytes.size)
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    connection.outputStream.use { it.write(bytes) }
                }
                when (val code = connection.responseCode) {
                    401 -> WebDavResult.Unauthorized
                    404 -> WebDavResult.NotFound
                    in 200..299 -> if (method == "GET") {
                        val reader = InputStreamReader(connection.inputStream, Charsets.UTF_8.newDecoder())
                        WebDavResult.Restored(backups.importJson(reader))
                    } else WebDavResult.Success
                    else -> WebDavResult.HttpError(code)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            WebDavResult.NetworkError
        } catch (_: IllegalArgumentException) {
            WebDavResult.InvalidBackup
        } catch (_: android.database.SQLException) {
            WebDavResult.StorageError
        }
    }
}
