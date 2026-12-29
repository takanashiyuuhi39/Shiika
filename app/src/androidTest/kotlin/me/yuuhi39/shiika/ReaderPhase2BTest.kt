package me.yuuhi39.shiika

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import me.yuuhi39.shiika.data.Excerpt
import me.yuuhi39.shiika.data.Note
import me.yuuhi39.shiika.data.NoteType
import me.yuuhi39.shiika.data.TextAnchor
import me.yuuhi39.shiika.ui.reader.ReaderBridgeListener
import me.yuuhi39.shiika.ui.reader.ReaderSelectionEvent
import me.yuuhi39.shiika.ui.reader.ShiikaWebView
import me.yuuhi39.shiika.ui.reader.buildHighlightsJson
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderPhase2BTest {

    private val p0 = "银烛秋光冷画屏，轻罗小扇扑流萤。"
    private val p1 = "前𠮷一二三四五六七明月八九十甲乙丙丁戊后"
    private val targetWord = "明月"
    private val annotationNoteId = "note-phase2b-1"

    private fun testPayloadJson(writingMode: String, isTrad: Boolean = false): String = JSONObject().apply {
        put("poemId", "test:phase2b:highlights")
        put("title", "Phase 2B 高亮与批注回调测试")
        put("authorId", "author:test")
        put("authorName", "测试作者")
        put("dynastyName", "唐")
        put("isTrad", isTrad)
        put("paragraphs", JSONArray().put(p0).put(p1))
        put("chenziSpans", JSONArray())
        put("variants", JSONArray())
        put(
            "style",
            JSONObject().apply {
                put("theme", "xuan_paper")
                put("writingMode", writingMode)
                put("fontSizeSp", 20.0)
                put("lineHeightMultiplier", 1.8)
                put("letterSpacingEm", 0.05)
                put("pagePaddingDp", 16)
            },
        )
    }.toString()

    private fun buildSampleHighlightsJson(isTrad: Boolean): String {
        val excerptStart = p1.indexOf("𠮷")
        val excerptEnd = p1.indexOf("明") + 1
        val excerptAnchor = TextAnchor.from(p1, 1, excerptStart, excerptEnd)

        val annStart = p1.indexOf(targetWord)
        val annEnd = annStart + 4 // "明月八九"
        val annAnchor = TextAnchor.from(p1, 1, annStart, annEnd)

        val excerpt = Excerpt(
            id = "excerpt-phase2b-1",
            poemId = "test:phase2b:highlights",
            anchor = excerptAnchor,
            isTrad = false,
        )
        val note = Note(
            id = annotationNoteId,
            poemId = "test:phase2b:highlights",
            noteType = NoteType.ANNOTATION,
            anchor = annAnchor,
            body = "测试批注正文",
        )
        return buildHighlightsJson(listOf(excerpt), listOf(note), isTrad)
    }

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
    fun highlightsPreserveSurrogatePairOffsetsInHorizontalAndVertical() {
        val start = p1.indexOf(targetWord)
        val end = start + targetWord.length
        val expected = TextAnchor.from(p1, 1, start, end)
        val highlightsJson = buildSampleHighlightsJson(isTrad = false)

        withLoadedWebView { wv ->
            for (mode in listOf("horizontal-tb", "vertical-rl")) {
                InstrumentationRegistry.getInstrumentation().runOnMainSync {
                    wv.renderPayloadJson(testPayloadJson(mode, isTrad = false))
                    wv.updateHighlightsJson(highlightsJson)
                }
                waitForLayout(wv)

                val checkDom = evalString(
                    wv,
                    """
                    (function() {
                        var ex = document.querySelectorAll('.user-excerpt');
                        var an = document.querySelectorAll('.user-annotation[data-note-id="$annotationNoteId"]');
                        var bad = document.querySelectorAll('.user-excerpt[data-non-content], .user-annotation[data-non-content]');
                        var p1 = document.querySelector('[data-paragraph-index="1"]');
                        return ex.length + ':' + an.length + ':' + bad.length + ':' + (p1 ? p1.textContent.length : -1);
                    })();
                    """.trimIndent(),
                )
                val parts = checkDom.trim('"').split(":")
                assertTrue("Expected excerpt highlight spans in $mode, got $checkDom", parts[0].toInt() >= 1)
                assertTrue("Expected annotation highlight spans in $mode, got $checkDom", parts[1].toInt() >= 1)
                assertEquals("Highlight spans must NOT carry data-non-content in $mode", 0, parts[2].toInt())
                assertEquals("Highlight spans must NOT alter UTF-16 paragraph length in $mode", p1.length, parts[3].toInt())

                val event = awaitSelection(
                    wv = wv,
                    predicate = { !it.isCleared && it.isValidSingleParagraph && it.rect.writingMode == mode },
                ) {
                    wv.evaluateJavascript(selectRangeByPlainOffsetJs(1, start, end)) { r ->
                        assertEquals("\"OK\"", r)
                    }
                }
                assertEquals(expected.paragraphIndex, event.paragraphIdx)
                assertEquals(expected.startOffset, event.utf16Start)
                assertEquals(expected.endOffset, event.utf16End)
                assertEquals(expected.quotedText, event.quoted)
                assertEquals(expected.prefixContext, event.prefix)
                assertEquals(expected.suffixContext, event.suffix)
                assertTrue(
                    "Expected zero external requests in $mode, got ${wv.blockedExternalRequests}",
                    wv.blockedExternalRequests.isEmpty(),
                )
            }
        }
    }

    @Test
    fun clickingAnnotationTriggersCallbackAndRespectsScriptGuard() {
        val clickLatch = CountDownLatch(1)
        val clickedNoteId = AtomicReference<String>()

        withLoadedWebView { wv ->
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                wv.jsBridge.listener = object : ReaderBridgeListener {
                    override fun onAnnotationClick(noteId: String) {
                        if (clickedNoteId.compareAndSet(null, noteId)) {
                            clickLatch.countDown()
                        }
                    }
                }
                wv.renderPayloadJson(testPayloadJson("horizontal-tb", isTrad = false))
                wv.updateHighlightsJson(buildSampleHighlightsJson(isTrad = false))
            }
            waitForLayout(wv)

            val clickResult = evalString(
                wv,
                """
                (function() {
                    window.getSelection().removeAllRanges();
                    var el = document.querySelector('.user-annotation[data-note-id="$annotationNoteId"]');
                    if (!el) return 'MISSING';
                    el.click();
                    return 'CLICKED';
                })();
                """.trimIndent(),
            )
            assertEquals("\"CLICKED\"", clickResult)
            assertTrue("Timed out waiting for onAnnotationClick", clickLatch.await(5, TimeUnit.SECONDS))
            assertEquals(annotationNoteId, clickedNoteId.get())

            // Script & text mismatch guard: render different text / isTrad=true and apply old highlights.
            val mismatchHighlights = JSONObject().apply {
                put("isTrad", true)
                put(
                    "excerpts",
                    JSONArray().put(
                        JSONObject().apply {
                            put("id", "ex-old")
                            put("paragraphIndex", 1)
                            put("startOffset", p1.indexOf("𠮷"))
                            put("endOffset", p1.indexOf("明") + 1)
                            put("quotedText", "𠮷一二三四五六七明")
                            put("isTrad", false)
                        },
                    ),
                )
                put(
                    "annotations",
                    JSONArray().put(
                        JSONObject().apply {
                            put("id", "ann-old")
                            put("paragraphIndex", 1)
                            put("startOffset", p1.indexOf(targetWord))
                            put("endOffset", p1.indexOf(targetWord) + 4)
                            put("quotedText", "完全不匹配的文字")
                        },
                    ),
                )
            }.toString()

            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                wv.updateHighlightsJson(mismatchHighlights)
            }
            waitForLayout(wv)

            val mismatchCounts = evalString(
                wv,
                """
                (function() {
                    return document.querySelectorAll('.user-excerpt').length + ':' +
                        document.querySelectorAll('.user-annotation').length;
                })();
                """.trimIndent(),
            )
            assertEquals("\"0:0\"", mismatchCounts)
            assertTrue(
                "Expected zero external requests, got ${wv.blockedExternalRequests}",
                wv.blockedExternalRequests.isEmpty(),
            )
        }
    }
}
