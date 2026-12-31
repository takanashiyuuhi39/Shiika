package me.yuuhi39.shiika

import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import me.yuuhi39.shiika.data.BookmarkType
import me.yuuhi39.shiika.data.CommentaryKind
import me.yuuhi39.shiika.data.DEFAULT_AUTHOR_FOLDER_ID
import me.yuuhi39.shiika.data.DEFAULT_POEM_FOLDER_ID
import me.yuuhi39.shiika.data.Folder
import me.yuuhi39.shiika.data.FolderType
import me.yuuhi39.shiika.data.Granularity
import me.yuuhi39.shiika.data.LocalPrivacyConsentManager
import me.yuuhi39.shiika.data.PoemVariant
import me.yuuhi39.shiika.data.isDefaultFolderId
import me.yuuhi39.shiika.settings.ReaderPreferencesRepository
import me.yuuhi39.shiika.settings.ScriptMode
import me.yuuhi39.shiika.ui.author.AuthorDetailScreen
import me.yuuhi39.shiika.ui.author.AuthorDetailViewModel
import me.yuuhi39.shiika.ui.collection.CollectionsScreen
import me.yuuhi39.shiika.ui.collection.CollectionsViewModel
import me.yuuhi39.shiika.ui.common.toTraditionalIfNeeded
import me.yuuhi39.shiika.ui.creation.CreationHubScreenContent
import me.yuuhi39.shiika.ui.profile.AboutScreenContent
import me.yuuhi39.shiika.ui.reader.CommentaryDisplayEntry
import me.yuuhi39.shiika.ui.reader.PoemCommentarySections
import me.yuuhi39.shiika.ui.reader.PoemCommentarySheet
import me.yuuhi39.shiika.ui.reader.PoemReaderScreen
import me.yuuhi39.shiika.ui.reader.PoemReaderViewModel
import me.yuuhi39.shiika.ui.reader.buildPoemCommentarySections
import me.yuuhi39.shiika.ui.theme.ShiikaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase6BAppTest {

    private val autumnId = "poem:tang:du_mu:qiu_xi"
    private val moonId = "poem:song_north:su_shi:shui_diao_ge_tou_ming_yue"
    private val suId = "author:song_north:su_shi"

    private fun allWindowRoots(): List<AccessibilityNodeInfo> {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val roots = automation.windows.mapNotNull { runCatching { it.root }.getOrNull() }
        return if (roots.isNotEmpty()) roots else listOfNotNull(automation.rootInActiveWindow)
    }

    private fun collectAllWindowTexts(): List<String> {
        val out = mutableListOf<String>()
        val seen = HashSet<String>()
        fun record(value: CharSequence?) {
            val s = value?.toString()?.trim().orEmpty()
            if (s.isNotEmpty() && seen.add(s)) out.add(s)
        }
        fun walk(node: AccessibilityNodeInfo?, depth: Int = 0) {
            if (node == null || depth > 50) return
            runCatching { node.refresh() }
            record(node.text)
            record(node.contentDescription)
            for (i in 0 until node.childCount) {
                val child = runCatching { node.getChild(i) }.getOrNull()
                if (child != null) walk(child, depth + 1)
            }
        }
        for (root in allWindowRoots()) {
            walk(root)
        }
        return out
    }

    private fun findClickableNode(predicate: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        fun search(node: AccessibilityNodeInfo?, depth: Int = 0): AccessibilityNodeInfo? {
            if (node == null || depth > 50) return null
            runCatching { node.refresh() }
            if (predicate(node)) {
                var cur: AccessibilityNodeInfo? = node
                var hops = 0
                while (cur != null && hops < 5) {
                    if (cur.isClickable) return cur
                    cur = runCatching { cur.parent }.getOrNull()
                    hops++
                }
                return node
            }
            for (i in 0 until node.childCount) {
                val found = search(runCatching { node.getChild(i) }.getOrNull(), depth + 1)
                if (found != null) return found
            }
            return null
        }
        for (root in allWindowRoots()) {
            val found = search(root)
            if (found != null) return found
        }
        return null
    }

    private fun awaitCondition(timeoutMs: Long = 10_000L, predicate: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return true
            Thread.sleep(150)
        }
        return predicate()
    }

    private fun clickNodeMatching(
        timeoutMs: Long = 10_000L,
        description: String,
        predicate: (AccessibilityNodeInfo) -> Boolean,
    ) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var target: AccessibilityNodeInfo? = null
        assertTrue(
            "Timed out waiting for clickable node: $description (visible=${collectAllWindowTexts()})",
            awaitCondition(timeoutMs) {
                target = findClickableNode(predicate)
                target != null
            },
        )
        val clicked = target!!.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        assertTrue("Failed to perform ACTION_CLICK on: $description", clicked)
        instrumentation.waitForIdleSync()
    }

    @Test
    fun defaultFoldersAutoInitializedOrderedFirstAndCannotBeDeleted() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val library = testEntryPoint().userLibraryRepository()
        val customFolder = Folder(name = "临时唐诗选", targetType = FolderType.POEM)
        val vm = CollectionsViewModel(library)
        try {
            assertTrue(
                "Default folders must be auto-initialized",
                awaitCondition {
                    runBlocking {
                        val ids = library.observeFolders().first().map { it.folder.id }
                        DEFAULT_POEM_FOLDER_ID in ids && DEFAULT_AUTHOR_FOLDER_ID in ids
                    }
                },
            )
            library.add(customFolder)
            assertTrue(
                awaitCondition {
                    runBlocking {
                        val list = library.observeFolders().first()
                        list.size >= 3 && list.any { it.folder.id == customFolder.id }
                    }
                },
            )
            val initialIds = library.observeFolders().first().map { it.folder.id }
            assertEquals(DEFAULT_POEM_FOLDER_ID, initialIds[0])
            assertEquals(DEFAULT_AUTHOR_FOLDER_ID, initialIds[1])
            assertTrue(initialIds.indexOf(customFolder.id) >= 2)

            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val isTradState = mutableStateOf(false)
                val composeRef = AtomicReference<ComposeView>()
                scenario.onActivity { activity ->
                    val cv = ComposeView(activity).apply {
                        setContent {
                            ShiikaTheme(themeKey = "xuan_paper") {
                                CollectionsScreen(
                                    isTrad = isTradState.value,
                                    onBack = {},
                                    onFolderClick = {},
                                    viewModel = vm,
                                )
                            }
                        }
                    }
                    activity.setContentView(cv)
                    composeRef.set(cv)
                }
                instrumentation.waitForIdleSync()

                // Simplified badge check
                assertTrue(
                    awaitCondition {
                        val texts = collectAllWindowTexts()
                        texts.any { it == "默认收藏夹" } && texts.any { it == "默认" }
                    },
                )

                // Open overflow menu on the first folder (DEFAULT_POEM_FOLDER_ID)
                clickNodeMatching(description = "更多操作") {
                    it.contentDescription?.toString() == "更多操作"
                }
                assertTrue(
                    "Expected 重命名 in default folder menu",
                    awaitCondition { collectAllWindowTexts().any { it == "重命名" } },
                )
                assertFalse(
                    "Default folder menu must NOT offer 删除: ${collectAllWindowTexts()}",
                    collectAllWindowTexts().any { it == "删除" },
                )

                // Dismiss menu via back action on instrumentation
                instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
                instrumentation.waitForIdleSync()

                // Traditional mode check
                instrumentation.runOnMainSync { isTradState.value = true }
                instrumentation.waitForIdleSync()
                assertTrue(
                    "Expected 預設收藏夾 and 預設 in Traditional mode: ${collectAllWindowTexts()}",
                    awaitCondition {
                        val texts = collectAllWindowTexts()
                        texts.any { it == "預設收藏夾" } && texts.any { it == "預設" }
                    },
                )
            }

            // Direct ViewModel guard prevents deleting default folders
            vm.deleteFolder(DEFAULT_POEM_FOLDER_ID)
            vm.deleteFolder(DEFAULT_AUTHOR_FOLDER_ID)
            Thread.sleep(300)
            val afterProtectedDelete = library.observeFolders().first().map { it.folder.id }
            assertTrue(DEFAULT_POEM_FOLDER_ID in afterProtectedDelete)
            assertTrue(DEFAULT_AUTHOR_FOLDER_ID in afterProtectedDelete)
            assertTrue(isDefaultFolderId(DEFAULT_POEM_FOLDER_ID))
            assertTrue(isDefaultFolderId(DEFAULT_AUTHOR_FOLDER_ID))

            // Custom folder CAN be deleted
            vm.deleteFolder(customFolder.id)
            assertTrue(
                "Custom folder should be deleted",
                awaitCondition {
                    runBlocking {
                        library.observeFolders().first().none { it.folder.id == customFolder.id }
                    }
                },
            )
        } finally {
            vm.viewModelScope.cancel()
            runCatching { library.deleteFolder(customFolder.id) }
        }
    }

    @Test
    fun oneTapQuickBookmarkShowsModifySnackbarAndOpensFolderSheetForPoemAndAuthor() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val prefs = ReaderPreferencesRepository(context)
        val originalGlobal = prefs.globalAppearance.first()
        val originalPoemOverride = prefs.poemOverride(autumnId).first()

        val entry = testEntryPoint()
        val poetry = entry.poetryRepository()
        val library = entry.userLibraryRepository()
        val lookup = entry.referenceLookupRepository()
        val fontManager = entry.customFontManager()
        val privacy = LocalPrivacyConsentManager()
        val encyclopedia = entry.encyclopediaRepository()

        // Ensure clean bookmark state for both targets
        library.observeBookmarksForTarget(BookmarkType.POEM, autumnId).first().forEach {
            library.deleteBookmark(it.id)
        }
        library.observeBookmarksForTarget(BookmarkType.AUTHOR, suId).first().forEach {
            library.deleteBookmark(it.id)
        }

        try {
            prefs.updateGlobal { it.copy(scriptMode = ScriptMode.SIMP) }
            prefs.resetPoemOverride(autumnId)

            // 1. Poem reader one-tap bookmark flow
            val poemVm = PoemReaderViewModel(
                savedStateHandle = SavedStateHandle(mapOf("poemId" to autumnId)),
                poetryRepository = poetry,
                libraryRepository = library,
                referenceLookupRepository = lookup,
                prefsRepository = prefs,
                customFontManager = fontManager,
            )
            try {
                assertTrue(awaitCondition { poemVm.uiState.value.detail != null })
                ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                    scenario.onActivity { activity ->
                        val cv = ComposeView(activity).apply {
                            setContent {
                                ShiikaTheme(themeKey = "xuan_paper") {
                                    PoemReaderScreen(
                                        onBack = {},
                                        onAuthorClick = {},
                                        onCipaiClick = {},
                                        onCollectionClick = { _, _ -> },
                                        onOpenPackManager = {},
                                        viewModel = poemVm,
                                    )
                                }
                            }
                        }
                        activity.setContentView(cv)
                    }
                    instrumentation.waitForIdleSync()

                    // First tap when unbookmarked -> quickBookmarkToDefault + snackbar with 修改
                    clickNodeMatching(description = "收藏") {
                        it.text?.toString() == "收藏"
                    }
                    assertTrue(
                        "Expected bookmark saved in DEFAULT_POEM_FOLDER_ID",
                        awaitCondition {
                            runBlocking {
                                library.observeBookmarksForTarget(BookmarkType.POEM, autumnId)
                                    .first()
                                    .any { it.folderId == DEFAULT_POEM_FOLDER_ID }
                            }
                        },
                    )
                    val snackbarReady = awaitCondition {
                        val texts = collectAllWindowTexts()
                        texts.any { it.contains("已放入默认收藏夹") } &&
                            texts.any { it == "修改" } &&
                            texts.any { it == "已藏" }
                    }
                    assertTrue(
                        "Expected snackbar '已放入默认收藏夹' and '修改': vmBookmarks=${poemVm.poemBookmarks.value.map { it.folderId }}, texts=${collectAllWindowTexts()}",
                        snackbarReady,
                    )
                    assertFalse(
                        "Folder sheet must NOT open automatically on first tap",
                        collectAllWindowTexts().any { it == "收藏诗文" },
                    )

                    // Tap 修改 -> opens BookmarkFolderSheet
                    clickNodeMatching(description = "修改") {
                        it.text?.toString() == "修改"
                    }
                    assertTrue(
                        "Expected BookmarkFolderSheet '收藏诗文' after tapping 修改: ${collectAllWindowTexts()}",
                        awaitCondition {
                            val texts = collectAllWindowTexts()
                            texts.any { it == "收藏诗文" } && texts.any { it == "默认收藏夹" }
                        },
                    )

                    // Dismiss sheet and tap 已藏 -> opens BookmarkFolderSheet directly
                    instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
                    instrumentation.waitForIdleSync()
                    assertTrue(awaitCondition { collectAllWindowTexts().none { it == "收藏诗文" } })

                    clickNodeMatching(description = "已藏") {
                        it.text?.toString() == "已藏"
                    }
                    assertTrue(
                        "Expected BookmarkFolderSheet directly when already bookmarked",
                        awaitCondition { collectAllWindowTexts().any { it == "收藏诗文" } },
                    )
                }
            } finally {
                poemVm.viewModelScope.cancel()
            }

            // 2. Author detail one-tap bookmark flow
            val authorVm = AuthorDetailViewModel(
                savedStateHandle = SavedStateHandle(mapOf("authorId" to suId)),
                poetryRepository = poetry,
                libraryRepository = library,
                encyclopediaRepository = encyclopedia,
                prefsRepository = prefs,
                privacyConsentManager = privacy,
            )
            try {
                assertTrue(awaitCondition { authorVm.uiState.value.detail != null })
                ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                    scenario.onActivity { activity ->
                        val cv = ComposeView(activity).apply {
                            setContent {
                                ShiikaTheme(themeKey = "xuan_paper") {
                                    AuthorDetailScreen(
                                        isTrad = false,
                                        onBack = {},
                                        onPoemClick = {},
                                        viewModel = authorVm,
                                    )
                                }
                            }
                        }
                        activity.setContentView(cv)
                    }
                    instrumentation.waitForIdleSync()

                    clickNodeMatching(description = "收藏") {
                        it.text?.toString() == "收藏"
                    }
                    assertTrue(
                        "Expected author bookmark saved in DEFAULT_AUTHOR_FOLDER_ID",
                        awaitCondition {
                            runBlocking {
                                library.observeBookmarksForTarget(BookmarkType.AUTHOR, suId)
                                    .first()
                                    .any { it.folderId == DEFAULT_AUTHOR_FOLDER_ID }
                            }
                        },
                    )
                    assertTrue(
                        "Expected snackbar on AuthorDetailScreen: ${collectAllWindowTexts()}",
                        awaitCondition {
                            val texts = collectAllWindowTexts()
                            texts.any { it.contains("已放入默认收藏夹") } &&
                                texts.any { it == "修改" }
                        },
                    )
                    clickNodeMatching(description = "修改") {
                        it.text?.toString() == "修改"
                    }
                    assertTrue(
                        "Expected BookmarkFolderSheet '收藏作者' after tapping 修改: ${collectAllWindowTexts()}",
                        awaitCondition {
                            val texts = collectAllWindowTexts()
                            texts.any { it == "收藏作者" } && texts.any { it == "默认收藏夹" }
                        },
                    )
                }
            } finally {
                authorVm.viewModelScope.cancel()
            }
        } finally {
            library.observeBookmarksForTarget(BookmarkType.POEM, autumnId).first().forEach {
                library.deleteBookmark(it.id)
            }
            library.observeBookmarksForTarget(BookmarkType.AUTHOR, suId).first().forEach {
                library.deleteBookmark(it.id)
            }
            prefs.updateGlobal { originalGlobal }
            if (originalPoemOverride.hasOverrides) {
                prefs.updatePoemOverride(autumnId) { originalPoemOverride }
            } else {
                prefs.resetPoemOverride(autumnId)
            }
        }
    }

    @Test
    fun readerBottomBarAndCreationTabsUseCommentaryAndNotesCopy() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val prefs = ReaderPreferencesRepository(context)
        val originalGlobal = prefs.globalAppearance.first()
        val originalMoonOverride = prefs.poemOverride(moonId).first()

        val entry = testEntryPoint()
        val poemVm = PoemReaderViewModel(
            savedStateHandle = SavedStateHandle(mapOf("poemId" to moonId)),
            poetryRepository = entry.poetryRepository(),
            libraryRepository = entry.userLibraryRepository(),
            referenceLookupRepository = entry.referenceLookupRepository(),
            prefsRepository = prefs,
            customFontManager = entry.customFontManager(),
        )
        try {
            assertTrue(awaitCondition { poemVm.uiState.value.detail != null })
            prefs.resetPoemOverride(moonId)
            prefs.updateGlobal { it.copy(scriptMode = ScriptMode.SIMP) }

            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val modeState = mutableStateOf(0) // 0 = reader, 1 = creation hub
                val isTradState = mutableStateOf(false)
                scenario.onActivity { activity ->
                    val cv = ComposeView(activity).apply {
                        setContent {
                            ShiikaTheme(themeKey = "xuan_paper") {
                                if (modeState.value == 0) {
                                    PoemReaderScreen(
                                        onBack = {},
                                        onAuthorClick = {},
                                        onCipaiClick = {},
                                        onCollectionClick = { _, _ -> },
                                        onOpenPackManager = {},
                                        viewModel = poemVm,
                                    )
                                } else {
                                    CreationHubScreenContent(
                                        isTrad = isTradState.value,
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
                                    )
                                }
                            }
                        }
                    }
                    activity.setContentView(cv)
                }
                instrumentation.waitForIdleSync()

                // Reader Simplified
                val simpReady = awaitCondition {
                    val texts = collectAllWindowTexts()
                    texts.any { it == "评注（2）" } && texts.any { it == "笔记" }
                }
                assertTrue(
                    "Expected 评注（2） and 笔记 on reader bottom bar: ${collectAllWindowTexts()}",
                    simpReady,
                )
                val simpReaderTexts = collectAllWindowTexts()
                assertFalse("Old label 校记 must be replaced", simpReaderTexts.any { it.startsWith("校记") })
                assertFalse("Old label 批注 must be replaced", simpReaderTexts.any { it.startsWith("批注") })

                // Reader Traditional
                prefs.updateGlobal { it.copy(scriptMode = ScriptMode.TRAD) }
                instrumentation.waitForIdleSync()
                val tradReady = awaitCondition {
                    val texts = collectAllWindowTexts()
                    texts.any { it == "評註（2）" } && texts.any { it == "筆記" }
                }
                assertTrue(
                    "Expected 評註（2） and 筆記 on reader bottom bar (Trad): vmScript=${poemVm.globalAppearance.value.scriptMode}, override=${poemVm.poemOverride.value.scriptMode}, prefsScript=${prefs.globalAppearance.first().scriptMode}, texts=${collectAllWindowTexts()}",
                    tradReady,
                )
                val tradReaderTexts = collectAllWindowTexts()
                assertFalse("Old label 校記 must be replaced", tradReaderTexts.any { it.startsWith("校記") })
                assertFalse("Old label 批註 must be replaced", tradReaderTexts.any { it.startsWith("批註") })

                // Creation Hub Simplified & Traditional
                instrumentation.runOnMainSync {
                    isTradState.value = false
                    modeState.value = 1
                }
                instrumentation.waitForIdleSync()
                assertTrue(
                    "Expected 摘抄 | 笔记 | 随笔: ${collectAllWindowTexts()}",
                    awaitCondition {
                        val texts = collectAllWindowTexts()
                        texts.any { it == "摘抄" } && texts.any { it == "笔记" } && texts.any { it == "随笔" }
                    },
                )
                assertFalse(collectAllWindowTexts().any { it.contains("批注") })

                instrumentation.runOnMainSync { isTradState.value = true }
                instrumentation.waitForIdleSync()
                assertTrue(
                    "Expected 摘抄 | 筆記 | 隨筆: ${collectAllWindowTexts()}",
                    awaitCondition {
                        val texts = collectAllWindowTexts()
                        texts.any { it == "摘抄" } && texts.any { it == "筆記" } && texts.any { it == "隨筆" }
                    },
                )
                assertFalse(collectAllWindowTexts().any { it.contains("批註") })
            }
        } finally {
            poemVm.viewModelScope.cancel()
            prefs.updateGlobal { originalGlobal }
            if (originalMoonOverride.hasOverrides) {
                prefs.updatePoemOverride(moonId) { originalMoonOverride }
            } else {
                prefs.resetPoemOverride(moonId)
            }
        }
    }

    @Test
    fun commentarySheetSectionsDeduplicationAndThreeThemesRendering() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val poetry = testEntryPoint().poetryRepository()

        // 1. Real DB poem: moon (TITLE_NOTE dedupes preface + 1 COMMENTARY = 2)
        val moonDetail = checkNotNull(poetry.poemDetail(moonId))
        val moonSections = buildPoemCommentarySections(moonDetail, isTrad = false)
        assertEquals(1, moonSections.titleNotes.size)
        assertEquals("东坡词", moonSections.titleNotes[0].sourceWork)
        assertEquals("宋·苏轼", moonSections.titleNotes[0].sourceAuthor)
        assertEquals(1, moonSections.commentaries.size)
        assertEquals("词苑丛谈", moonSections.commentaries[0].sourceWork)
        assertEquals("清·徐釚", moonSections.commentaries[0].sourceAuthor)
        assertEquals(2, moonSections.totalCount)

        // 2. Synthetic poem with non-duplicate preface -> prepended to titleNotes
        val syntheticPrefaceDetail = moonDetail.copy(
            commentaries = moonDetail.commentaries.filter { it.kind == CommentaryKind.COMMENTARY },
        )
        val withPreface = buildPoemCommentarySections(syntheticPrefaceDetail, isTrad = false)
        assertEquals(1, withPreface.titleNotes.size)
        assertEquals("原题小序", withPreface.titleNotes[0].sourceWork)
        assertNotNull(withPreface.titleNotes[0].sourceAuthor)

        // 3. Real DB poem: autumn (variants only)
        val autumnDetail = checkNotNull(poetry.poemDetail(autumnId))
        val autumnSections = buildPoemCommentarySections(autumnDetail, isTrad = false)
        assertTrue(autumnSections.titleNotes.isEmpty())
        assertTrue(autumnSections.commentaries.isEmpty())
        assertEquals(3, autumnSections.variants.size)
        assertEquals(3, autumnSections.totalCount)

        // 4. Empty case
        val emptySections = PoemCommentarySections(emptyList(), emptyList(), emptyList())
        assertTrue(emptySections.isEmpty)
        assertEquals(0, emptySections.totalCount)

        // Full 3-section model (including inline variant with sourceNote)
        val fullSections = PoemCommentarySections(
            titleNotes = listOf(
                CommentaryDisplayEntry(
                    id = "tn:1",
                    sourceWork = "东坡词",
                    sourceAuthor = "宋·苏轼",
                    content = "丙辰中秋，欢饮达旦，大醉，作此篇，兼怀子由。",
                ),
            ),
            commentaries = listOf(
                CommentaryDisplayEntry(
                    id = "cm:1",
                    sourceWork = "词苑丛谈",
                    sourceAuthor = "清·徐釚",
                    content = "中秋词自东坡《水调歌头》一出，余词尽废。",
                ),
            ),
            variants = listOf(
                PoemVariant(
                    id = "vr:1",
                    poemId = moonId,
                    granularity = Granularity.INLINE,
                    paragraphIndex = 0,
                    startOffset = 0,
                    endOffset = 2,
                    baseText = "天阶",
                    variantText = "天街",
                    sourceNote = "一作天街（自动归并异本）",
                ),
            ),
        )

        // Check rendering across all 3 themes & partial / empty states
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val themeState = mutableStateOf("xuan_paper")
            val isTradState = mutableStateOf(false)
            val sectionsState = mutableStateOf(fullSections)
            scenario.onActivity { activity ->
                val cv = ComposeView(activity).apply {
                    setContent {
                        ShiikaTheme(themeKey = themeState.value) {
                            PoemCommentarySheet(
                                sections = sectionsState.value,
                                isTrad = isTradState.value,
                                onDismiss = {},
                            )
                        }
                    }
                }
                activity.setContentView(cv)
            }
            instrumentation.waitForIdleSync()

            for (theme in listOf("xuan_paper", "eye_care", "dark")) {
                instrumentation.runOnMainSync {
                    themeState.value = theme
                    isTradState.value = false
                    sectionsState.value = fullSections
                }
                instrumentation.waitForIdleSync()
                assertTrue(
                    "Expected 3 sections rendered in $theme: ${collectAllWindowTexts()}",
                    awaitCondition {
                        val texts = collectAllWindowTexts()
                        texts.any { it == "题注" } &&
                            texts.any { it == "评注" } &&
                            texts.any { it == "历代评注" } &&
                            texts.any { it == "异文校记" } &&
                            texts.any { it == "东坡词" } &&
                            texts.any { it == "宋·苏轼" } &&
                            texts.any { it == "词苑丛谈" } &&
                            texts.any { it == "清·徐釚" } &&
                            texts.any { it.contains("天街") }
                    },
                )
            }

            // Partial case: variants only -> hides 题注 section
            instrumentation.runOnMainSync { sectionsState.value = autumnSections }
            instrumentation.waitForIdleSync()
            assertTrue(
                "Expected only 异文校记 section: ${collectAllWindowTexts()}",
                awaitCondition {
                    val texts = collectAllWindowTexts()
                    texts.any { it == "异文校记" } && texts.none { it == "题注" }
                },
            )

            // Empty state Simplified & Traditional
            instrumentation.runOnMainSync {
                isTradState.value = false
                sectionsState.value = emptySections
            }
            instrumentation.waitForIdleSync()
            assertTrue(
                awaitCondition {
                    collectAllWindowTexts().any { it.contains("暂未收录该篇文献评注与校记") }
                },
            )

            instrumentation.runOnMainSync { isTradState.value = true }
            instrumentation.waitForIdleSync()
            assertTrue(
                awaitCondition {
                    collectAllWindowTexts().any { it.contains("暫未收錄該篇文獻評註與校記") }
                },
            )
        }
    }

    @Test
    fun bundledTraditionalReadingsCoverEditionsAndSupplementaryCharacters() {
        val readings = "渐歇、爷、銮、堕、鲲、剑、迳、湿、垆、惭、七弦"
        assertEquals(readings, toTraditionalIfNeeded(readings, false))
        assertEquals("漸歇、爺、鑾、墮、鯤、劍、逕、溼、壚、慚、七絃", toTraditionalIfNeeded(readings, true))
        assertEquals("𠁞儣𠗣🌙劍", toTraditionalIfNeeded("𠀾𠆲㓆🌙剑", true))
        assertEquals("註云白髮，皇后讀東坡詞", toTraditionalIfNeeded("注云白发，皇后读东坡词", true))
        assertEquals("燻裏卻", toTraditionalIfNeeded("熏里却", true))
        assertEquals("", toTraditionalIfNeeded("", true))
    }

    @Test
    fun commentarySheetTraditionalModeConvertsMetadataVariantsAndShowsDistinctHeader() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val poetry = testEntryPoint().poetryRepository()

        // Direct helper checks (passthrough + phrase calibration + 1-to-many guards)
        assertEquals("东坡词", toTraditionalIfNeeded("东坡词", isTrad = false))
        assertEquals("東坡詞", toTraditionalIfNeeded("东坡词", isTrad = true))
        assertEquals("詞苑叢談", toTraditionalIfNeeded("词苑丛谈", isTrad = true))
        assertEquals("宋·蘇軾", toTraditionalIfNeeded("宋·苏轼", isTrad = true))
        assertEquals("清·厲鶚編", toTraditionalIfNeeded("清·厉鹗编", isTrad = true))
        assertEquals("宋詩紀事", toTraditionalIfNeeded("宋诗纪事", isTrad = true))
        assertEquals("全唐詩異本", toTraditionalIfNeeded("全唐诗异本", isTrad = true))
        assertEquals("一作天街（自動歸併異本）", toTraditionalIfNeeded("一作天街（自动归并异本）", isTrad = true))
        assertEquals("銀", toTraditionalIfNeeded("银", isTrad = true))
        assertEquals("紅", toTraditionalIfNeeded("红", isTrad = true))
        assertEquals("註云", toTraditionalIfNeeded("注云", isTrad = true))
        assertEquals("陸游", toTraditionalIfNeeded("陆游", isTrad = true))
        assertEquals("范仲淹", toTraditionalIfNeeded("范仲淹", isTrad = true))

        // Real DB poem: moon (TITLE_NOTE + COMMENTARY)
        val moonDetail = checkNotNull(poetry.poemDetail(moonId))
        val moonTrad = buildPoemCommentarySections(moonDetail, isTrad = true)
        assertEquals(1, moonTrad.titleNotes.size)
        assertEquals("東坡詞", moonTrad.titleNotes[0].sourceWork)
        assertEquals("宋·蘇軾", moonTrad.titleNotes[0].sourceAuthor)
        assertEquals(1, moonTrad.commentaries.size)
        assertEquals("詞苑叢談", moonTrad.commentaries[0].sourceWork)
        assertEquals("清·徐釚", moonTrad.commentaries[0].sourceAuthor)

        // Real DB poem: autumn (NOTE_ONLY fallback + INLINE exact slice from contentTrad)
        val autumnDetail = checkNotNull(poetry.poemDetail(autumnId))
        val autumnTrad = buildPoemCommentarySections(autumnDetail, isTrad = true)
        assertEquals(3, autumnTrad.variants.size)
        val noteOnly = autumnTrad.variants.first { it.granularity == Granularity.NOTE_ONLY }
        assertEquals("銀", noteOnly.baseText)
        assertEquals("紅", noteOnly.variantText)
        assertEquals("維基文庫《秋夕》校記", noteOnly.sourceNote)
        val inlineBases = autumnTrad.variants
            .filter { it.granularity == Granularity.INLINE }
            .map { it.baseText }
            .toSet()
        assertTrue("Expected 天階 slice in $inlineBases", "天階" in inlineBases)
        assertTrue("Expected 臥 slice in $inlineBases", "臥" in inlineBases)

        // Out-of-bounds offset variant fallback -> uses toTraditionalIfNeeded
        val fallbackVariant = PoemVariant(
            id = "vr:oob",
            poemId = moonId,
            granularity = Granularity.INLINE,
            paragraphIndex = 99,
            startOffset = 0,
            endOffset = 1,
            baseText = "银",
            variantText = "红",
            sourceNote = "全唐诗异本",
        )
        val moonWithFallbackTrad = buildPoemCommentarySections(
            moonDetail.copy(variants = listOf(fallbackVariant)),
            isTrad = true,
        )
        assertEquals("銀", moonWithFallbackTrad.variants[0].baseText)
        assertEquals("紅", moonWithFallbackTrad.variants[0].variantText)
        assertEquals("全唐詩異本", moonWithFallbackTrad.variants[0].sourceNote)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val modeState = mutableStateOf(0) // 0 = moon+fallback, 1 = autumn, 2 = about
            val aboutTradState = mutableStateOf(false)
            scenario.onActivity { activity ->
                val cv = ComposeView(activity).apply {
                    setContent {
                        ShiikaTheme(themeKey = "xuan_paper") {
                            when (modeState.value) {
                                0 -> PoemCommentarySheet(
                                    sections = moonWithFallbackTrad,
                                    isTrad = true,
                                    onDismiss = {},
                                )
                                1 -> PoemCommentarySheet(
                                    sections = autumnTrad,
                                    isTrad = true,
                                    onDismiss = {},
                                )
                                else -> AboutScreenContent(
                                    isTrad = aboutTradState.value,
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
                activity.setContentView(cv)
            }
            instrumentation.waitForIdleSync()

            // 1. Combined moon + fallback variant in Traditional mode
            assertTrue(
                "Expected Traditional commentary sheet with distinct header: ${collectAllWindowTexts()}",
                awaitCondition {
                    val texts = collectAllWindowTexts()
                    texts.any { it == "評註" } &&
                        texts.any { it == "題註" } &&
                        texts.any { it == "歷代評註" } &&
                        texts.any { it == "異文校記" } &&
                        texts.any { it == "東坡詞" } &&
                        texts.any { it == "宋·蘇軾" } &&
                        texts.any { it == "詞苑叢談" } &&
                        texts.any { it == "清·徐釚" } &&
                        texts.any { it == "底本：銀" } &&
                        texts.any { it == "異文：紅" } &&
                        texts.any { it == "說明：全唐詩異本" }
                },
            )
            val moonTexts = collectAllWindowTexts()
            for (forbidden in listOf("东坡词", "词苑丛谈", "宋·苏轼", "历代评注", "底本：银", "異文：红", "全唐诗异本")) {
                assertFalse("Simplified leak '$forbidden' found in $moonTexts", moonTexts.any { it.contains(forbidden) })
            }

            // 2. Real autumn poem variants in Traditional mode
            instrumentation.runOnMainSync { modeState.value = 1 }
            instrumentation.waitForIdleSync()
            assertTrue(
                "Expected Traditional autumn variants: ${collectAllWindowTexts()}",
                awaitCondition {
                    val texts = collectAllWindowTexts()
                    texts.any { it == "異文校記" } &&
                        texts.any { it == "底本：銀" } &&
                        texts.any { it == "異文：紅" } &&
                        texts.any { it == "說明：維基文庫《秋夕》校記" } &&
                        texts.any { it == "底本：天階" } &&
                        texts.any { it == "底本：臥" }
                },
            )
            val autumnTexts = collectAllWindowTexts()
            for (forbidden in listOf("底本：银", "異文：红", "底本：天阶", "底本：卧", "维基文库")) {
                assertFalse("Simplified leak '$forbidden' found in $autumnTexts", autumnTexts.any { it.contains(forbidden) })
            }

            // 3. AboutScreen copy updated in both Simplified & Traditional
            instrumentation.runOnMainSync {
                aboutTradState.value = false
                modeState.value = 2
            }
            instrumentation.waitForIdleSync()
            assertTrue(
                "Expected updated Simp copy on AboutScreen: ${collectAllWindowTexts()}",
                awaitCondition { collectAllWindowTexts().any { it.contains("摘抄笔记与随笔创作") } },
            )
            assertFalse(collectAllWindowTexts().any { it.contains("摘抄批注") })

            instrumentation.runOnMainSync { aboutTradState.value = true }
            instrumentation.waitForIdleSync()
            assertTrue(
                "Expected updated Trad copy on AboutScreen: ${collectAllWindowTexts()}",
                awaitCondition { collectAllWindowTexts().any { it.contains("摘抄筆記與隨筆創作") } },
            )
            assertFalse(collectAllWindowTexts().any { it.contains("摘抄批註") })
        }
    }
}
