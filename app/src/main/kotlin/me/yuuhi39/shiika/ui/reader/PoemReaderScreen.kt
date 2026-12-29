package me.yuuhi39.shiika.ui.reader

import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.PoemVariant
import me.yuuhi39.shiika.data.TextAnchor
import me.yuuhi39.shiika.settings.WritingMode
import me.yuuhi39.shiika.ui.common.AppearanceSheet
import me.yuuhi39.shiika.ui.common.bi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PoemReaderScreen(
    onBack: () -> Unit,
    onAuthorClick: (String) -> Unit,
    onCipaiClick: (String) -> Unit,
    onCollectionClick: (collectionId: String, collectionName: String) -> Unit,
    viewModel: PoemReaderViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val globalAppearance by viewModel.globalAppearance.collectAsState()
    val poemOverride by viewModel.poemOverride.collectAsState()
    val isSystemDark = isSystemInDarkTheme()
    val effective = remember(globalAppearance, poemOverride, isSystemDark) {
        globalAppearance.resolve(poemOverride, isSystemDark)
    }
    val isTrad = effective.isTrad

    var showAppearanceSheet by remember { mutableStateOf(false) }
    var activeVariant by remember { mutableStateOf<PoemVariant?>(null) }
    var selectionEvent by remember { mutableStateOf<ReaderSelectionEvent?>(null) }
    var webViewRef by remember { mutableStateOf<ShiikaWebView?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val detail = uiState.detail

    // Keep listener bound to latest poem detail & callbacks.
    DisposableEffect(webViewRef, detail, isTrad) {
        val wv = webViewRef
        if (wv != null) {
            wv.jsBridge.listener = object : ReaderBridgeListener {
                override fun onSelectionChanged(event: ReaderSelectionEvent) {
                    selectionEvent = if (event.isCleared || event.isNonContent) null else event
                }

                override fun onVariantClick(variantId: String) {
                    activeVariant = detail?.variants?.firstOrNull { it.id == variantId }
                }

                override fun onAnnotationClick(noteId: String) {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            bi(isTrad, "批注 $noteId 将在 Phase 2 接通", "批註 $noteId 將在 Phase 2 接通"),
                        )
                    }
                }

                override fun onEntityClick(type: String, id: String) {
                    when (type) {
                        "author" -> onAuthorClick(id)
                        "cipai" -> onCipaiClick(id)
                    }
                }
            }
        }
        onDispose {
            wv?.jsBridge?.listener = null
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (detail != null) {
                            if (isTrad) detail.poem.titleTrad else detail.poem.titleSimp
                        } else {
                            bi(isTrad, "阅读", "閱讀")
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = bi(isTrad, "返回", "返回"),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.toggleWritingMode(effective.writingMode) }) {
                        Icon(
                            imageVector = if (effective.writingMode == WritingMode.VERTICAL_RL) {
                                Icons.Filled.ViewStream
                            } else {
                                Icons.Filled.ViewColumn
                            },
                            contentDescription = if (effective.writingMode == WritingMode.VERTICAL_RL) {
                                bi(isTrad, "切换横排", "切換橫排")
                            } else {
                                bi(isTrad, "切换竖排", "切換直排")
                            },
                        )
                    }
                    TextButton(onClick = { viewModel.toggleScript(effective.scriptMode) }) {
                        Text(
                            text = if (isTrad) "繁" else "简",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    IconButton(onClick = { showAppearanceSheet = true }) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = bi(isTrad, "排版设置", "排版設置"),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (detail != null && detail.collections.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    detail.collections.forEach { entry ->
                        val colName = if (isTrad) entry.collection.nameTrad else entry.collection.nameSimp
                        AssistChip(
                            onClick = { onCollectionClick(entry.collection.id, colName) },
                            label = {
                                Text(
                                    text = if (!entry.note.isNullOrBlank()) "$colName · ${entry.note}" else colName,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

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
                                wv.renderPoem(detail, effective)
                            },
                            onRelease = { wv ->
                                if (webViewRef === wv) webViewRef = null
                                wv.destroySafely()
                            },
                        )

                        val activeSel = selectionEvent
                        if (activeSel != null) {
                            val verificationOk = remember(activeSel, paragraphs) {
                                if (!activeSel.isValidSingleParagraph) {
                                    null
                                } else {
                                    val pText = paragraphs.getOrNull(activeSel.paragraphIdx)
                                    if (pText == null || activeSel.utf16End > pText.length) {
                                        false
                                    } else {
                                        runCatching {
                                            val anchor = TextAnchor.from(
                                                pText,
                                                activeSel.paragraphIdx,
                                                activeSel.utf16Start,
                                                activeSel.utf16End,
                                            )
                                            anchor.paragraphIndex == activeSel.paragraphIdx &&
                                                anchor.startOffset == activeSel.utf16Start &&
                                                anchor.endOffset == activeSel.utf16End &&
                                                anchor.quotedText == activeSel.quoted &&
                                                anchor.prefixContext == activeSel.prefix &&
                                                anchor.suffixContext == activeSel.suffix
                                        }.getOrDefault(false)
                                    }
                                }
                            }

                            val marginPx = with(density) { 12.dp.roundToPx() }
                            val estimatedBarWidthPx = with(density) { 300.dp.roundToPx() }
                                .coerceAtMost((containerW - marginPx * 2).coerceAtLeast(1))
                            val estimatedBarHeightPx = with(density) { 86.dp.roundToPx() }

                            val offset = remember(activeSel.rect, containerW, containerH) {
                                val r = activeSel.rect
                                val cssToPx = if (r.viewportWidth > 0f) {
                                    containerW.toFloat() / r.viewportWidth
                                } else {
                                    density.density
                                }
                                val anchorFirst = if (r.rectCount > 1 && r.firstRect?.isValid == true) {
                                    r.firstRect
                                } else null
                                if (anchorFirst != null) {
                                    val centerX = ((anchorFirst.left + anchorFirst.right) / 2f * cssToPx).roundToInt()
                                    val topY = (anchorFirst.top * cssToPx).roundToInt()
                                    val bottomY = (anchorFirst.bottom * cssToPx).roundToInt()

                                    val x = (centerX - estimatedBarWidthPx / 2)
                                        .coerceIn(marginPx, (containerW - estimatedBarWidthPx - marginPx).coerceAtLeast(marginPx))
                                    val aboveY = topY - estimatedBarHeightPx - marginPx
                                    val y = if (aboveY >= marginPx) {
                                        aboveY
                                    } else {
                                        (bottomY + marginPx)
                                            .coerceIn(marginPx, (containerH - estimatedBarHeightPx - marginPx).coerceAtLeast(marginPx))
                                    }
                                    IntOffset(x, y)
                                } else if (r.hasValidBounds) {
                                    val centerX = ((r.left + r.right) / 2f * cssToPx).roundToInt()
                                    val topY = (r.top * cssToPx).roundToInt()
                                    val bottomY = (r.bottom * cssToPx).roundToInt()

                                    val x = (centerX - estimatedBarWidthPx / 2)
                                        .coerceIn(marginPx, (containerW - estimatedBarWidthPx - marginPx).coerceAtLeast(marginPx))
                                    val aboveY = topY - estimatedBarHeightPx - marginPx
                                    val y = if (aboveY >= marginPx) {
                                        aboveY
                                    } else {
                                        (bottomY + marginPx)
                                            .coerceIn(marginPx, (containerH - estimatedBarHeightPx - marginPx).coerceAtLeast(marginPx))
                                    }
                                    IntOffset(x, y)
                                } else {
                                    IntOffset(marginPx, marginPx)
                                }
                            }

                            SelectionValidationBar(
                                event = activeSel,
                                anchorVerified = verificationOk,
                                isTrad = isTrad,
                                onDismiss = {
                                    webViewRef?.clearReaderSelection()
                                    selectionEvent = null
                                },
                                modifier = Modifier
                                    .offset { offset }
                                    .widthIn(max = 310.dp),
                            )
                        }
                    }
                }
            }
        }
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
}

@Composable
private fun SelectionValidationBar(
    event: ReaderSelectionEvent,
    anchorVerified: Boolean?,
    isTrad: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 6.dp,
        shadowElevation = 6.dp,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (event.isCrossParagraph) {
                    Icon(
                        imageVector = Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = bi(isTrad, "跨段选区已禁用单段锚点", "跨段選區已禁用單段錨點"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Icon(
                        imageVector = if (anchorVerified == true) Icons.Filled.Verified else Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = if (anchorVerified == true) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "「${event.quoted}」",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = bi(isTrad, "清除选区", "清除選區"),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            if (!event.isCrossParagraph) {
                Spacer(Modifier.height(2.dp))
                val verifyText = when (anchorVerified) {
                    true -> bi(isTrad, "TextAnchor 一致", "TextAnchor 一致")
                    false -> bi(isTrad, "锚点校验不一致", "錨點校驗不一致")
                    null -> ""
                }
                Text(
                    text = "P${event.paragraphIdx} [${event.utf16Start}, ${event.utf16End}) · $verifyText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
