package me.yuuhi39.shiika

import android.graphics.Rect
import android.net.Uri
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.widget.FrameLayout
import android.widget.PopupMenu
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import me.yuuhi39.shiika.data.TextAnchor
import me.yuuhi39.shiika.ui.reader.ReaderBridgeListener
import me.yuuhi39.shiika.ui.reader.ReaderSelectionEvent
import me.yuuhi39.shiika.ui.reader.ShiikaWebView
import me.yuuhi39.shiika.ui.reader.SuppressingActionModeCallback
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderWebViewR1Test {

    private val p0 = "银烛秋光冷画屏，轻罗小扇扑流萤。"
    private val p1 = "前𠮷一二三四五六七明月八九十甲乙丙丁戊后"
    private val targetWord = "明月"

    private fun testPayloadJson(writingMode: String): String = JSONObject().apply {
        put("poemId", "test:r1:surrogate")
        put("title", "R1 代理对与非正文隔离验证")
        put("authorId", "author:test")
        put("authorName", "测试作者")
        put("dynastyName", "唐")
        put("preface", "此为小序，应被 data-non-content 隔离。")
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

    private fun injectNonContentAndSelectTargetJs(): String = """
        (function() {
            var p1 = document.querySelector('[data-paragraph-index="1"]');
            if (!p1) return 'MISSING_P1';
            var full = p1.textContent;
            var idx = full.indexOf('$targetWord');
            if (idx < 0) return 'MISSING_TARGET';
            while (p1.firstChild) p1.removeChild(p1.firstChild);
            var before = document.createTextNode(full.slice(0, idx));
            var badge = document.createElement('span');
            badge.setAttribute('data-non-content', 'true');
            badge.textContent = '[校注装饰]';
            var target = document.createTextNode(full.slice(idx, idx + 2));
            var after = document.createTextNode(full.slice(idx + 2));
            p1.appendChild(before);
            p1.appendChild(badge);
            p1.appendChild(target);
            p1.appendChild(after);

            var sel = window.getSelection();
            sel.removeAllRanges();
            var range = document.createRange();
            range.setStart(target, 0);
            range.setEnd(target, target.data.length);
            sel.addRange(range);
            window.ShiikaReader.forceReportSelection();
            return 'OK';
        })();
    """.trimIndent()

    private fun selectCrossParagraphJs(): String = """
        (function() {
            var p0 = document.querySelector('[data-paragraph-index="0"]');
            var p1 = document.querySelector('[data-paragraph-index="1"]');
            if (!p0 || !p1) return 'MISSING_P';
            var sel = window.getSelection();
            sel.removeAllRanges();
            var range = document.createRange();
            range.setStart(p0.firstChild, 0);
            range.setEnd(p1.firstChild, 2);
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
                activity.addContentView(
                    host,
                    ViewGroup.LayoutParams(1080, 1920),
                )
                wv.whenReady { readyLatch.countDown() }
                hostRef.set(host)
                webViewRef.set(wv)
            }

            assertTrue("ShiikaWebView reader page did not finish loading", readyLatch.await(15, TimeUnit.SECONDS))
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
        assertTrue("Timed out waiting for matching selection callback", latch.await(10, TimeUnit.SECONDS))
        return checkNotNull(result.get())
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

    @Test
    fun horizontalAndVerticalSelectionMatchTextAnchorWithSurrogatePair() {
        val start = p1.indexOf(targetWord)
        val expected = TextAnchor.from(p1, 1, start, start + targetWord.length)
        assertEquals("𠮷一二三四五六七", expected.prefixContext)
        assertEquals("八九十甲乙丙丁戊", expected.suffixContext)
        assertEquals(targetWord, expected.quotedText)

        withLoadedWebView { wv ->
            // 1. horizontal-tb
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                wv.renderPayloadJson(testPayloadJson("horizontal-tb"))
            }
            waitForLayout(wv)

            val horizEvent = awaitSelection(
                wv = wv,
                predicate = { !it.isCleared && it.isValidSingleParagraph },
            ) {
                wv.evaluateJavascript(injectNonContentAndSelectTargetJs()) { r ->
                    assertEquals("\"OK\"", r)
                }
            }
            assertEquals(expected.paragraphIndex, horizEvent.paragraphIdx)
            assertEquals(expected.startOffset, horizEvent.utf16Start)
            assertEquals(expected.endOffset, horizEvent.utf16End)
            assertEquals(expected.quotedText, horizEvent.quoted)
            assertEquals(expected.prefixContext, horizEvent.prefix)
            assertEquals(expected.suffixContext, horizEvent.suffix)
            assertEquals("horizontal-tb", horizEvent.rect.writingMode)
            assertTrue("Expected non-empty getClientRects() in horizontal-tb", horizEvent.rect.hasValidBounds)
            assertTrue("Expected rectCount >= 1", horizEvent.rect.rectCount >= 1)
            assertTrue("Expected zero external requests, got ${wv.blockedExternalRequests}", wv.blockedExternalRequests.isEmpty())

            // 2. vertical-rl
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                wv.renderPayloadJson(testPayloadJson("vertical-rl"))
            }
            waitForLayout(wv)

            val vertEvent = awaitSelection(
                wv = wv,
                predicate = { !it.isCleared && it.isValidSingleParagraph && it.rect.writingMode == "vertical-rl" },
            ) {
                wv.evaluateJavascript(injectNonContentAndSelectTargetJs()) { r ->
                    assertEquals("\"OK\"", r)
                }
            }
            assertEquals(expected.paragraphIndex, vertEvent.paragraphIdx)
            assertEquals(expected.startOffset, vertEvent.utf16Start)
            assertEquals(expected.endOffset, vertEvent.utf16End)
            assertEquals(expected.quotedText, vertEvent.quoted)
            assertEquals(expected.prefixContext, vertEvent.prefix)
            assertEquals(expected.suffixContext, vertEvent.suffix)
            assertEquals("vertical-rl", vertEvent.rect.writingMode)
            assertTrue("Expected valid finite bounds from getClientRects() in vertical-rl", vertEvent.rect.hasValidBounds)
            assertTrue("Expected rectCount >= 1 in vertical-rl", vertEvent.rect.rectCount >= 1)
            assertTrue(vertEvent.rect.left.isFinite() && vertEvent.rect.top.isFinite())
            assertTrue(vertEvent.rect.right.isFinite() && vertEvent.rect.bottom.isFinite())
            assertTrue("Expected zero external requests in vertical-rl, got ${wv.blockedExternalRequests}", wv.blockedExternalRequests.isEmpty())

            // 3. Cross-paragraph selection
            val crossEvent = awaitSelection(
                wv = wv,
                predicate = { !it.isCleared && it.isCrossParagraph },
            ) {
                wv.evaluateJavascript(selectCrossParagraphJs()) { r ->
                    assertEquals("\"OK\"", r)
                }
            }
            assertEquals(-1, crossEvent.paragraphIdx)
            assertTrue(crossEvent.isCrossParagraph)
            assertFalse(crossEvent.isValidSingleParagraph)
            assertTrue("Expected zero external requests overall, got ${wv.blockedExternalRequests}", wv.blockedExternalRequests.isEmpty())
        }
    }

    @Test
    fun externalRequestsAreBlockedAndActionModeIsSuppressed() {
        withLoadedWebView { wv ->
            // Verify external URL interception blocks with 403 and records URL.
            val fakeRequest = object : WebResourceRequest {
                override fun getUrl(): Uri = Uri.parse("https://example.com/probe.js")
                override fun isForMainFrame(): Boolean = false
                override fun isRedirect(): Boolean = false
                override fun hasGesture(): Boolean = false
                override fun getMethod(): String = "GET"
                override fun getRequestHeaders(): Map<String, String> = emptyMap()
            }
            val response = wv.readerClient.shouldInterceptRequest(wv, fakeRequest)
            assertEquals(403, response.statusCode)
            assertTrue(wv.blockedExternalRequests.contains("https://example.com/probe.js"))

            // Verify both startActionMode signatures invoke suppression.
            val noopCallback = object : ActionMode.Callback {
                override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean = true
                override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean = true
                override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean = false
                override fun onDestroyActionMode(mode: ActionMode) {}
            }
            var interceptCount = 0
            val wrapper = SuppressingActionModeCallback(noopCallback) { interceptCount++ }
            val dummyMenu = PopupMenu(wv.context, wv).menu
            dummyMenu.add("Copy")
            dummyMenu.add("Web Search")

            val fakeMode = object : ActionMode() {
                override fun setTitle(title: CharSequence?) {}
                override fun setTitle(resId: Int) {}
                override fun setSubtitle(subtitle: CharSequence?) {}
                override fun setSubtitle(resId: Int) {}
                override fun setCustomView(view: android.view.View?) {}
                override fun invalidate() {}
                override fun finish() {}
                override fun getMenu(): Menu = dummyMenu
                override fun getTitle(): CharSequence = ""
                override fun getSubtitle(): CharSequence = ""
                override fun getCustomView(): android.view.View? = null
                override fun getMenuInflater(): android.view.MenuInflater =
                    android.view.MenuInflater(wv.context)
            }

            assertTrue(wrapper.onCreateActionMode(fakeMode, dummyMenu))
            assertEquals(0, dummyMenu.size())
            dummyMenu.add("Share")
            assertFalse(wrapper.onPrepareActionMode(fakeMode, dummyMenu))
            assertEquals(0, dummyMenu.size())
            val outRect = Rect(10, 20, 300, 100)
            wrapper.onGetContentRect(fakeMode, wv, outRect)
            assertTrue("Expected outRect moved offscreen, got $outRect", outRect.right < 0 && outRect.bottom < 0)
            assertEquals(2, interceptCount)

            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                val before = wv.actionModeInterceptCount
                wv.startActionMode(noopCallback)
                assertTrue("startActionMode(cb) was not intercepted", wv.actionModeInterceptCount > before)
                val mid = wv.actionModeInterceptCount
                wv.startActionMode(noopCallback, ActionMode.TYPE_FLOATING)
                assertTrue("startActionMode(cb, type) was not intercepted", wv.actionModeInterceptCount > mid)
            }
            assertNotNull(wv.readerClient)
        }
    }

    @Test
    fun verticalRlCrossColumnSelectionReportsFirstRect() {
        val longParagraph = buildString {
            repeat(5) {
                append("明月几时有？把酒问青天。不知天上宫阙，今夕是何年。我欲乘风归去，又恐琼楼玉宇，高处不胜寒。")
            }
        }
        val payload = JSONObject().apply {
            put("poemId", "test:r1:cross_column")
            put("title", "竖排跨列选区测试")
            put("authorId", "author:test")
            put("authorName", "测试作者")
            put("dynastyName", "宋")
            put("paragraphs", JSONArray().put(longParagraph))
            put("chenziSpans", JSONArray())
            put("variants", JSONArray())
            put(
                "style",
                JSONObject().apply {
                    put("theme", "xuan_paper")
                    put("writingMode", "vertical-rl")
                    put("fontSizeSp", 28.0)
                    put("lineHeightMultiplier", 1.8)
                    put("letterSpacingEm", 0.05)
                    put("pagePaddingDp", 16)
                },
            )
        }.toString()

        withLoadedWebView { wv ->
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                wv.renderPayloadJson(payload)
            }
            waitForLayout(wv)

            val event = awaitSelection(
                wv = wv,
                predicate = { !it.isCleared && it.isValidSingleParagraph && it.rect.writingMode == "vertical-rl" },
            ) {
                wv.evaluateJavascript(
                    """
                    (function() {
                        var p0 = document.querySelector('[data-paragraph-index="0"]');
                        if (!p0 || !p0.firstChild) return 'MISSING_P0';
                        var sel = window.getSelection();
                        sel.removeAllRanges();
                        var range = document.createRange();
                        range.setStart(p0.firstChild, 0);
                        range.setEnd(p0.firstChild, p0.firstChild.data.length);
                        sel.addRange(range);
                        window.ShiikaReader.forceReportSelection();
                        return 'OK';
                    })();
                    """.trimIndent(),
                ) { r ->
                    assertEquals("\"OK\"", r)
                }
            }

            assertEquals("vertical-rl", event.rect.writingMode)
            assertTrue(
                "Expected cross-column rectCount >= 2 in vertical-rl, got rectCount=${event.rect.rectCount}, rectJson=${event.rectJson}",
                event.rect.rectCount >= 2,
            )
            val first = event.rect.firstRect
            assertNotNull("Expected non-null firstRect, got rectJson=${event.rectJson}", first)
            assertTrue(
                "Expected valid finite firstRect, got firstRect=$first, rectJson=${event.rectJson}",
                first!!.isValid,
            )
            assertTrue(
                "Expected zero external requests, got ${wv.blockedExternalRequests}",
                wv.blockedExternalRequests.isEmpty(),
            )
        }
    }
}
