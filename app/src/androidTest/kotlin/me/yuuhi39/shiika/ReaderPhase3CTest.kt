package me.yuuhi39.shiika

import android.content.Intent
import android.graphics.BitmapFactory
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import me.yuuhi39.shiika.data.Excerpt
import me.yuuhi39.shiika.data.Note
import me.yuuhi39.shiika.data.NoteType
import me.yuuhi39.shiika.data.TextAnchor
import me.yuuhi39.shiika.prosody.ProsodyEngine
import me.yuuhi39.shiika.prosody.RhymeSystem
import me.yuuhi39.shiika.settings.PoemAppearanceOverride
import me.yuuhi39.shiika.ui.home.splitFeaturedLineColumns
import me.yuuhi39.shiika.ui.reader.ReaderBridgeListener
import me.yuuhi39.shiika.ui.reader.ReaderSelectionEvent
import me.yuuhi39.shiika.ui.reader.ShareCardPalette
import me.yuuhi39.shiika.ui.reader.ShareCardRenderer
import me.yuuhi39.shiika.ui.reader.ShareCardRequest
import me.yuuhi39.shiika.ui.reader.ShareCardSheet
import me.yuuhi39.shiika.ui.reader.ShareCardSheetInternal
import me.yuuhi39.shiika.ui.reader.ShareCardTemplate
import me.yuuhi39.shiika.ui.reader.ShiikaWebView
import me.yuuhi39.shiika.ui.reader.buildHighlightsJson
import me.yuuhi39.shiika.ui.reader.buildProsodyJson
import me.yuuhi39.shiika.ui.theme.ShiikaTheme
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderPhase3CTest {

    private val p0 = "银烛秋光冷画屏，轻罗小扇扑流萤。"
    private val p1 = "天阶夜色凉如水，卧看牵牛织女星。"
    private val p2 = "前𠮷一二三四五六七明月八九十甲乙丙丁戊后"
    private val targetWord = "明月"
    private val annotationNoteId = "note-phase3c-1"

    private fun testPayloadJson(writingMode: String, paragraphs: List<String>): String = JSONObject().apply {
        put("poemId", "test:phase3c:prosody")
        put("title", "Phase 3C 格律角标与 R1 回归测试")
        put("authorId", "author:test")
        put("authorName", "杜牧")
        put("dynastyName", "唐")
        put("isTrad", false)
        put("paragraphs", JSONArray(paragraphs))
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
            },
        )
    }.toString()

    private fun selectRangeByPlainOffsetJs(paraIndex: Int, startUtf16: Int, endUtf16: Int): String = """
        (function() {
            var p = document.querySelector('[data-paragraph-index="$paraIndex"]');
            if (!p) return 'MISSING_P';
            var walker = document.createTreeWalker(p, NodeFilter.SHOW_TEXT, null);
            var pos = 0;
            var sNode = null, sOff = 0, eNode = null, eOff = 0;
            var n;
            while ((n = walker.nextNode()) !== null) {
                var len = (n.data || '').length;
                if (sNode === null && pos + len >= $startUtf16) {
                    sNode = n;
                    sOff = $startUtf16 - pos;
                }
                if (eNode === null && pos + len >= $endUtf16) {
                    eNode = n;
                    eOff = $endUtf16 - pos;
                    break;
                }
                pos += len;
            }
            if (!sNode || !eNode) return 'RANGE_NOT_FOUND';
            var sel = window.getSelection();
            sel.removeAllRanges();
            var range = document.createRange();
            range.setStart(sNode, sOff);
            range.setEnd(eNode, eOff);
            sel.addRange(range);
            window.ShiikaReader.forceReportSelection();
            return 'OK';
        })();
    """.trimIndent()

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

    private fun waitForLayout(wv: ShiikaWebView) {
        val latch = CountDownLatch(1)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            wv.evaluateJavascript("requestAnimationFrame(() => requestAnimationFrame(() => {}));") {
                wv.postDelayed({ latch.countDown() }, 250)
            }
        }
        assertTrue(latch.await(5, TimeUnit.SECONDS))
    }

    private fun evalString(wv: ShiikaWebView, script: String): String {
        val latch = CountDownLatch(1)
        val out = AtomicReference<String>("")
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            wv.evaluateJavascript(script) { value ->
                out.set(value ?: "")
                latch.countDown()
            }
        }
        assertTrue("JS eval timed out", latch.await(5, TimeUnit.SECONDS))
        return out.get()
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

    @Test
    fun prosodyOverlayPreservesUtf16OffsetsSurrogatePairsAndHighlights() {
        // Test 1A: Regulated quatrain rhyme detection + prosody marks in both modes.
        val regulatedContent = "$p0\n$p1"
        val regulatedAnalysis = ProsodyEngine.analyze(
            text = regulatedContent,
            subgenre = "QIJUE",
            dynastyId = "tang",
            system = RhymeSystem.PINGSHUI,
            formCategory = "SHI",
        )
        val regulatedProsodyJson = buildProsodyJson(regulatedContent, regulatedAnalysis, showPingZe = true, showRhyme = true)

        // Test 1B: Surrogate pair paragraph + overlapping excerpt/annotation highlights + prosody marks.
        val combinedParagraphs = listOf(p0, p1, p2)
        val combinedContent = combinedParagraphs.joinToString("\n")
        val combinedAnalysis = ProsodyEngine.analyze(
            text = combinedContent,
            system = RhymeSystem.PINGSHUI,
        )
        val combinedProsodyJson = buildProsodyJson(combinedContent, combinedAnalysis, showPingZe = true, showRhyme = true)

        val targetStart = p2.indexOf(targetWord)
        val targetEnd = targetStart + targetWord.length
        val expectedAnchor = TextAnchor.from(p2, 2, targetStart, targetEnd)

        val excerptAnchor = TextAnchor.from(p2, 2, p2.indexOf("𠮷"), p2.indexOf("明") + 1)
        val annAnchor = TextAnchor.from(p2, 2, targetStart, targetStart + 4)
        val highlightsJson = buildHighlightsJson(
            excerpts = listOf(
                Excerpt(id = "ex-3c-1", poemId = "test:phase3c:prosody", anchor = excerptAnchor, isTrad = false),
            ),
            notes = listOf(
                Note(
                    id = annotationNoteId,
                    poemId = "test:phase3c:prosody",
                    noteType = NoteType.ANNOTATION,
                    anchor = annAnchor,
                    body = "格律叠加批注测试",
                ),
            ),
            isTrad = false,
        )

        withLoadedWebView { wv ->
            // Verify regulated quatrain renders ping, ze, both, and rhyme attributes without altering text.
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                wv.renderPayloadJson(testPayloadJson("horizontal-tb", listOf(p0, p1)))
                wv.updateProsodyJson(regulatedProsodyJson)
            }
            waitForLayout(wv)

            val regulatedStats = evalString(
                wv,
                """
                (function() {
                    var ping = document.querySelectorAll('[data-prosody-tone="ping"]').length;
                    var ze = document.querySelectorAll('[data-prosody-tone="ze"]').length;
                    var both = document.querySelectorAll('[data-prosody-tone="both"]').length;
                    var rhyme = document.querySelectorAll('[data-prosody-rhyme="true"]').length;
                    var p0Text = document.querySelector('[data-paragraph-index="0"]').textContent;
                    var p1Text = document.querySelector('[data-paragraph-index="1"]').textContent;
                    return ping + ':' + ze + ':' + both + ':' + rhyme + ':' + (p0Text.length) + ':' + (p1Text.length);
                })();
                """.trimIndent(),
            ).trim('"').split(":")
            assertTrue("Expected ping marks > 0, got $regulatedStats", regulatedStats[0].toInt() > 0)
            assertTrue("Expected ze marks > 0, got $regulatedStats", regulatedStats[1].toInt() > 0)
            assertTrue("Expected polyphonic both marks >= 1 (看/重等), got $regulatedStats", regulatedStats[2].toInt() >= 1)
            assertEquals("Expected 3 rhyme positions (屏/萤/星)", 3, regulatedStats[3].toInt())
            assertEquals("Paragraph 0 UTF-16 length must not change", p0.length, regulatedStats[4].toInt())
            assertEquals("Paragraph 1 UTF-16 length must not change", p1.length, regulatedStats[5].toInt())

            // Verify surrogate pair + highlights + prosody in BOTH horizontal-tb and vertical-rl.
            for (mode in listOf("horizontal-tb", "vertical-rl")) {
                InstrumentationRegistry.getInstrumentation().runOnMainSync {
                    wv.renderPayloadJson(testPayloadJson(mode, combinedParagraphs))
                    wv.updateHighlightsJson(highlightsJson)
                    wv.updateProsodyJson(combinedProsodyJson)
                }
                waitForLayout(wv)

                val domCheck = evalString(
                    wv,
                    """
                    (function() {
                        var p2 = document.querySelector('[data-paragraph-index="2"]');
                        var prosodySpans = p2.querySelectorAll('[data-prosody-tone]').length;
                        var nonContentInBody = document.querySelectorAll('.poem-body [data-non-content]').length;
                        var ex = p2.querySelectorAll('.user-excerpt').length;
                        var an = p2.querySelectorAll('.user-annotation[data-note-id="$annotationNoteId"]').length;
                        return prosodySpans + ':' + nonContentInBody + ':' + ex + ':' + an + ':' + p2.textContent.length;
                    })();
                    """.trimIndent(),
                ).trim('"').split(":")
                assertTrue("Expected prosody spans in p2 ($mode), got $domCheck", domCheck[0].toInt() >= 10)
                assertEquals("Must NOT inject data-non-content nodes into poem body ($mode)", 0, domCheck[1].toInt())
                assertTrue("Expected excerpt spans preserved ($mode)", domCheck[2].toInt() >= 1)
                assertTrue("Expected annotation spans preserved ($mode)", domCheck[3].toInt() >= 1)
                assertEquals("UTF-16 length of p2 with 𠮷 must match exactly ($mode)", p2.length, domCheck[4].toInt())

                val event = awaitSelection(
                    wv = wv,
                    predicate = { !it.isCleared && it.isValidSingleParagraph && it.rect.writingMode == mode },
                ) {
                    wv.evaluateJavascript(selectRangeByPlainOffsetJs(2, targetStart, targetEnd)) { r ->
                        assertEquals("\"OK\"", r)
                    }
                }
                assertEquals(expectedAnchor.paragraphIndex, event.paragraphIdx)
                assertEquals(expectedAnchor.startOffset, event.utf16Start)
                assertEquals(expectedAnchor.endOffset, event.utf16End)
                assertEquals(expectedAnchor.quotedText, event.quoted)
                assertEquals(expectedAnchor.prefixContext, event.prefix)
                assertEquals(expectedAnchor.suffixContext, event.suffix)
                assertTrue("Expected valid bounds in $mode", event.rect.hasValidBounds)
                assertTrue("Zero external requests expected in $mode", wv.blockedExternalRequests.isEmpty())
            }

            // Clicking an annotation span that also carries data-prosody-tone still invokes onAnnotationClick.
            val clickLatch = CountDownLatch(1)
            val clickedId = AtomicReference<String>()
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                wv.jsBridge.listener = object : ReaderBridgeListener {
                    override fun onAnnotationClick(noteId: String) {
                        if (clickedId.compareAndSet(null, noteId)) clickLatch.countDown()
                    }
                }
            }
            val clickResult = evalString(
                wv,
                """
                (function() {
                    window.getSelection().removeAllRanges();
                    var el = document.querySelector('.user-annotation[data-note-id="$annotationNoteId"][data-prosody-tone]');
                    if (!el) return 'MISSING';
                    el.click();
                    return 'CLICKED';
                })();
                """.trimIndent(),
            )
            assertEquals("\"CLICKED\"", clickResult)
            assertTrue("Timed out waiting for onAnnotationClick with prosody enabled", clickLatch.await(5, TimeUnit.SECONDS))
            assertEquals(annotationNoteId, clickedId.get())

            // Turning prosody OFF removes all data-prosody-tone marks while preserving highlights.
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                wv.updateProsodyJson(buildProsodyJson(combinedContent, null, showPingZe = false, showRhyme = false))
            }
            waitForLayout(wv)
            val afterDisable = evalString(
                wv,
                """
                (function() {
                    return document.querySelectorAll('[data-prosody-tone]').length + ':' +
                        document.querySelectorAll('.user-annotation[data-note-id="$annotationNoteId"]').length;
                })();
                """.trimIndent(),
            ).trim('"').split(":")
            assertEquals(0, afterDisable[0].toInt())
            assertTrue(afterDisable[1].toInt() >= 1)
            assertTrue(wv.blockedExternalRequests.isEmpty())
        }
    }

    @Test
    fun shareCardPaginationAndAntiOomBitmapBounds() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val typeface = ShareCardRenderer.loadWenKaiTypeface(context)

        val shortRequest = ShareCardRequest(
            title = "秋夕",
            dynasty = "唐",
            author = "杜牧",
            bodyText = "银烛秋光冷画屏，轻罗小扇扑流萤。\n天阶夜色凉如水，卧看牵牛织女星。",
            isExcerpt = false,
            isTrad = false,
        )

        val longBody = buildString {
            repeat(28) { idx ->
                append("汉皇重色思倾国，御宇多年求不得。杨家有女初长成，养在深闺人未识。")
                if (idx < 27) append("\n")
            }
        }
        val longRequest = ShareCardRequest(
            title = "长恨歌",
            dynasty = "唐",
            author = "白居易",
            bodyText = longBody,
            isExcerpt = false,
            isTrad = false,
        )

        for (template in ShareCardTemplate.entries) {
            val shortPages = ShareCardRenderer.paginate(shortRequest, template, typeface)
            assertEquals("Short poem should fit on 1 page for $template", 1, shortPages.size)

            val longPages = ShareCardRenderer.paginate(longRequest, template, typeface)
            assertTrue("Long poem should auto-paginate (> 1 page) for $template, got ${longPages.size}", longPages.size > 1)

            // Verify every rendered page bitmap obeys anti-OOM bounds.
            val palette = ShareCardPalette.forCssTheme("xuan_paper")
            val firstBmp = ShareCardRenderer.renderPageBitmap(
                request = longRequest,
                page = longPages.first(),
                pageIndex = 0,
                totalPages = longPages.size,
                template = template,
                palette = palette,
                typeface = typeface,
                scale = 1f,
            )
            try {
                assertEquals(template.widthPx, firstBmp.width)
                assertEquals(template.heightPx, firstBmp.height)
                assertTrue(firstBmp.width <= ShareCardRenderer.MAX_BITMAP_WIDTH)
                assertTrue(firstBmp.height <= ShareCardRenderer.MAX_BITMAP_HEIGHT)
            } finally {
                firstBmp.recycle()
            }
        }

        // Verify disk export & FileProvider share intents for single-page and multi-page.
        for (theme in listOf("xuan_paper", "eye_care", "dark")) {
            val singleFiles = ShareCardRenderer.exportPagesToCache(
                context = context,
                request = shortRequest,
                template = ShareCardTemplate.VERTICAL_3_4,
                cssTheme = theme,
            )
            assertEquals(1, singleFiles.size)
            assertTrue(singleFiles[0].exists() && singleFiles[0].length() > 0L)
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(singleFiles[0].absolutePath, opts)
            assertEquals(1080, opts.outWidth)
            assertEquals(1440, opts.outHeight)

            val singleChooser = ShareCardRenderer.buildShareIntent(context, singleFiles, "分享诗笺")
            val innerSingle = singleChooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
            assertNotNull(innerSingle)
            assertEquals(Intent.ACTION_SEND, innerSingle!!.action)
            assertTrue(innerSingle.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        }

        val multiFiles = ShareCardRenderer.exportPagesToCache(
            context = context,
            request = longRequest,
            template = ShareCardTemplate.HORIZONTAL_9_16,
            cssTheme = "xuan_paper",
        )
        assertTrue("Expected multi-page exported files > 1, got ${multiFiles.size}", multiFiles.size > 1)
        multiFiles.forEach { file ->
            assertTrue(file.exists() && file.length() > 0L)
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            assertTrue(opts.outWidth in 1..ShareCardRenderer.MAX_BITMAP_WIDTH)
            assertTrue(opts.outHeight in 1..ShareCardRenderer.MAX_BITMAP_HEIGHT)
        }
        val multiChooser = ShareCardRenderer.buildShareIntent(context, multiFiles, "分享诗笺")
        val innerMulti = multiChooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertNotNull(innerMulti)
        assertEquals(Intent.ACTION_SEND_MULTIPLE, innerMulti!!.action)
        assertTrue(innerMulti.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test
    fun appearanceOverrideProsodyRoundTripAndFeaturedColumns() {
        val original = PoemAppearanceOverride(
            showPingZe = true,
            showRhyme = false,
            rhymeSystem = RhymeSystem.CILIN,
        )
        val restored = PoemAppearanceOverride.fromSparseJson(original.toSparseJson())
        assertEquals(original, restored)
        assertTrue(restored.hasOverrides)

        val disabled = PoemAppearanceOverride(showPingZe = false, showRhyme = false)
        val restoredDisabled = PoemAppearanceOverride.fromSparseJson(disabled.toSparseJson())
        assertEquals(false, restoredDisabled.showPingZe)
        assertEquals(false, restoredDisabled.showRhyme)
        assertFalse(restoredDisabled.rhymeSystem != null)

        // Backward compatibility with legacy sparse JSON key prosodyEnabled.
        val legacyOn = PoemAppearanceOverride.fromSparseJson("""{"prosodyEnabled":true,"rhymeSystem":"CILIN"}""")
        assertEquals(true, legacyOn.showPingZe)
        assertEquals(true, legacyOn.showRhyme)
        assertEquals(RhymeSystem.CILIN, legacyOn.rhymeSystem)

        val legacyOff = PoemAppearanceOverride.fromSparseJson("""{"prosodyEnabled":false}""")
        assertEquals(false, legacyOff.showPingZe)
        assertEquals(false, legacyOff.showRhyme)

        val cols = splitFeaturedLineColumns("桃之夭夭，灼灼其华。")
        assertEquals(2, cols.size)
        assertEquals(listOf("桃", "之", "夭", "夭"), cols[0])
        assertEquals(listOf("灼", "灼", "其", "华"), cols[1])
    }

    @Test
    fun shareCardSheetPreviewLifecycleHandlesRapidSwitchesAndDismissal() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val longBody = buildString {
            repeat(36) { idx ->
                append("汉皇重色思倾国，御宇多年求不得。杨家有女初长成，养在深闺人未识。")
                if (idx < 35) append("\n")
            }
        }
        val longRequest = ShareCardRequest(
            title = "长恨歌",
            dynasty = "唐",
            author = "白居易",
            bodyText = longBody,
            isExcerpt = false,
            isTrad = false,
        )

        val renderedPreviews = Collections.synchronizedList(mutableListOf<ImageBitmap>())
        val renderCount = AtomicInteger(0)
        val pendingLatch = AtomicReference<CountDownLatch?>()
        val uncaughtError = AtomicReference<Throwable?>()
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            uncaughtError.compareAndSet(null, throwable)
            previousHandler?.uncaughtException(thread, throwable)
        }

        fun awaitNextRender(action: () -> Unit) {
            val target = renderCount.get() + 1
            val latch = CountDownLatch(1)
            pendingLatch.set(latch)
            instrumentation.runOnMainSync(action)
            if (renderCount.get() < target) {
                assertTrue("Timed out waiting for share card preview render #$target", latch.await(10, TimeUnit.SECONDS))
            }
            pendingLatch.set(null)
            instrumentation.waitForIdleSync()
        }

        fun waitMainMs(delayMs: Long) {
            val latch = CountDownLatch(1)
            instrumentation.runOnMainSync {
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ latch.countDown() }, delayMs)
            }
            assertTrue(latch.await(5, TimeUnit.SECONDS))
            instrumentation.waitForIdleSync()
        }

        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val showSheet = mutableStateOf(true)
                val showPublicSmoke = mutableStateOf(false)
                val templateState = mutableStateOf(ShareCardTemplate.VERTICAL_3_4)
                val pageIndexState = mutableIntStateOf(0)
                val composeViewRef = AtomicReference<ComposeView>()

                val initialLatch = CountDownLatch(1)
                pendingLatch.set(initialLatch)

                scenario.onActivity { activity ->
                    val composeView = ComposeView(activity).apply {
                        setContent {
                            ShiikaTheme(themeKey = "xuan_paper") {
                                if (showSheet.value) {
                                    ShareCardSheetInternal(
                                        request = longRequest,
                                        cssTheme = "xuan_paper",
                                        templateState = templateState,
                                        pageIndexState = pageIndexState,
                                        onDismiss = { showSheet.value = false },
                                        onSharePlainText = {},
                                        onError = {},
                                        onPreviewRendered = { image ->
                                            renderedPreviews.add(image)
                                            renderCount.incrementAndGet()
                                            pendingLatch.get()?.countDown()
                                        },
                                    )
                                }
                                if (showPublicSmoke.value) {
                                    ShareCardSheet(
                                        request = longRequest,
                                        cssTheme = "eye_care",
                                        onDismiss = { showPublicSmoke.value = false },
                                        onSharePlainText = {},
                                        onError = {},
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
                    assertTrue("Initial share card preview did not render", initialLatch.await(15, TimeUnit.SECONDS))
                    pendingLatch.set(null)
                    instrumentation.waitForIdleSync()

                    // Rapidly switch across all three templates.
                    awaitNextRender { templateState.value = ShareCardTemplate.HORIZONTAL_3_4 }
                    awaitNextRender { templateState.value = ShareCardTemplate.HORIZONTAL_9_16 }
                    awaitNextRender { templateState.value = ShareCardTemplate.VERTICAL_3_4 }

                    // Rapidly flip pages on the multi-page long poem.
                    awaitNextRender { pageIndexState.intValue = 1 }
                    awaitNextRender { pageIndexState.intValue = 2 }
                    awaitNextRender { pageIndexState.intValue = 1 }
                    awaitNextRender { pageIndexState.intValue = 0 }

                    // Burst switch to exercise in-flight replacement without premature recycle.
                    instrumentation.runOnMainSync {
                        templateState.value = ShareCardTemplate.HORIZONTAL_3_4
                        pageIndexState.intValue = 1
                        templateState.value = ShareCardTemplate.HORIZONTAL_9_16
                    }
                    waitMainMs(300)

                    // Dismiss / remove ShareCardSheetInternal from composition.
                    instrumentation.runOnMainSync { showSheet.value = false }
                    waitMainMs(300)

                    assertTrue(
                        "Expected at least 4 rendered preview ImageBitmaps, got ${renderedPreviews.size}",
                        renderedPreviews.size >= 4,
                    )
                    synchronized(renderedPreviews) {
                        assertTrue(
                            "Preview ImageBitmap must NOT be recycled prematurely",
                            renderedPreviews.none { it.asAndroidBitmap().isRecycled },
                        )
                    }

                    // Quick smoke cycle of the public ShareCardSheet wrapper.
                    instrumentation.runOnMainSync { showPublicSmoke.value = true }
                    waitMainMs(350)
                    instrumentation.runOnMainSync { showPublicSmoke.value = false }
                    waitMainMs(300)

                    assertEquals(null, uncaughtError.get())
                } finally {
                    scenario.onActivity {
                        val cv = composeViewRef.get()
                        (cv?.parent as? ViewGroup)?.removeView(cv)
                    }
                }
            }
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(previousHandler)
        }
    }
}
