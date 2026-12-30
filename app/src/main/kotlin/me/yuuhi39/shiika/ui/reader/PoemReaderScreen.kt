package me.yuuhi39.shiika.ui.reader

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.ViewGroup
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.yuuhi39.shiika.data.BookmarkType
import me.yuuhi39.shiika.data.Excerpt
import me.yuuhi39.shiika.data.Note
import me.yuuhi39.shiika.data.NoteType
import me.yuuhi39.shiika.data.PoemVariant
import me.yuuhi39.shiika.data.TextAnchor
import me.yuuhi39.shiika.prosody.CipaiPatternParser
import me.yuuhi39.shiika.prosody.PoemProsodyAnalysis
import me.yuuhi39.shiika.prosody.ProsodyEngine
import me.yuuhi39.shiika.settings.WritingMode
import me.yuuhi39.shiika.ui.common.AppearanceSheet
import me.yuuhi39.shiika.ui.common.BookmarkFolderSheet
import me.yuuhi39.shiika.ui.common.NoteEditorDialog
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.formatDate
import me.yuuhi39.shiika.ui.theme.ShiikaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PoemReaderScreen(
    onBack: () -> Unit,
    onAuthorClick: (String) -> Unit,
    onCipaiClick: (String) -> Unit,
    onCollectionClick: (collectionId: String, collectionName: String) -> Unit,
    onOpenPackManager: () -> Unit,
    viewModel: PoemReaderViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val globalAppearance by viewModel.globalAppearance.collectAsState()
    val poemOverride by viewModel.poemOverride.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val poemBookmarks by viewModel.poemBookmarks.collectAsState()
    val excerpts by viewModel.excerpts.collectAsState()
    val notes by viewModel.notes.collectAsState()
    val dictionaryState by viewModel.dictionaryState.collectAsState()

    val isSystemDark = isSystemInDarkTheme()
    val effective = remember(globalAppearance, poemOverride, isSystemDark) {
        globalAppearance.resolve(poemOverride, isSystemDark)
    }
    val activeFontFile = remember(effective.fontId) {
        viewModel.resolveFontFile(effective.fontId)
    }
    val customFontUrl = remember(activeFontFile?.absolutePath, activeFontFile?.lastModified()) {
        activeFontFile?.let { buildCustomFontUrl(it.name) }
    }
    val isTrad = effective.isTrad

    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showProsodySheet by remember { mutableStateOf(false) }
    var showBookmarkSheet by remember { mutableStateOf(false) }
    var showVariantsSheet by remember { mutableStateOf(false) }
    var showNotesExcerptsSheet by remember { mutableStateOf(false) }
    var shareCardRequest by remember { mutableStateOf<ShareCardRequest?>(null) }
    var activeVariant by remember { mutableStateOf<PoemVariant?>(null) }
    var pendingAnnotationAnchor by remember { mutableStateOf<TextAnchor?>(null) }
    var editingNote by remember { mutableStateOf<Note?>(null) }
    var showWholeNoteEditor by remember { mutableStateOf(false) }
    var selectionEvent by remember { mutableStateOf<ReaderSelectionEvent?>(null) }
    var webViewRef by remember { mutableStateOf<ShiikaWebView?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    val animationsEnabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) > 0f
        }.getOrDefault(true)
    }
    // API 30 DrawGL safety: fade an upper paper scrim instead of applying alpha to the WebView container.
    val scrimAlpha = remember { Animatable(if (animationsEnabled) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (animationsEnabled) {
            scrimAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
            )
        }
    }

    val detail = uiState.detail
    val isBookmarked = poemBookmarks.isNotEmpty()
    val bookmarkedFolderIds = remember(poemBookmarks) {
        poemBookmarks.mapTo(HashSet()) { it.folderId }
    }

    val recommendedProsody = remember(detail?.poem?.id) {
        detail?.let {
            ProsodyEngine.recommendedEnabled(
                subgenre = it.poem.subgenre,
                dynastyId = it.poem.dynastyId,
                formCategory = it.poem.formCategory.name,
            )
        } ?: false
    }
    val defaultRhymeSystem = remember(detail?.poem?.id) {
        detail?.let {
            ProsodyEngine.defaultSystem(
                subgenre = it.poem.subgenre,
                formCategory = it.poem.formCategory.name,
            )
        } ?: ProsodyEngine.defaultSystem(null)
    }
    val showPingZe = effective.showPingZe
    val showRhyme = effective.showRhyme
    val anyProsodyEnabled = showPingZe || showRhyme
    val activeRhymeSystem = poemOverride.rhymeSystem ?: defaultRhymeSystem

    // Both branches below assign value, including the early return when analysis is disabled.
    @Suppress("ProduceStateDoesNotAssignValue")
    val prosodyAnalysis by produceState<PoemProsodyAnalysis?>(
        initialValue = null,
        key1 = detail?.poem?.id,
        key2 = isTrad,
        key3 = Triple(anyProsodyEnabled, activeRhymeSystem, uiState.cipaiPatterns),
    ) {
        if (detail == null || !anyProsodyEnabled) {
            value = null
            return@produceState
        }
        val content = if (isTrad) detail.poem.contentTrad else detail.poem.contentSimp
        val cipaiPatterns = uiState.cipaiPatterns
        value = withContext(Dispatchers.Default) {
            val hanCount = content.codePoints().filter {
                Character.UnicodeScript.of(it) == Character.UnicodeScript.HAN
            }.count().toInt()
            val matchedPattern = cipaiPatterns
                .asSequence()
                .map { CipaiPatternParser.parse(it.patternText) }
                .filter { it.stanzas.isNotEmpty() }
                .firstOrNull { it.charCount == hanCount }
            ProsodyEngine.analyze(
                text = content,
                subgenre = detail.poem.subgenre.takeIf { it.isNotBlank() },
                dynastyId = detail.poem.dynastyId,
                system = activeRhymeSystem,
                pattern = matchedPattern,
                formCategory = detail.poem.formCategory.name,
            )
        }
    }

    val prosodySummary = remember(prosodyAnalysis, isTrad) {
        val a = prosodyAnalysis ?: return@remember null
        val parts = buildList {
            a.detectedForm?.takeIf { it.isNotBlank() }?.let { add(it) }
            if (a.dominantRhymeGroups.isNotEmpty()) {
                val label = bi(isTrad, "韵部：", "韻部：")
                add(label + a.dominantRhymeGroups.take(2).joinToString(" / "))
            }
        }
        parts.joinToString(" · ").ifBlank { null }
    }

    // Keep listener bound to latest poem detail, notes, and callbacks.
    DisposableEffect(webViewRef, detail, notes, isTrad) {
        val wv = webViewRef
        if (wv != null) {
            wv.jsBridge.listener = object : ReaderBridgeListener {
                override fun onSelectionChanged(event: ReaderSelectionEvent) {
                    selectionEvent = if (event.isCleared || event.isNonContent) null else event
                }

                override fun onVariantClick(variantId: String) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeVariant = detail?.variants?.firstOrNull { it.id == variantId }
                }

                override fun onAnnotationClick(noteId: String) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    editingNote = notes.firstOrNull { it.id == noteId }
                }

                override fun onEntityClick(type: String, id: String) {
                    when (type) {
                        "author" -> onAuthorClick(id)
                        "cipai" -> onCipaiClick(id)
                        "collection" -> {
                            val entry = detail?.collections?.firstOrNull { it.collection.id == id }
                            val name = if (entry != null) {
                                if (isTrad) entry.collection.nameTrad else entry.collection.nameSimp
                            } else ""
                            onCollectionClick(id, name)
                        }
                    }
                }
            }
        }
        onDispose {
            wv?.jsBridge?.listener = null
        }
    }

    // Shell-core theme lockstep: wrap the entire reader screen (bars, dialogs, sheets) in effective.cssTheme.
    ShiikaTheme(themeKey = effective.cssTheme, fontFile = activeFontFile) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            // DESIGN.md §5.3: Ultra-clean frameless top bar — no repeated poem title, no divider, pure Chinese actions.
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = bi(isTrad, "返回", "返回"),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    val writingLabel = if (effective.writingMode == WritingMode.VERTICAL_RL) {
                        bi(isTrad, "横排", "橫排")
                    } else {
                        bi(isTrad, "竖排", "直排")
                    }
                    ReaderTopAction(
                        label = writingLabel,
                        contentDesc = if (effective.writingMode == WritingMode.VERTICAL_RL) {
                            bi(isTrad, "切换横排", "切換橫排")
                        } else {
                            bi(isTrad, "切换竖排", "切換直排")
                        },
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.toggleWritingMode(effective.writingMode)
                        },
                    )
                    ReaderTopAction(
                        label = if (isTrad) "繁" else "简",
                        contentDesc = if (isTrad) {
                            bi(isTrad, "切换简体", "切換簡體")
                        } else {
                            bi(isTrad, "切换繁体", "切換繁體")
                        },
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.toggleScript(effective.scriptMode)
                        },
                    )
                    ReaderTopAction(
                        label = bi(isTrad, "字号", "字號"),
                        contentDesc = bi(isTrad, "排版设置", "排版設置"),
                        onClick = { showAppearanceSheet = true },
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            if (detail != null) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showBookmarkSheet = true
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (isBookmarked) {
                                        bi(isTrad, "已藏", "已藏")
                                    } else {
                                        bi(isTrad, "收藏", "收藏")
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isBookmarked) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    fontWeight = if (isBookmarked) FontWeight.Medium else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showProsodySheet = true
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = bi(isTrad, "格律", "格律"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (anyProsodyEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    fontWeight = if (anyProsodyEnabled) FontWeight.Medium else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showVariantsSheet = true
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                val variantCount = detail.variants.size
                                Text(
                                    text = if (variantCount > 0) {
                                        bi(isTrad, "校记（$variantCount）", "校記（$variantCount）")
                                    } else {
                                        bi(isTrad, "校记", "校記")
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable { showNotesExcerptsSheet = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                val count = notes.size
                                Text(
                                    text = if (count > 0) {
                                        bi(isTrad, "批注（$count）", "批註（$count）")
                                    } else {
                                        bi(isTrad, "批注", "批註")
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val title = if (isTrad) detail.poem.titleTrad else detail.poem.titleSimp
                                        val dynasty = if (isTrad) detail.dynasty.nameTrad else detail.dynasty.nameSimp
                                        val author = if (isTrad) detail.author.nameTrad else detail.author.nameSimp
                                        val content = if (isTrad) detail.poem.contentTrad else detail.poem.contentSimp
                                        shareCardRequest = ShareCardRequest(
                                            title = title,
                                            dynasty = dynasty,
                                            author = author,
                                            bodyText = content,
                                            isExcerpt = false,
                                            isTrad = isTrad,
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = bi(isTrad, "诗笺", "詩箋"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                uiState.loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }

                uiState.notFound || detail == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(bi(isTrad, "未找到该诗词", "未找到該詩詞"))
                    }
                }

                else -> {
                    val paragraphs = remember(detail.poem.id, isTrad) {
                        (if (isTrad) detail.poem.contentTrad else detail.poem.contentSimp).split("\n")
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val containerW = constraints.maxWidth
                        val containerH = constraints.maxHeight
                        val density = LocalDensity.current

                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                ShiikaWebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    )
                                }.also { wv ->
                                    webViewRef = wv
                                }
                            },
                            update = { wv ->
                                val content = if (effective.isTrad) detail.poem.contentTrad else detail.poem.contentSimp
                                wv.renderPoem(detail, effective, customFontUrl)
                                wv.updateHighlights(excerpts, notes, effective.isTrad)
                                wv.updateProsody(content, prosodyAnalysis, showPingZe, showRhyme)
                            },
                            onRelease = { wv ->
                                if (webViewRef === wv) webViewRef = null
                                wv.destroySafely()
                            },
                        )

                        val activeSel = selectionEvent
                        if (activeSel != null) {
                            val computedAnchor = remember(activeSel, paragraphs) {
                                if (!activeSel.isValidSingleParagraph) {
                                    null
                                } else {
                                    val pText = paragraphs.getOrNull(activeSel.paragraphIdx)
                                    if (pText == null || activeSel.utf16End > pText.length) {
                                        null
                                    } else {
                                        runCatching {
                                            TextAnchor.from(
                                                pText,
                                                activeSel.paragraphIdx,
                                                activeSel.utf16Start,
                                                activeSel.utf16End,
                                            )
                                        }.getOrNull()
                                    }
                                }
                            }

                            val marginPx = with(density) { 12.dp.roundToPx() }
                            val estimatedBarWidthPx = with(density) { 312.dp.roundToPx() }
                                .coerceAtMost((containerW - marginPx * 2).coerceAtLeast(1))
                            val estimatedBarHeightPx = with(density) {
                                (if (activeSel.isCrossParagraph) 78.dp else 56.dp).roundToPx()
                            }

                            val offset = remember(activeSel.rect, containerW, containerH, estimatedBarHeightPx) {
                                val r = activeSel.rect
                                val cssToPx = if (r.viewportWidth > 0f) {
                                    containerW.toFloat() / r.viewportWidth
                                } else {
                                    density.density
                                }
                                val anchorFirst = if (r.rectCount > 1 && r.firstRect?.isValid == true) {
                                    r.firstRect
                                } else null
                                val targetBounds = when {
                                    anchorFirst != null -> Triple(
                                        (anchorFirst.left + anchorFirst.right) / 2f,
                                        anchorFirst.top,
                                        anchorFirst.bottom,
                                    )
                                    r.hasValidBounds -> Triple(
                                        (r.left + r.right) / 2f,
                                        r.top,
                                        r.bottom,
                                    )
                                    else -> null
                                }
                                if (targetBounds != null) {
                                    val centerX = (targetBounds.first * cssToPx).roundToInt()
                                    val topY = (targetBounds.second * cssToPx).roundToInt()
                                    val bottomY = (targetBounds.third * cssToPx).roundToInt()
                                    val x = (centerX - estimatedBarWidthPx / 2).coerceIn(
                                        marginPx,
                                        (containerW - estimatedBarWidthPx - marginPx).coerceAtLeast(marginPx),
                                    )
                                    val aboveY = topY - estimatedBarHeightPx - marginPx
                                    val y = if (aboveY >= marginPx) {
                                        aboveY
                                    } else {
                                        (bottomY + marginPx).coerceIn(
                                            marginPx,
                                            (containerH - estimatedBarHeightPx - marginPx).coerceAtLeast(marginPx),
                                        )
                                    }
                                    IntOffset(x, y)
                                } else {
                                    IntOffset(marginPx, marginPx)
                                }
                            }

                            SelectionActionBar(
                                event = activeSel,
                                canAnchor = computedAnchor != null && !activeSel.isCrossParagraph,
                                isTrad = isTrad,
                                onLookupDictionary = {
                                    val query = activeSel.quoted
                                    webViewRef?.clearReaderSelection()
                                    selectionEvent = null
                                    viewModel.lookupDictionary(query)
                                },
                                onExcerpt = {
                                    val anchor = computedAnchor ?: return@SelectionActionBar
                                    viewModel.addExcerpt(anchor, isTrad)
                                    webViewRef?.clearReaderSelection()
                                    selectionEvent = null
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            bi(isTrad, "已加入摘抄", "已加入摘抄"),
                                        )
                                    }
                                },
                                onAnnotate = {
                                    val anchor = computedAnchor ?: return@SelectionActionBar
                                    webViewRef?.clearReaderSelection()
                                    selectionEvent = null
                                    pendingAnnotationAnchor = anchor
                                },
                                onShare = {
                                    val title = if (isTrad) detail.poem.titleTrad else detail.poem.titleSimp
                                    val dynasty = if (isTrad) detail.dynasty.nameTrad else detail.dynasty.nameSimp
                                    val author = if (isTrad) detail.author.nameTrad else detail.author.nameSimp
                                    val quoted = activeSel.quoted
                                    webViewRef?.clearReaderSelection()
                                    selectionEvent = null
                                    shareCardRequest = ShareCardRequest(
                                        title = title,
                                        dynasty = dynasty,
                                        author = author,
                                        bodyText = quoted,
                                        isExcerpt = true,
                                        isTrad = isTrad,
                                    )
                                },
                                onDismiss = {
                                    webViewRef?.clearReaderSelection()
                                    selectionEvent = null
                                },
                                modifier = Modifier
                                    .offset { offset }
                                    .widthIn(max = 320.dp),
                            )
                        }
                    }
                }
            }

            if (scrimAlpha.value > 0.001f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = scrimAlpha.value }
                        .background(MaterialTheme.colorScheme.background),
                )
            }
        }
    }

    dictionaryState?.let { dictState ->
        DictionarySheet(
            state = dictState,
            isTrad = isTrad,
            onDismiss = viewModel::dismissDictionary,
            onSelectRhymeChar = viewModel::selectDictionaryRhymeChar,
            onAuthorClick = onAuthorClick,
            onCipaiClick = onCipaiClick,
            onOpenPackManager = onOpenPackManager,
        )
    }

    pendingAnnotationAnchor?.let { anchor ->
        NoteEditorDialog(
            isTrad = isTrad,
            title = bi(isTrad, "添加段落批注", "添加段落批註"),
            quotedText = anchor.quotedText,
            initialBody = "",
            showDelete = false,
            onDismiss = { pendingAnnotationAnchor = null },
            onSave = { body ->
                viewModel.addAnnotation(anchor, body)
                pendingAnnotationAnchor = null
                scope.launch {
                    snackbarHostState.showSnackbar(bi(isTrad, "已保存批注", "已保存批註"))
                }
            },
        )
    }

    editingNote?.let { note ->
        NoteEditorDialog(
            isTrad = isTrad,
            title = if (note.noteType == NoteType.ANNOTATION) {
                bi(isTrad, "编辑段落批注", "編輯段落批註")
            } else {
                bi(isTrad, "编辑整首笔记", "編輯整首筆記")
            },
            quotedText = note.anchor?.quotedText,
            initialBody = note.body,
            showDelete = true,
            onDismiss = { editingNote = null },
            onSave = { body ->
                viewModel.updateNoteBody(note.id, body)
                editingNote = null
            },
            onDelete = {
                viewModel.deleteNote(note.id)
                editingNote = null
            },
        )
    }

    if (showWholeNoteEditor) {
        NoteEditorDialog(
            isTrad = isTrad,
            title = bi(isTrad, "新建整首笔记", "新建整首筆記"),
            quotedText = null,
            initialBody = "",
            showDelete = false,
            onDismiss = { showWholeNoteEditor = false },
            onSave = { body ->
                viewModel.addWholeNote(body)
                showWholeNoteEditor = false
            },
        )
    }

    if (showBookmarkSheet) {
        BookmarkFolderSheet(
            isTrad = isTrad,
            targetType = BookmarkType.POEM,
            folders = folders,
            bookmarkedFolderIds = bookmarkedFolderIds,
            onDismiss = { showBookmarkSheet = false },
            onToggleFolder = viewModel::toggleBookmark,
            onCreateFolder = viewModel::createFolder,
        )
    }

    if (showVariantsSheet && detail != null) {
        PoemVariantsSheet(
            variants = detail.variants,
            isTrad = isTrad,
            onDismiss = { showVariantsSheet = false },
        )
    }

    if (showNotesExcerptsSheet) {
        PoemNotesExcerptsSheet(
            isTrad = isTrad,
            notes = notes,
            excerpts = excerpts,
            onDismiss = { showNotesExcerptsSheet = false },
            onAddWholeNote = { showWholeNoteEditor = true },
            onEditNote = { editingNote = it },
            onDeleteNote = { viewModel.deleteNote(it.id) },
            onDeleteExcerpt = { viewModel.deleteExcerpt(it.id) },
        )
    }

    activeVariant?.let { v ->
        AlertDialog(
            onDismissRequest = { activeVariant = null },
            title = { Text(bi(isTrad, "异文校记", "異文校記")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = bi(isTrad, "底本：${v.baseText}", "底本：${v.baseText}"),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = bi(isTrad, "异文：${v.variantText}", "異文：${v.variantText}"),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (!v.sourceNote.isNullOrBlank()) {
                        Text(
                            text = bi(isTrad, "说明：${v.sourceNote}", "說明：${v.sourceNote}"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeVariant = null }) {
                    Text(bi(isTrad, "关闭", "關閉"))
                }
            },
        )
    }

    shareCardRequest?.let { req ->
        ShareCardSheet(
            request = req,
            cssTheme = effective.cssTheme,
            fontFile = activeFontFile,
            onDismiss = { shareCardRequest = null },
            onSharePlainText = {
                sharePlainText(
                    context = context,
                    text = req.plainTextForShare(),
                    chooserTitle = if (req.isExcerpt) {
                        bi(isTrad, "分享选段", "分享選段")
                    } else {
                        bi(isTrad, "分享诗词", "分享詩詞")
                    },
                )
            },
            onError = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
        )
    }

    if (showAppearanceSheet) {
        AppearanceSheet(
            effective = effective,
            isPoemOverrideMode = true,
            onDismiss = { showAppearanceSheet = false },
            onWritingModeChange = viewModel::setWritingMode,
            onScriptModeChange = viewModel::setScriptMode,
            onThemeChange = viewModel::setReaderTheme,
            onFontSizeChange = viewModel::setFontSizeSp,
            onLineHeightChange = viewModel::setLineHeightMultiplier,
            onLetterSpacingChange = viewModel::setLetterSpacingEm,
            onPagePaddingChange = viewModel::setPagePaddingDp,
            onResetOverrides = viewModel::resetPoemOverrides,
        )
    }

    if (showProsodySheet) {
        ProsodySheet(
            effective = effective,
            showPingZe = showPingZe,
            showRhyme = showRhyme,
            rhymeSystem = activeRhymeSystem,
            prosodySummary = prosodySummary,
            prosodyRecommended = recommendedProsody,
            onDismiss = { showProsodySheet = false },
            onShowPingZeChange = viewModel::setShowPingZe,
            onShowRhymeChange = viewModel::setShowRhyme,
            onRhymeSystemChange = viewModel::setRhymeSystem,
            onResetProsody = viewModel::resetProsodyOverrides,
        )
    }
    }
}

@Composable
private fun ReaderTopAction(
    label: String,
    contentDesc: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .semantics { contentDescription = contentDesc }
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun sharePlainText(context: Context, text: String, chooserTitle: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
}

@Composable
private fun SelectionActionBar(
    event: ReaderSelectionEvent,
    canAnchor: Boolean,
    isTrad: Boolean,
    onLookupDictionary: () -> Unit,
    onExcerpt: () -> Unit,
    onAnnotate: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                ActionBarButton(
                    label = bi(isTrad, "查辞典", "查辭典"),
                    enabled = !event.isCrossParagraph && event.quoted.isNotBlank(),
                    onClick = onLookupDictionary,
                )
                ActionBarButton(
                    label = bi(isTrad, "摘抄", "摘抄"),
                    enabled = canAnchor,
                    onClick = onExcerpt,
                )
                ActionBarButton(
                    label = bi(isTrad, "批注", "批註"),
                    enabled = canAnchor,
                    onClick = onAnnotate,
                )
                ActionBarButton(
                    label = bi(isTrad, "分享", "分享"),
                    enabled = event.quoted.isNotBlank(),
                    onClick = onShare,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = bi(isTrad, "清除选区", "清除選區"),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            if (event.isCrossParagraph) {
                Text(
                    text = bi(
                        isTrad,
                        "跨段选区不支持摘抄与批注，仅支持分享",
                        "跨段選區不支援摘抄與批註，僅支援分享",
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ActionBarButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 44.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PoemNotesExcerptsSheet(
    isTrad: Boolean,
    notes: List<Note>,
    excerpts: List<Excerpt>,
    onDismiss: () -> Unit,
    onAddWholeNote: () -> Unit,
    onEditNote: (Note) -> Unit,
    onDeleteNote: (Note) -> Unit,
    onDeleteExcerpt: (Excerpt) -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp, max = 520.dp)
                .padding(bottom = 20.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    SheetUnderlineTab(
                        label = bi(isTrad, "笔记与批注", "筆記與批註"),
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                    )
                    SheetUnderlineTab(
                        label = bi(isTrad, "摘抄", "摘抄"),
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                    )
                }
                if (selectedTab == 0) {
                    TextButton(
                        onClick = onAddWholeNote,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(bi(isTrad, "整首笔记", "整首筆記"))
                    }
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            if (selectedTab == 0) {
                if (notes.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = bi(isTrad, "暂无笔记或段落批注", "暫無筆記或段落批註"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(notes, key = { it.id }) { note ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = if (note.noteType == NoteType.WHOLE) {
                                                bi(isTrad, "整首笔记", "整首筆記")
                                            } else {
                                                bi(isTrad, "段落批注", "段落批註")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = formatDate(note.sync.updatedAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    note.anchor?.quotedText?.let { quoted ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(IntrinsicSize.Min),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(1.5.dp)
                                                    .fillMaxHeight()
                                                    .background(MaterialTheme.colorScheme.outline),
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = quoted,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Text(
                                        text = note.body,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        IconButton(onClick = { onEditNote(note) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.Edit,
                                                contentDescription = bi(isTrad, "编辑", "編輯"),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        IconButton(onClick = { onDeleteNote(note) }) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = bi(isTrad, "删除", "刪除"),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (excerpts.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = bi(isTrad, "暂无摘抄，长按正文选词即可摘抄", "暫無摘抄，長按正文選詞即可摘抄"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(excerpts, key = { it.id }) { ex ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(1.5.dp)
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.outline),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = ex.anchor.quotedText,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = formatDate(ex.sync.createdAt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onDeleteExcerpt(ex) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = bi(isTrad, "删除摘抄", "刪除摘抄"),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetUnderlineTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(16.dp)
                .height(1.5.dp)
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else androidx.compose.ui.graphics.Color.Transparent,
                ),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PoemVariantsSheet(
    variants: List<PoemVariant>,
    isTrad: Boolean,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 200.dp, max = 520.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = bi(isTrad, "异文校记", "異文校記"),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            if (variants.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 44.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = bi(isTrad, "本篇暂无异文校记", "本篇暫無異文校記"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(variants, key = { it.id }) { variant ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = bi(
                                        isTrad,
                                        "底本：${variant.baseText}",
                                        "底本：${variant.baseText}",
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = bi(
                                        isTrad,
                                        "异文：${variant.variantText}",
                                        "異文：${variant.variantText}",
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                variant.sourceNote?.takeIf { it.isNotBlank() }?.let { note ->
                                    Text(
                                        text = bi(isTrad, "说明：$note", "說明：$note"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
