package me.yuuhi39.shiika.data

import android.content.Context
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class FontInfo(
    val id: String, val displayName: String, val fileName: String, val sizeBytes: Long,
    val builtIn: Boolean = false,
)

sealed interface FontImportResult {
    data class Installed(val font: FontInfo) : FontImportResult
    data object InvalidHeader : FontImportResult
    data object TooLarge : FontImportResult
    data object IoError : FontImportResult
}

class CustomFontManager(context: Context) {
    private val app = context.applicationContext
    private val dir = File(app.filesDir, "fonts")
    val defaultFont by lazy {
        val file = "LXGWWenKai-Regular.ttf"
        val size = app.assets.open("fonts/$file").use { it.available().toLong() }
        FontInfo("default", "霞鹜文楷", file, size, builtIn = true)
    }

    // Store both id and safe display name in the atomic filename. No separate
    // index can be left behind on crash, deletion or failed import.
    fun listFonts(): List<FontInfo> = dir.listFiles().orEmpty().mapNotNull { file ->
        val match = FILE_NAME.matchEntire(file.name) ?: return@mapNotNull null
        if (!file.isFile || Files.isSymbolicLink(file.toPath())) return@mapNotNull null
        FontInfo(match.groupValues[1], match.groupValues[2], file.name, file.length())
    }.sortedWith(compareBy(FontInfo::displayName, FontInfo::id))

    /** Built-in font is loaded from assets/fonts, never from a user-controlled path. */
    fun resolveFontFile(fontId: String): File? =
        listFonts().firstOrNull { it.id == fontId }?.let { File(dir, it.fileName) }

    fun deleteFont(fontId: String) = resolveFontFile(fontId)?.delete() == true

    suspend fun importFont(displayName: String, input: InputStream): FontImportResult = withContext(Dispatchers.IO) {
        try {
            val source = input.buffered()
            val header = ByteArray(4)
            for (i in header.indices) {
                val byte = source.read()
                if (byte < 0) return@withContext FontImportResult.InvalidHeader
                header[i] = byte.toByte()
            }
            val extension = when (ByteBuffer.wrap(header).int) {
                0x00010000, 0x74727565 -> "ttf" // TrueType, Apple true
                0x4f54544f -> "otf" // OTTO
                0x74746366 -> "ttc" // ttcf
                else -> return@withContext FontImportResult.InvalidHeader
            }
            val id = UUID.randomUUID().toString()
            val name = displayName.replace(EXTENSION, "").replace(UNSAFE, "_")
                .take(48).trimEnd { it.isHighSurrogate() }.trim(' ', '_').ifEmpty { "自定义字体" }
            val target = File(dir, "$id-$name.$extension")
            dir.mkdirs()
            val temp = File.createTempFile("font-", ".tmp", dir)
            try {
                temp.outputStream().use { output ->
                    output.write(header)
                    var size = header.size
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = source.read(buffer)
                        if (n == -1) break
                        size += n
                        if (size > MAX_SIZE) return@withContext FontImportResult.TooLarge
                        output.write(buffer, 0, n)
                    }
                    output.fd.sync()
                }
                Files.move(temp.toPath(), target.toPath(), ATOMIC_MOVE)
                FontImportResult.Installed(FontInfo(id, name, target.name, target.length()))
            } finally {
                temp.delete()
            }
        } catch (_: IOException) {
            FontImportResult.IoError
        }
    }

    private companion object {
        const val MAX_SIZE = 40 * 1024 * 1024
        val EXTENSION = Regex("\\.(ttf|otf|ttc)$", RegexOption.IGNORE_CASE)
        val UNSAFE = Regex("[^\\p{L}\\p{N} _-]+")
        val FILE_NAME = Regex("([0-9a-f-]{36})-([\\p{L}\\p{N} _-]+)\\.(ttf|otf|ttc)")
    }
}
