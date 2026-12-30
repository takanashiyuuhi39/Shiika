package me.yuuhi39.shiika.data

import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.InputStream
import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.runBlocking

class CustomFontManagerTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val manager = CustomFontManager(context)
    private val dir = File(context.filesDir, "fonts")

    @Test fun fontsSurviveReopenWithSafeStableNamesAndDeleteById() = runBlocking {
        val builtin = manager.defaultFont
        assertEquals("霞鹜文楷", builtin.displayName)
        assertTrue(builtin.builtIn && builtin.sizeBytes > 0)
        assertFalse(manager.deleteFont(builtin.id))
        assertNull(manager.resolveFontFile("../poetry_full.db"))
        for (magic in listOf("\u0000\u0001\u0000\u0000", "OTTO", "true", "ttcf")) {
            val data = (magic + "sample").toByteArray()
            val result = manager.importFont("../../自 选\\字.ttf", data.inputStream())
            val font = (result as FontImportResult.Installed).font
            val reopened = CustomFontManager(context)
            assertEquals(font, reopened.listFonts().single())
            assertEquals("自 选_字", font.displayName)
            assertEquals(data.size.toLong(), font.sizeBytes)
            val file = checkNotNull(reopened.resolveFontFile(font.id))
            assertEquals(dir, file.parentFile)
            assertArrayEquals(data, file.readBytes())
            assertTrue(manager.deleteFont(font.id))
            assertFalse(file.exists())
            assertNull(reopened.resolveFontFile(font.id))
        }
    }

    @Test fun invalidShortAndOversizedInputsLeaveNoFiles() = runBlocking {
        for (bytes in listOf("test".toByteArray(), byteArrayOf(0, 1))) {
            assertEquals(FontImportResult.InvalidHeader, manager.importFont("坏", bytes.inputStream()))
        }
        val oversized = object : InputStream() {
            override fun read() = error("expected buffered reads")
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                "OTTO".toByteArray().copyInto(b, off)
                return len
            }
        }
        assertEquals(FontImportResult.TooLarge, manager.importFont("过大", oversized))
        assertTrue(dir.list().orEmpty().isEmpty())
    }
}
