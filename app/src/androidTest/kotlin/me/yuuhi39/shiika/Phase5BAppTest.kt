package me.yuuhi39.shiika

import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import me.yuuhi39.shiika.data.AppUpdateChecker
import me.yuuhi39.shiika.data.Creation
import me.yuuhi39.shiika.data.CreationKind
import me.yuuhi39.shiika.data.CustomFontManager
import me.yuuhi39.shiika.data.DatabaseFactory
import me.yuuhi39.shiika.data.DictionaryStatus
import me.yuuhi39.shiika.data.FeaturedLineDetail
import me.yuuhi39.shiika.data.GuestAuthProvider
import me.yuuhi39.shiika.data.LocalPrivacyConsentManager
import me.yuuhi39.shiika.data.LocalReferenceLookupRepository
import me.yuuhi39.shiika.data.LocalUserLibraryRepository
import me.yuuhi39.shiika.data.OfflinePackManager
import me.yuuhi39.shiika.data.PackState
import me.yuuhi39.shiika.data.PackType
import me.yuuhi39.shiika.data.Scope
import me.yuuhi39.shiika.data.TextAnchor
import me.yuuhi39.shiika.prosody.ProsodyEngine
import me.yuuhi39.shiika.prosody.RhymeSystem
import me.yuuhi39.shiika.settings.GlobalAppearance
import me.yuuhi39.shiika.settings.PoemAppearanceOverride
import me.yuuhi39.shiika.settings.ReaderPreferencesRepository
import me.yuuhi39.shiika.settings.ScriptMode
import me.yuuhi39.shiika.ui.creation.CreationHubScreenContent
import me.yuuhi39.shiika.ui.home.FIXED_HOME_VERTICAL_TITLE
import me.yuuhi39.shiika.ui.home.HomeScreenContent
import me.yuuhi39.shiika.ui.home.HomeUiState
import me.yuuhi39.shiika.ui.profile.AboutScreenContent
import me.yuuhi39.shiika.ui.profile.PreferencesScreenContent
import me.yuuhi39.shiika.ui.profile.ProfileScreenContent
import me.yuuhi39.shiika.ui.profile.ProfileSummaryCounts
import me.yuuhi39.shiika.ui.profile.ProfileViewModel
import me.yuuhi39.shiika.ui.reader.DictionarySheet
import me.yuuhi39.shiika.ui.reader.ReaderBridgeListener
import me.yuuhi39.shiika.ui.reader.ReaderSelectionEvent
import me.yuuhi39.shiika.ui.reader.ShareCardPalette
import me.yuuhi39.shiika.ui.reader.ShareCardRenderer
import me.yuuhi39.shiika.ui.reader.ShareCardRequest
import me.yuuhi39.shiika.ui.reader.ShareCardTemplate
import me.yuuhi39.shiika.ui.reader.ShiikaWebView
import me.yuuhi39.shiika.ui.reader.buildProsodyJson
import me.yuuhi39.shiika.ui.reader.executeReferenceLookup
import me.yuuhi39.shiika.ui.search.BrowseDimensionsUiState
import me.yuuhi39.shiika.ui.search.SearchMode
import me.yuuhi39.shiika.ui.search.SearchScreenContent
import me.yuuhi39.shiika.ui.theme.ShiikaTheme
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase5BAppTest {

    private val p0 = "银烛秋光冷画屏，轻罗小扇扑流萤。"
    private val p1 = "天阶夜色凉如水，卧看牵牛织女星。"
    private val p2 = "前𠮷一二三四五六七明月八九十甲乙丙丁戊后"

    private fun testPayloadJson(writingMode: String, paragraphs: List<String>): String = JSONObject().apply {
        put("poemId", "test:phase5b:prosody")
        put("title", "独立平仄与韵脚测试")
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

    private fun collectAccessibilityTexts(root: View): List<String> {
        val out = mutableListOf<String>()
        val seen = HashSet<String>()
        fun record(value: CharSequence?) {
            val s = value?.toString()?.trim().orEmpty()
            if (s.isNotEmpty() && seen.add(s)) out.add(s)
        }
        fun walk(node: AccessibilityNodeInfo?, depth: Int = 0) {
            if (node == null || depth > 40) return
            record(node.text)
            record(node.contentDescription)
            for (i in 0 until node.childCount) {
                val child = runCatching { node.getChild(i) }.getOrNull()
                if (child != null) {
                    walk(child, depth + 1)
                }
            }
        }
        val activeWindow = InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow
        if (activeWindow != null) {
            walk(activeWindow)
        }
        if (out.isEmpty()) {
            val queue = ArrayDeque<View>()
            queue.add(root)
            while (queue.isNotEmpty()) {
                val v = queue.removeFirst()
                val provider = v.accessibilityNodeProvider
                if (provider != null) {
                    val rootVirtual = runCatching {
                        provider.createAccessibilityNodeInfo(
                            android.view.accessibility.AccessibilityNodeProvider.HOST_VIEW_ID,
                        )
                    }.getOrNull()
                    if (rootVirtual != null) {
                        val vQueue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
                        vQueue.add(rootVirtual to 0)
                        while (vQueue.isNotEmpty()) {
                            val (node, depth) = vQueue.removeFirst()
                            if (depth > 40) continue
                            record(node.text)
                            record(node.contentDescription)
                            for (i in 0 until node.childCount) {
                                val next = runCatching { node.getChild(i) }.getOrNull()
                                if (next != null) vQueue.add(next to (depth + 1))
                            }
                        }
                    }
                } else {
                    record(v.contentDescription)
                    if (v is android.widget.TextView) record(v.text)
                }
                if (v is ViewGroup) {
                    for (i in 0 until v.childCount) queue.add(v.getChildAt(i))
                }
            }
        }
        return out
    }

    @Test
    fun bottomNavigationFourTabsAndFixedTraditionalHomeTitle() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = ReaderPreferencesRepository(context)
        val original = prefs.globalAppearance.first()
        try {
            prefs.updateGlobal { it.copy(scriptMode = ScriptMode.SIMP) }
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val instrumentation = InstrumentationRegistry.getInstrumentation()
                // Wait briefly for Home featured line & initial composition.
                val waitLatch = CountDownLatch(1)
                scenario.onActivity { activity ->
                    activity.window.decorView.postDelayed({ waitLatch.countDown() }, 800)
                }
                assertTrue(waitLatch.await(5, TimeUnit.SECONDS))
                instrumentation.waitForIdleSync()

                var texts = emptyList<String>()
                val pollDeadline = System.currentTimeMillis() + 8_000L
                while (System.currentTimeMillis() < pollDeadline) {
                    texts = collectAccessibilityTexts(scenario.let {
                        var decor: View? = null
                        it.onActivity { act -> decor = act.window.decorView }
                        decor!!
                    })
                    if (texts.any { it.contains("首页") } && texts.any { it.contains("葉") }) break
                    Thread.sleep(250)
                }
                val joined = texts.joinToString("|")
                assertTrue("Expected bottom tab 首页 in $joined", texts.any { it.contains("首页") })
                assertTrue("Expected bottom tab 检索 in $joined", texts.any { it.contains("检索") })
                assertTrue("Expected bottom tab 创作 in $joined", texts.any { it.contains("创作") })
                assertTrue("Expected bottom tab 我的 in $joined", texts.any { it.contains("我的") })
                assertTrue(
                    "Home title MUST remain fixed Traditional 拾葉 even in SIMP mode: $joined",
                    texts.any { it == FIXED_HOME_VERTICAL_TITLE || it.contains("葉") },
                )
                assertFalse("Old 5-dimension spine should not appear on Home: $joined", texts.any { it == "朝代" })
                assertFalse("Old 5-dimension spine should not appear on Home: $joined", texts.any { it == "体裁" })
            }
        } finally {
            prefs.updateGlobal { original }
        }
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

    @Test
    fun independentPingZeAndRhymeTogglesInPrefsAndWebView() = runBlocking {
        // 1. Default global flags must both be false.
        val defaults = GlobalAppearance()
        assertFalse(defaults.showPingZe)
        assertFalse(defaults.showRhyme)

        // 2. Override resolution & legacy JSON migration.
        val onlyPingZe = defaults.resolve(PoemAppearanceOverride(showPingZe = true), isSystemDark = false)
        assertTrue(onlyPingZe.showPingZe)
        assertFalse(onlyPingZe.showRhyme)

        val onlyRhyme = defaults.resolve(PoemAppearanceOverride(showRhyme = true), isSystemDark = false)
        assertFalse(onlyRhyme.showPingZe)
        assertTrue(onlyRhyme.showRhyme)

        val legacyMapped = PoemAppearanceOverride.fromSparseJson("""{"prosodyEnabled":true}""")
        assertEquals(true, legacyMapped.showPingZe)
        assertEquals(true, legacyMapped.showRhyme)

        // 3. DataStore round-trip persistence.
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = ReaderPreferencesRepository(context)
        val original = prefs.globalAppearance.first()
        try {
            prefs.updateGlobal { it.copy(showPingZe = true, showRhyme = false) }
            val saved = prefs.globalAppearance.first()
            assertTrue(saved.showPingZe)
            assertFalse(saved.showRhyme)
        } finally {
            prefs.updateGlobal { original }
        }

        // 4. WebView CSS pseudo-element independence & R1 surrogate-pair offset check.
        val content = listOf(p0, p1, p2).joinToString("\n")
        val analysis = ProsodyEngine.analyze(
            text = "$p0\n$p1",
            subgenre = "QIJUE",
            dynastyId = "tang",
            system = RhymeSystem.PINGSHUI,
            formCategory = "SHI",
        )
        val targetWord = "明月"
        val targetStart = p2.indexOf(targetWord)
        val expectedAnchor = TextAnchor.from(p2, 2, targetStart, targetStart + targetWord.length)

        withLoadedWebView { wv ->
            for (mode in listOf("horizontal-tb", "vertical-rl")) {
                InstrumentationRegistry.getInstrumentation().runOnMainSync {
                    wv.renderPayloadJson(testPayloadJson(mode, listOf(p0, p1)))
                }
                waitForLayout(wv)

                val combos = listOf(
                    true to false,
                    false to true,
                    true to true,
                    false to false,
                )
                for ((pz, rh) in combos) {
                    val json = buildProsodyJson("$p0\n$p1", analysis, showPingZe = pz, showRhyme = rh)
                    InstrumentationRegistry.getInstrumentation().runOnMainSync {
                        wv.updateProsodyJson(json)
                    }
                    waitForLayout(wv)

                    val probe = evalString(
                        wv,
                        """
                        (function() {
                            var h = document.documentElement;
                            var el = document.querySelector('span[data-prosody-tone][data-prosody-rhyme="true"]');
                            var after = el ? getComputedStyle(el, '::after').content : 'NONE';
                            var before = el ? getComputedStyle(el, '::before').content : 'NONE';
                            var p0Len = document.querySelector('[data-paragraph-index="0"]').textContent.length;
                            return h.getAttribute('data-show-pingze') + '|' +
                                h.getAttribute('data-show-rhyme') + '|' +
                                after + '|' + before + '|' + p0Len;
                        })();
                        """.trimIndent(),
                    ).trim('"').split("|")
                    assertEquals(pz.toString(), probe[0])
                    assertEquals(rh.toString(), probe[1])
                    if (pz) assertEquals("\"\"", probe[2].replace("\\\"", "\""))
                    else assertTrue("Expected ::after hidden when pingze=false, got ${probe[2]}", probe[2] == "none" || probe[2] == "NONE")
                    if (rh) assertEquals("\"\"", probe[3].replace("\\\"", "\""))
                    else assertTrue("Expected ::before hidden when rhyme=false, got ${probe[3]}", probe[3] == "none" || probe[3] == "NONE")
                    assertEquals(p0.length, probe[4].toInt())
                }

                // Surrogate-pair R1 offset verification with both flags enabled.
                val combinedAnalysis = ProsodyEngine.analyze(content, system = RhymeSystem.PINGSHUI)
                val latch = CountDownLatch(1)
                val selRef = AtomicReference<ReaderSelectionEvent>()
                wv.jsBridge.listener = object : ReaderBridgeListener {
                    override fun onSelectionChanged(event: ReaderSelectionEvent) {
                        if (!event.isCleared && event.isValidSingleParagraph && event.rect.writingMode == mode) {
                            if (selRef.compareAndSet(null, event)) latch.countDown()
                        }
                    }
                }
                InstrumentationRegistry.getInstrumentation().runOnMainSync {
                    wv.renderPayloadJson(testPayloadJson(mode, listOf(p0, p1, p2)))
                    wv.updateProsodyJson(buildProsodyJson(content, combinedAnalysis, showPingZe = true, showRhyme = true))
                }
                waitForLayout(wv)
                InstrumentationRegistry.getInstrumentation().runOnMainSync {
                    wv.evaluateJavascript(
                        """
                        (function() {
                            var p = document.querySelector('[data-paragraph-index="2"]');
                            var walker = document.createTreeWalker(p, NodeFilter.SHOW_TEXT, null);
                            var pos = 0, sNode = null, sOff = 0, eNode = null, eOff = 0, n;
                            while ((n = walker.nextNode()) !== null) {
                                var len = (n.data || '').length;
                                if (!sNode && pos + len >= $targetStart) { sNode = n; sOff = $targetStart - pos; }
                                if (!eNode && pos + len >= ${targetStart + targetWord.length}) { eNode = n; eOff = ${targetStart + targetWord.length} - pos; break; }
                                pos += len;
                            }
                            var sel = window.getSelection();
                            sel.removeAllRanges();
                            var r = document.createRange();
                            r.setStart(sNode, sOff);
                            r.setEnd(eNode, eOff);
                            sel.addRange(r);
                            window.ShiikaReader.forceReportSelection();
                        })();
                        """.trimIndent(),
                        null,
                    )
                }
                assertTrue("Selection callback timed out in $mode", latch.await(10, TimeUnit.SECONDS))
                val ev = selRef.get()!!
                assertEquals(expectedAnchor.paragraphIndex, ev.paragraphIdx)
                assertEquals(expectedAnchor.startOffset, ev.utf16Start)
                assertEquals(expectedAnchor.endOffset, ev.utf16End)
                assertEquals(expectedAnchor.quotedText, ev.quoted)
                assertTrue(wv.blockedExternalRequests.isEmpty())
            }
        }
    }

    @Test
    fun creationCrudSoftDeleteProsodyAssistAndShareCard() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        DatabaseFactory(context).use { factory ->
            val library = LocalUserLibraryRepository(factory, GuestAuthProvider)
            val poem = Creation(
                kind = CreationKind.POEM,
                title = "秋夜试笔",
                content = "银烛秋光冷画屏，轻罗小扇扑流萤。\n天阶夜色凉如水，卧看牵牛织女星。",
                rhymeSystem = RhymeSystem.PINGSHUI.name,
            )
            val essay = Creation(
                kind = CreationKind.ESSAY,
                title = "读秋夕记",
                content = "短章清丽，含蓄隽永。",
                linkedPoemId = "poem:tang:du_mu:qiu_xi",
            )
            assertTrue(library.saveCreation(poem))
            assertTrue(library.saveCreation(essay))

            try {
                assertTrue(library.observeCreations(CreationKind.POEM).first().any { it.id == poem.id })
                assertTrue(library.observeCreations(CreationKind.ESSAY).first().any { it.id == essay.id })
                assertTrue(library.observeCreations(null).first().size >= 2)

                // Update existing creation
                assertTrue(library.saveCreation(poem.copy(title = "秋夜试笔（改）")))
                assertEquals("秋夜试笔（改）", library.creation(poem.id)?.title)

                // Prosody assist on user poem
                val analysis = ProsodyEngine.analyze(poem.content, system = RhymeSystem.PINGSHUI)
                assertEquals("七言绝句·仄起首句入韵", analysis.detectedForm)
                assertEquals(listOf("下平九青"), analysis.dominantRhymeGroups)

                // Share card export for user poem
                val req = ShareCardRequest(
                    title = "秋夜试笔（改）",
                    dynasty = "",
                    author = "自题",
                    bodyText = poem.content,
                    isExcerpt = false,
                    isTrad = false,
                )
                val typeface = ShareCardRenderer.loadWenKaiTypeface(context)
                val pages = ShareCardRenderer.paginate(req, ShareCardTemplate.VERTICAL_3_4, typeface)
                assertEquals(1, pages.size)
                val bmp = ShareCardRenderer.renderPageBitmap(
                    req, pages[0], 0, 1, ShareCardTemplate.VERTICAL_3_4,
                    ShareCardPalette.forCssTheme("xuan_paper"), typeface, scale = 0.5f,
                )
                try {
                    assertTrue(bmp.width > 0 && bmp.height > 0)
                } finally {
                    bmp.recycle()
                }
            } finally {
                // Soft-delete both creations and verify they disappear from queries.
                assertTrue(library.deleteCreation(poem.id))
                assertTrue(library.deleteCreation(essay.id))
                assertNull(library.creation(poem.id))
                assertNull(library.creation(essay.id))
                assertFalse(library.observeCreations(null).first().any { it.id == poem.id || it.id == essay.id })
            }
        }
    }

    @Test
    fun multiReferenceLookupCoversDictionaryRhymesAuthorsCipaiAndSeedPrompt() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        DatabaseFactory(context).use { factory ->
            val repo = LocalReferenceLookupRepository(factory)

            val authorState = executeReferenceLookup(repo, "東坡")
            assertNotNull(authorState.reference)
            assertTrue(authorState.reference!!.authors.any { it.author.nameSimp == "苏轼" })
            assertEquals(listOf("東", "坡"), authorState.rhymeChars)
            assertEquals(RhymeSystem.entries, authorState.rhymeLookups.map { it.system })

            val cipaiState = executeReferenceLookup(repo, "憶仙姿")
            assertTrue(cipaiState.reference!!.cipai.any { it.cipai.canonicalNameSimp == "如梦令" })

            val windState = executeReferenceLookup(repo, "風")
            assertTrue(windState.reference!!.dictionary.moedictEntries.isNotEmpty())
            assertTrue(windState.reference!!.dictionary.kangxiEntries.isNotEmpty())
            assertEquals(3, windState.rhymeLookups.size)

            val polyState = executeReferenceLookup(repo, "長")
            assertTrue(polyState.rhymeLookups.any { it.isPolyphonic })

            val moonState = executeReferenceLookup(repo, "明月")
            assertEquals(listOf("明", "月"), moonState.rhymeChars)
            assertEquals("明", moonState.selectedRhymeChar)

            val missState = executeReferenceLookup(repo, "不存在的罕见词")
            assertEquals(DictionaryStatus.INSTALLED_SEED, missState.reference!!.dictionary.status)

            // Render DictionarySheet across all 3 themes.
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val themeState = mutableStateOf("xuan_paper")
                val composeRef = AtomicReference<ComposeView>()
                scenario.onActivity { activity ->
                    val cv = ComposeView(activity).apply {
                        setContent {
                            ShiikaTheme(themeKey = themeState.value) {
                                DictionarySheet(
                                    state = windState,
                                    isTrad = false,
                                    onDismiss = {},
                                    onSelectRhymeChar = {},
                                    onAuthorClick = {},
                                    onCipaiClick = {},
                                    onOpenPackManager = {},
                                )
                            }
                        }
                    }
                    activity.addContentView(cv, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                    composeRef.set(cv)
                }
                try {
                    for (theme in listOf("xuan_paper", "eye_care", "dark")) {
                        instrumentation.runOnMainSync { themeState.value = theme }
                        instrumentation.waitForIdleSync()
                    }
                } finally {
                    scenario.onActivity {
                        val cv = composeRef.get()
                        (cv?.parent as? ViewGroup)?.removeView(cv)
                    }
                }
            }
        }
    }

    @Test
    fun profileUpdateCheckIsManualOnlyAndNewScreensRenderAcrossThreeThemes() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val privacy = LocalPrivacyConsentManager()
        val fontManager = CustomFontManager(context)
        val prefs = ReaderPreferencesRepository(context)
        val uncaught = AtomicReference<Throwable?>()
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, t ->
            uncaught.compareAndSet(null, t)
            prevHandler?.uncaughtException(thread, t)
        }

        try {
            DatabaseFactory(context).use { factory ->
                val library = LocalUserLibraryRepository(factory, GuestAuthProvider)
                val vm = ProfileViewModel(
                    libraryRepository = library,
                    offlinePackManager = OfflinePackManager(factory, privacy),
                    customFontManager = fontManager,
                    prefsRepository = prefs,
                    privacyConsentManager = privacy,
                    appUpdateChecker = AppUpdateChecker(privacy),
                )
                try {
                    // No automatic check on init; manual check without consent must require consent without network.
                    assertFalse(vm.checkingUpdate.value)
                    assertNull(vm.updateAvailable.value)
                    val notice = withTimeout(5_000) {
                        val deferred = async(start = CoroutineStart.UNDISPATCHED) { vm.notices.first() }
                        InstrumentationRegistry.getInstrumentation().runOnMainSync {
                            vm.checkForUpdate(BuildConfig.VERSION_NAME, isTrad = false)
                        }
                        deferred.await()
                    }
                    assertTrue(notice.needsConsent)
                    assertFalse(vm.checkingUpdate.value)
                } finally {
                    vm.viewModelScope.cancel()
                }
            }

            // Render all new screens across xuan_paper / eye_care / dark.
            val featured = FeaturedLineDetail(
                id = "fl:1",
                poemId = "poem:tang:du_mu:qiu_xi",
                authorId = "author:du_mu",
                textSimp = "银烛秋光冷画屏，轻罗小扇扑流萤。",
                textTrad = "銀燭秋光冷畫屏，輕羅小扇撲流螢。",
                titleSimp = "秋夕",
                titleTrad = "秋夕",
                authorNameSimp = "杜牧",
                authorNameTrad = "杜牧",
                dynastyNameSimp = "唐",
                dynastyNameTrad = "唐",
            )
            val packs = mapOf(
                PackType.POETRY_FULL to PackState("poetry_core.db", 0L, false),
                PackType.DICTIONARY to PackState("dict_seed.db", 0L, false),
            )
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val themeState = mutableStateOf("xuan_paper")
                val screenIndex = mutableStateOf(0)
                val composeRef = AtomicReference<ComposeView>()
                scenario.onActivity { activity ->
                    val cv = ComposeView(activity).apply {
                        setContent {
                            ShiikaTheme(themeKey = themeState.value) {
                                when (screenIndex.value) {
                                    0 -> HomeScreenContent(
                                        state = HomeUiState(loading = false, featuredLine = featured, featuredLineCount = 2),
                                        isTrad = false,
                                        onPoemClick = {},
                                        onNextLine = {},
                                        onOpenShareCard = {},
                                    )
                                    1 -> SearchScreenContent(
                                        isTrad = false,
                                        query = "",
                                        scope = Scope.ALL,
                                        mode = SearchMode.POEMS,
                                        browseState = BrowseDimensionsUiState(loading = false),
                                        referenceState = null,
                                        results = null,
                                        onQueryChange = {},
                                        onScopeChange = {},
                                        onModeChange = {},
                                        onSelectDimension = {},
                                        onFilterAuthorsByDynasty = {},
                                        onSelectRhymeChar = {},
                                        onPoemClick = {},
                                        onDynastyClick = { _, _ -> },
                                        onFormClick = { _, _ -> },
                                        onCollectionClick = { _, _ -> },
                                        onCipaiClick = {},
                                        onAuthorClick = {},
                                        onOpenPackManager = {},
                                    )
                                    2 -> CreationHubScreenContent(
                                        isTrad = false,
                                        excerpts = emptyList(),
                                        notes = emptyList(),
                                        creations = emptyList(),
                                        onPoemClick = {},
                                        onCipaiClick = {},
                                        onNewCreation = {},
                                        onEditCreation = {},
                                        onSharePoemCreation = {},
                                        onDeleteExcerpt = {},
                                        onUpdateNoteBody = { _, _ -> },
                                        onDeleteNote = {},
                                        onDeleteCreation = {},
                                        initialTab = 2,
                                    )
                                    3 -> ProfileScreenContent(
                                        isTrad = false,
                                        counts = ProfileSummaryCounts(1, 2, 3),
                                        packStates = packs,
                                        appearance = GlobalAppearance(),
                                        activeFontName = "霞鹜文楷",
                                        versionName = BuildConfig.VERSION_NAME,
                                        checkingUpdate = false,
                                        onOpenCollections = {},
                                        onOpenPreferences = {},
                                        onOpenDataPacks = {},
                                        onCheckUpdate = {},
                                        onOpenAbout = {},
                                    )
                                    4 -> PreferencesScreenContent(
                                        isTrad = false,
                                        appearance = GlobalAppearance(),
                                        defaultFont = fontManager.defaultFont,
                                        customFonts = emptyList(),
                                        onBack = {},
                                        onThemeChange = {},
                                        onScriptModeChange = {},
                                        onWritingModeChange = {},
                                        onFontSizeChange = {},
                                        onLineHeightChange = {},
                                        onLetterSpacingChange = {},
                                        onPagePaddingChange = {},
                                        onShowPingZeChange = {},
                                        onShowRhymeChange = {},
                                        onSelectFont = {},
                                        onImportFont = {},
                                        onDeleteFont = {},
                                    )
                                    else -> AboutScreenContent(
                                        isTrad = false,
                                        versionName = BuildConfig.VERSION_NAME,
                                        checkingUpdate = false,
                                        onBack = {},
                                        onOpenLicenses = {},
                                        onCheckUpdate = {},
                                        onOpenRepository = {},
                                    )
                                }
                            }
                        }
                    }
                    activity.addContentView(cv, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                    composeRef.set(cv)
                }
                try {
                    for (theme in listOf("xuan_paper", "eye_care", "dark")) {
                        instrumentation.runOnMainSync { themeState.value = theme }
                        for (idx in 0..5) {
                            instrumentation.runOnMainSync { screenIndex.value = idx }
                            instrumentation.waitForIdleSync()
                        }
                    }
                    assertNull(uncaught.get())
                } finally {
                    scenario.onActivity {
                        val cv = composeRef.get()
                        (cv?.parent as? ViewGroup)?.removeView(cv)
                    }
                }
            }
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(prevHandler)
        }
    }
}
