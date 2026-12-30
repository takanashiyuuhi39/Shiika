package me.yuuhi39.shiika

import android.content.Context
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.widget.FrameLayout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileNotFoundException
import java.security.KeyStoreException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import me.yuuhi39.shiika.data.CustomFontManager
import me.yuuhi39.shiika.data.DatabaseFactory
import me.yuuhi39.shiika.data.FontImportResult
import me.yuuhi39.shiika.data.LocalPrivacyConsentManager
import me.yuuhi39.shiika.data.OfflinePackManager
import me.yuuhi39.shiika.data.PackState
import me.yuuhi39.shiika.data.PackType
import me.yuuhi39.shiika.data.TextAnchor
import me.yuuhi39.shiika.data.UserBackupManager
import me.yuuhi39.shiika.data.WebDavBackupClient
import me.yuuhi39.shiika.settings.ReaderPreferencesRepository
import me.yuuhi39.shiika.settings.StoredWebDavSettings
import me.yuuhi39.shiika.settings.WebDavSettingsStore
import me.yuuhi39.shiika.ui.reader.READER_ASSET_HOST
import me.yuuhi39.shiika.ui.reader.ReaderBridgeListener
import me.yuuhi39.shiika.ui.reader.ReaderSelectionEvent
import me.yuuhi39.shiika.ui.reader.ShareCardRenderer
import me.yuuhi39.shiika.ui.reader.ShiikaWebView
import me.yuuhi39.shiika.ui.reader.buildCustomFontUrl
import me.yuuhi39.shiika.ui.settings.LicensesRepository
import me.yuuhi39.shiika.ui.settings.LicensesScreenContent
import me.yuuhi39.shiika.ui.settings.SettingsScreenContent
import me.yuuhi39.shiika.ui.settings.SettingsViewModel
import me.yuuhi39.shiika.ui.theme.ShiikaTheme
import me.yuuhi39.shiika.ui.theme.loadReaderFontFamily
import me.yuuhi39.shiika.ui.theme.loadWenKaiFontFamily
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsPhase4BTest {

    private val p0 = "银烛秋光冷画屏，轻罗小扇扑流萤。"
    private val p1 = "前𠮷一二三四五六七明月八九十甲乙丙丁戊后"
    private val targetWord = "明月"

    private fun fakeRequest(url: String): WebResourceRequest = object : WebResourceRequest {
        override fun getUrl(): Uri = Uri.parse(url)
        override fun isForMainFrame(): Boolean = false
        override fun isRedirect(): Boolean = false
        override fun hasGesture(): Boolean = false
        override fun getMethod(): String = "GET"
        override fun getRequestHeaders(): Map<String, String> = emptyMap()
    }

    private fun payloadJson(writingMode: String, customFontUrl: String): String = JSONObject().apply {
        put("poemId", "test:phase4b:font")
        put("title", "自定义字体与 R1 偏移回归验证")
        put("authorId", "author:test")
        put("authorName", "测试作者")
        put("dynastyName", "唐")
        put("paragraphs", JSONArray().put(p0).put(p1))
        put("chenziSpans", JSONArray())
        put("variants", JSONArray())
        put(
            "style",
            JSONObject().apply {
                put("theme", "xuan_paper")
                put("writingMode", writingMode)
                put("fontSizeSp", 20.0)
                put("lineHeightMultiplier", 2.05)
                put("letterSpacingEm", 0.06)
                put("pagePaddingDp", 16)
                put("customFontUrl", customFontUrl)
            },
        )
    }.toString()

    private fun selectRangeJs(paraIndex: Int, startUtf16: Int, endUtf16: Int): String = """
        (function() {
            var p = document.querySelector('[data-paragraph-index="$paraIndex"]');
            if (!p || !p.firstChild) return 'MISSING';
            var sel = window.getSelection();
            sel.removeAllRanges();
            var range = document.createRange();
            range.setStart(p.firstChild, $startUtf16);
            range.setEnd(p.firstChild, $endUtf16);
            sel.addRange(range);
            window.ShiikaReader.forceReportSelection();
            return 'OK';
        })();
    """.trimIndent()

    private fun evalString(wv: ShiikaWebView, script: String): String {
        val latch = CountDownLatch(1)
        val out = AtomicReference("")
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            wv.evaluateJavascript(script) { value ->
                out.set(value ?: "")
                latch.countDown()
            }
        }
        assertTrue("JS eval timed out", latch.await(5, TimeUnit.SECONDS))
        return out.get()
    }

    private fun waitForLayout(wv: ShiikaWebView) {
        val latch = CountDownLatch(1)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            wv.evaluateJavascript("requestAnimationFrame(() => requestAnimationFrame(() => {}));") {
                wv.postDelayed({ latch.countDown() }, 250)
            }
        }
        assertTrue(latch.await(5, TimeUnit.SECONDS))
    }

    private fun awaitSelection(
        wv: ShiikaWebView,
        predicate: (ReaderSelectionEvent) -> Boolean,
        trigger: () -> Unit,
    ): ReaderSelectionEvent {
        val latch = CountDownLatch(1)
        val result = AtomicReference<ReaderSelectionEvent>()
        wv.jsBridge.listener = object : ReaderBridgeListener {
            override fun onSelectionChanged(event: ReaderSelectionEvent) {
                if (predicate(event) && result.compareAndSet(null, event)) {
                    latch.countDown()
                }
            }
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync { trigger() }
        assertTrue("Timed out waiting for selection callback", latch.await(10, TimeUnit.SECONDS))
        return checkNotNull(result.get())
    }

    private fun withLoadedWebView(block: (ShiikaWebView) -> Unit) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val readyLatch = CountDownLatch(1)
            val webViewRef = AtomicReference<ShiikaWebView>()
            val hostRef = AtomicReference<FrameLayout>()

            scenario.onActivity { activity ->
                val host = FrameLayout(activity)
                val wv = ShiikaWebView(activity)
                host.addView(
                    wv,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    ),
                )
                activity.addContentView(host, ViewGroup.LayoutParams(1080, 1920))
                wv.whenReady { readyLatch.countDown() }
                hostRef.set(host)
                webViewRef.set(wv)
            }

            assertTrue("ShiikaWebView did not become ready", readyLatch.await(15, TimeUnit.SECONDS))
            instrumentation.waitForIdleSync()

            try {
                block(webViewRef.get())
            } finally {
                scenario.onActivity {
                    val wv = webViewRef.get()
                    val host = hostRef.get()
                    (host?.parent as? ViewGroup)?.removeView(host)
                    wv?.destroySafely()
                }
            }
        }
    }

    @Test
    fun webViewClientWhitelistBlocksExternalAndCustomFontPreservesR1Offsets() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val fontManager = CustomFontManager(context)
        val imported = context.assets.open("fonts/LXGWWenKai-Regular.ttf").use { stream ->
            fontManager.importFont("测试楷体.ttf", stream)
        }
        assertTrue("Expected Installed font, got $imported", imported is FontImportResult.Installed)
        val fontInfo = (imported as FontImportResult.Installed).font
        val fontUrl = buildCustomFontUrl(fontInfo.fileName)

        val start = p1.indexOf(targetWord)
        val expectedAnchor = TextAnchor.from(p1, 1, start, start + targetWord.length)

        try {
            withLoadedWebView { wv ->
                // 1. Whitelist checks
                val readerResp = wv.readerClient.shouldInterceptRequest(
                    wv,
                    fakeRequest("https://$READER_ASSET_HOST/assets/reader/index.html"),
                )
                assertNotEquals(403, readerResp.statusCode)
                assertNotNull(readerResp.data)
                readerResp.data?.close()

                val builtInFontResp = wv.readerClient.shouldInterceptRequest(
                    wv,
                    fakeRequest("https://$READER_ASSET_HOST/assets/fonts/LXGWWenKai-Regular.ttf"),
                )
                assertNotEquals(403, builtInFontResp.statusCode)
                assertNotNull(builtInFontResp.data)
                builtInFontResp.data?.close()

                val customFontResp = wv.readerClient.shouldInterceptRequest(wv, fakeRequest(fontUrl))
                assertEquals("Custom font should return 200", 200, customFontResp.statusCode)
                assertEquals("font/ttf", customFontResp.mimeType)
                assertNotNull(customFontResp.data)
                customFontResp.data?.use { stream ->
                    assertTrue("Custom font stream should be non-empty", stream.read() != -1)
                }

                // 2. Traversal & external requests MUST return 403 and be logged as blocked.
                val traversalResp = wv.readerClient.shouldInterceptRequest(
                    wv,
                    fakeRequest("https://$READER_ASSET_HOST/custom-fonts/../user_data.db"),
                )
                assertEquals(403, traversalResp.statusCode)

                val externalResp = wv.readerClient.shouldInterceptRequest(
                    wv,
                    fakeRequest("https://example.com/evil.ttf"),
                )
                assertEquals(403, externalResp.statusCode)
                assertTrue(wv.blockedExternalRequests.contains("https://example.com/evil.ttf"))
                assertTrue(wv.blockedExternalRequests.any { it.contains("user_data.db") })

                val blockedCountBeforeRender = wv.blockedExternalRequests.size

                // 3. Apply custom font in BOTH horizontal-tb & vertical-rl and verify R1 UTF-16 offsets.
                for (mode in listOf("horizontal-tb", "vertical-rl")) {
                    InstrumentationRegistry.getInstrumentation().runOnMainSync {
                        wv.renderPayloadJson(payloadJson(mode, fontUrl))
                    }
                    waitForLayout(wv)

                    val styleCheck = evalString(
                        wv,
                        """
                        (function() {
                            var s = document.getElementById('shiika-custom-font');
                            var varFont = document.documentElement.style.getPropertyValue('--reader-font');
                            return (s ? 'YES' : 'NO') + '|' + varFont;
                        })();
                        """.trimIndent(),
                    ).trim('"')
                    assertTrue("Expected <style id='shiika-custom-font'> injected ($mode): $styleCheck", styleCheck.startsWith("YES|"))
                    assertTrue("Expected ShiikaCustomFont_ in --reader-font ($mode): $styleCheck", styleCheck.contains("ShiikaCustomFont_"))

                    val event = awaitSelection(
                        wv = wv,
                        predicate = { !it.isCleared && it.isValidSingleParagraph && it.rect.writingMode == mode },
                    ) {
                        wv.evaluateJavascript(selectRangeJs(1, start, start + targetWord.length)) { r ->
                            assertEquals("\"OK\"", r)
                        }
                    }
                    assertEquals(expectedAnchor.paragraphIndex, event.paragraphIdx)
                    assertEquals(expectedAnchor.startOffset, event.utf16Start)
                    assertEquals(expectedAnchor.endOffset, event.utf16End)
                    assertEquals(expectedAnchor.quotedText, event.quoted)
                    assertEquals(expectedAnchor.prefixContext, event.prefix)
                    assertEquals(expectedAnchor.suffixContext, event.suffix)
                    assertTrue(event.rect.hasValidBounds)
                }

                assertEquals(
                    "Rendering with custom font must trigger ZERO additional blocked requests",
                    blockedCountBeforeRender,
                    wv.blockedExternalRequests.size,
                )

                // 4. Clearing customFontUrl removes dynamic @font-face style and restores WenKai.
                InstrumentationRegistry.getInstrumentation().runOnMainSync {
                    wv.evaluateJavascript(
                        """window.ShiikaReader.updateStyle({ theme: "xuan_paper", customFontUrl: "" });""",
                        null,
                    )
                }
                waitForLayout(wv)
                val clearedCheck = evalString(
                    wv,
                    """
                    (function() {
                        var s = document.getElementById('shiika-custom-font');
                        var varFont = document.documentElement.style.getPropertyValue('--reader-font');
                        return (s ? 'PRESENT' : 'REMOVED') + '|' + varFont;
                    })();
                    """.trimIndent(),
                ).trim('"')
                assertTrue("Expected dynamic style removed: $clearedCheck", clearedCheck.startsWith("REMOVED|"))
                assertTrue("Expected fallback to LXGW WenKai: $clearedCheck", clearedCheck.contains("LXGW WenKai"))
            }
        } finally {
            fontManager.deleteFont(fontInfo.id)
        }
    }

    @Test
    fun customFontImportSwitchDeleteFallbackAndCorruptFontSafety() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val fontManager = CustomFontManager(context)
        assertEquals("default", fontManager.defaultFont.id)
        assertEquals("霞鹜文楷", fontManager.defaultFont.displayName)
        assertTrue(fontManager.defaultFont.builtIn)

        // Invalid font header rejected cleanly.
        val badResult = fontManager.importFont("bad.ttf", ByteArrayInputStream("NOTAFONT".toByteArray()))
        assertEquals(FontImportResult.InvalidHeader, badResult)

        // Valid font import -> list -> resolve -> load Compose & ShareCard typeface -> delete fallback.
        val installedResult = context.assets.open("fonts/LXGWWenKai-Regular.ttf").use { stream ->
            fontManager.importFont("测试备选.ttf", stream)
        }
        assertTrue(installedResult is FontImportResult.Installed)
        val installed = (installedResult as FontImportResult.Installed).font
        val corruptTemp = File(context.cacheDir, "corrupt_font_test.ttf").apply {
            writeBytes(byteArrayOf(0x00, 0x01, 0x00, 0x00, 0x11, 0x22, 0x33))
        }
        try {
            assertTrue(fontManager.listFonts().any { it.id == installed.id })
            val resolved = fontManager.resolveFontFile(installed.id)
            assertNotNull(resolved)
            assertTrue(resolved!!.isFile)

            // Valid font loads in both Compose and ShareCardRenderer.
            assertNotNull(loadReaderFontFamily(context, resolved))
            assertNotNull(ShareCardRenderer.loadTypeface(context, resolved))

            // Corrupt font file silently falls back to default WenKai without crashing.
            val wenKaiFamily = loadWenKaiFontFamily(context)
            assertEquals(wenKaiFamily, loadReaderFontFamily(context, corruptTemp))
            assertEquals(ShareCardRenderer.loadWenKaiTypeface(context), ShareCardRenderer.loadTypeface(context, corruptTemp))

            // Delete and verify fallback resolution returns null (caller falls back to "default").
            assertTrue(fontManager.deleteFont(installed.id))
            assertNull(fontManager.resolveFontFile(installed.id))
            assertFalse(fontManager.listFonts().any { it.id == installed.id })
        } finally {
            fontManager.deleteFont(installed.id)
            corruptTemp.delete()
        }
    }

    @Test
    fun keystoreFailureClearsLegacyAndStalePasswordsWithoutSavingPlaintext() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = context.getSharedPreferences("shiika_webdav_prefs", Context.MODE_PRIVATE)
        val normal = WebDavSettingsStore(context)
        val original = normal.load()
        val unavailable = WebDavSettingsStore(context) { throw KeyStoreException("Unavailable") }
        val sample = StoredWebDavSettings(username = "reader", password = "session-only-value")
        try {
            normal.clear()
            assertTrue(prefs.edit().putString("password_plain", "legacy").commit())
            assertEquals("", unavailable.load().password)
            assertFalse(prefs.contains("password_plain"))

            assertTrue(normal.save(sample.copy(password = "previous")))
            assertTrue(prefs.contains("password_enc"))
            assertTrue(prefs.edit().putString("password_plain", "legacy").commit())
            assertFalse(unavailable.save(sample))
            assertFalse(prefs.contains("password_plain"))
            assertFalse(prefs.contains("password_enc"))
            assertTrue(prefs.all.values.none { it.toString().contains(sample.password) })
            val xml = File(context.applicationInfo.dataDir, "shared_prefs/shiika_webdav_prefs.xml").readText()
            assertFalse(xml.contains(sample.password) || xml.contains("legacy") || xml.contains("previous"))
            assertEquals(sample.copy(password = ""), WebDavSettingsStore(context).load())
            assertTrue(unavailable.save(sample.copy(password = "")))
        } finally {
            normal.save(original)
        }
    }

    private fun withSettings(block: suspend (SettingsViewModel) -> Unit) = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val normal = WebDavSettingsStore(context)
        val original = normal.load()
        val unavailable = WebDavSettingsStore(context) { throw KeyStoreException("Unavailable") }
        val privacy = LocalPrivacyConsentManager()
        DatabaseFactory(context).use { databases ->
            val backup = UserBackupManager(databases)
            val vm = SettingsViewModel(
                OfflinePackManager(databases, privacy), CustomFontManager(context),
                backup, WebDavBackupClient(backup, privacy), ReaderPreferencesRepository(context),
                privacy, unavailable,
            )
            try {
                block(vm)
            } finally {
                vm.viewModelScope.cancel()
                normal.save(original)
            }
        }
    }

    private suspend fun noticeAfter(vm: SettingsViewModel, action: () -> Unit) = withTimeout(10_000) {
        val notice = async(start = CoroutineStart.UNDISPATCHED) { vm.notices.first() }
        InstrumentationRegistry.getInstrumentation().runOnMainSync { action() }
        notice.await()
    }

    @Test
    fun failedEncryptionKeepsOnlySessionPasswordAndNotifiesReader() = withSettings { vm ->
        val notice = noticeAfter(vm) {
            vm.updateWebDavSettings { it.copy(password = "session-only-value") }
        }
        assertTrue(notice.message.contains("本次"))
        assertFalse(notice.message.any { it in 'a'..'z' || it in 'A'..'Z' })
        assertTrue(vm.webDavSettings.value.password == "session-only-value")
        assertTrue(noticeAfter(vm) { vm.testWebDavConnection(false) }.needsConsent)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertTrue(WebDavSettingsStore(context).load().password.isEmpty())
    }

    @Test
    fun missingOrRevokedFontDocumentReturnsAReadableError() = withSettings { vm ->
        for (failure in listOf(FileNotFoundException(), SecurityException())) {
            val notice = noticeAfter(vm) { vm.importFont("测试字体", false) { throw failure } }
            assertEquals("读取字体文件失败，请重试", notice.message)
        }
    }

    @Test
    fun settingsAndLicensesScreensRenderWithoutCrashAndLoadOfflineLicenses() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val docs = LicensesRepository.loadAll(context)
        assertEquals(5, docs.size)
        docs.forEach { doc ->
            assertTrue("License fullText should be non-empty for ${doc.id}", doc.fullText.length > 100)
        }

        // Verify WebDavSettingsStore round-trip and masked toString().
        val store = WebDavSettingsStore(context)
        val original = store.load()
        try {
            val sample = StoredWebDavSettings(
                baseUrl = "https://dav.example.com/shiika",
                username = "reader",
                password = "secret-password-value",
                remoteFileName = "backup.json",
            )
            assertFalse("toString() must mask password", sample.toString().contains("secret-password-value"))
            assertTrue(store.save(sample))
            val loaded = store.load()
            assertEquals(sample.baseUrl, loaded.baseUrl)
            assertEquals(sample.username, loaded.username)
            assertEquals(sample.password, loaded.password)
            assertEquals(sample.remoteFileName, loaded.remoteFileName)
        } finally {
            store.save(original)
        }

        // Render SettingsScreenContent and LicensesScreenContent across all 3 themes.
        val uncaughtError = AtomicReference<Throwable?>()
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            uncaughtError.compareAndSet(null, throwable)
            prevHandler?.uncaughtException(thread, throwable)
        }

        val instrumentation = InstrumentationRegistry.getInstrumentation()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val themeState = mutableStateOf("xuan_paper")
                val showLicensesState = mutableStateOf(false)
                val composeViewRef = AtomicReference<ComposeView>()
                val fontManager = CustomFontManager(context)
                val samplePacks = mapOf(
                    PackType.POETRY_FULL to PackState("poetry_core.db", 0L, false),
                    PackType.DICTIONARY to PackState("dict_static.db", 12 * 1024 * 1024L, true),
                )

                scenario.onActivity { activity ->
                    val composeView = ComposeView(activity).apply {
                        setContent {
                            ShiikaTheme(themeKey = themeState.value) {
                                if (showLicensesState.value) {
                                    LicensesScreenContent(
                                        isTrad = false,
                                        documents = docs,
                                        onBack = {},
                                    )
                                } else {
                                    SettingsScreenContent(
                                        isTrad = false,
                                        packStates = samplePacks,
                                        activePackOp = null,
                                        defaultFont = fontManager.defaultFont,
                                        customFonts = emptyList(),
                                        activeFontId = "default",
                                        onlineConsent = false,
                                        webDavSettings = StoredWebDavSettings(),
                                        backupBusy = false,
                                        webDavBusy = false,
                                        onBack = {},
                                        onOpenLicenses = {},
                                        onRequestImportPack = {},
                                        onDownloadPack = { _, _, _ -> },
                                        onCancelPackDownload = {},
                                        onRemovePack = {},
                                        onRequestImportFont = {},
                                        onSelectFont = {},
                                        onDeleteFont = {},
                                        onExportBackup = {},
                                        onImportBackup = {},
                                        onWebDavSettingsChange = {},
                                        onTestWebDav = {},
                                        onUploadWebDav = {},
                                        onRestoreWebDav = {},
                                        onOnlineConsentChange = {},
                                    )
                                }
                            }
                        }
                    }
                    activity.addContentView(
                        composeView,
                        ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        ),
                    )
                    composeViewRef.set(composeView)
                }

                try {
                    for (theme in listOf("xuan_paper", "eye_care", "dark")) {
                        instrumentation.runOnMainSync {
                            showLicensesState.value = false
                            themeState.value = theme
                        }
                        instrumentation.waitForIdleSync()

                        instrumentation.runOnMainSync {
                            showLicensesState.value = true
                        }
                        instrumentation.waitForIdleSync()
                    }
                    assertNull(uncaughtError.get())
                } finally {
                    scenario.onActivity {
                        val cv = composeViewRef.get()
                        (cv?.parent as? ViewGroup)?.removeView(cv)
                    }
                }
            }
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(prevHandler)
        }
    }
}
