package me.yuuhi39.shiika.ui.creation

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import java.io.File
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.CipaiWithCount
import me.yuuhi39.shiika.data.CreationKind
import me.yuuhi39.shiika.data.PoemSummary
import me.yuuhi39.shiika.prosody.PoemProsodyAnalysis
import me.yuuhi39.shiika.prosody.RhymeSystem
import me.yuuhi39.shiika.prosody.Tone
import me.yuuhi39.shiika.ui.common.DeleteConfirmDialog
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.rhymeSystemLabel
import me.yuuhi39.shiika.ui.common.violationLabel
import me.yuuhi39.shiika.ui.reader.ShareCardRequest
import me.yuuhi39.shiika.ui.reader.ShareCardSheet
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreationEditorScreen(
    isTrad: Boolean,
    cssTheme: String,
    activeFontFile: File?,
    onBack: () -> Unit,
    onPoemClick: (String) -> Unit,
    onCipaiClick: (String) -> Unit,
    viewModel: CreationEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showCipaiPicker by remember { mutableStateOf(false) }
    var showPoemPicker by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val selectedCipai = remember(state.cipaiId, state.allCipai) {
        state.cipaiId?.let { id -> state.allCipai.firstOrNull { it.id == id } }
    }
    val canSave = state.title.isNotBlank() || state.content.isNotBlank()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = when {
                            state.kind == CreationKind.POEM && state.isExisting -> bi(isTrad, "编辑诗歌", "編輯詩歌")
                            state.kind == CreationKind.POEM -> bi(isTrad, "写诗", "寫詩")
                            state.isExisting -> bi(isTrad, "编辑小作文", "編輯小作文")
                            else -> bi(isTrad, "写小作文", "寫小作文")
                        },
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
                    if (state.kind == CreationKind.POEM && state.content.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .widthIn(min = 48.dp)
                                .clickable { showShareSheet = true }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = bi(isTrad, "制笺", "製箋"),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    TextButton(
                        onClick = { viewModel.save(onBack) },
                        enabled = canSave && !state.saving,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = bi(isTrad, "保存", "保存"),
                            color = if (canSave) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                ShiikaThemeExtras.colors.subtle
                            },
                            fontWeight = FontWeight.Medium,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        ResponsiveContentBox(modifier = Modifier.padding(padding)) {
            if (state.loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                }
                return@ResponsiveContentBox
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = viewModel::updateTitle,
                    singleLine = true,
                    label = { Text(bi(isTrad, "标题", "標題")) },
                    placeholder = {
                        Text(
                            if (state.kind == CreationKind.POEM) {
                                bi(isTrad, "例如：秋夜闻雨", "例如：秋夜聞雨")
                            } else {
                                bi(isTrad, "例如：重读《秋夕》随记", "例如：重讀《秋夕》隨記")
                            },
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = state.content,
                    onValueChange = viewModel::updateContent,
                    minLines = if (state.kind == CreationKind.POEM) 6 else 10,
                    maxLines = 24,
                    label = { Text(bi(isTrad, "正文", "正文")) },
                    placeholder = {
                        Text(
                            if (state.kind == CreationKind.POEM) {
                                bi(isTrad, "落笔吟咏，每句可换行或以标点分隔", "落筆吟詠，每句可換行或以標點分隔")
                            } else {
                                bi(isTrad, "自由记录读诗心得、札记或长文随笔", "自由記錄讀詩心得、札記或長文隨筆")
                            },
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (state.kind == CreationKind.POEM) {
                    PoemCreationOptionsCard(
                        isTrad = isTrad,
                        selectedCipai = selectedCipai,
                        rhymeSystem = state.rhymeSystem,
                        prosodyAssistEnabled = state.prosodyAssistEnabled,
                        analysis = state.prosodyAnalysis,
                        onOpenCipaiPicker = { showCipaiPicker = true },
                        onOpenCipaiDetail = { id -> onCipaiClick(id) },
                        onRhymeSystemChange = viewModel::selectRhymeSystem,
                        onProsodyAssistChange = viewModel::setProsodyAssistEnabled,
                    )
                }

                // Linked original poem (supported for ESSAY and optionally POEM)
                LinkedPoemCard(
                    isTrad = isTrad,
                    linkedPoem = state.linkedPoemSummary,
                    onPick = { showPoemPicker = true },
                    onUnlink = { viewModel.linkPoem(null) },
                    onOpenPoem = { id -> onPoemClick(id) },
                )

                if (state.isExisting) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = bi(isTrad, "删除此篇", "刪除此篇"),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showCipaiPicker) {
        CipaiPickerSheet(
            isTrad = isTrad,
            cipaiList = state.allCipai,
            selectedId = state.cipaiId,
            onDismiss = { showCipaiPicker = false },
            onSelect = { id ->
                viewModel.selectCipai(id)
                showCipaiPicker = false
            },
        )
    }

    if (showPoemPicker) {
        PoemLinkPickerSheet(
            isTrad = isTrad,
            query = state.poemSearchQuery,
            results = state.poemSearchResults,
            onQueryChange = viewModel::searchPoems,
            onDismiss = { showPoemPicker = false },
            onSelect = { summary ->
                viewModel.linkPoem(summary)
                showPoemPicker = false
            },
        )
    }

    if (showShareSheet) {
        val req = ShareCardRequest(
            title = state.title.trim().ifBlank { bi(isTrad, "无题", "無題") },
            dynasty = "",
            author = bi(isTrad, "自题", "自題"),
            bodyText = state.content.trim(),
            isExcerpt = false,
            isTrad = isTrad,
        )
        ShareCardSheet(
            request = req,
            cssTheme = cssTheme,
            fontFile = activeFontFile,
            onDismiss = { showShareSheet = false },
            onSharePlainText = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, req.plainTextForShare())
                }
                context.startActivity(Intent.createChooser(intent, bi(isTrad, "分享作品", "分享作品")))
            },
            onError = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
        )
    }

    if (showDeleteConfirm) {
        DeleteConfirmDialog(
            isTrad = isTrad,
            title = bi(isTrad, "删除随笔", "刪除隨筆"),
            message = bi(isTrad, "确认删除当前作品吗？", "確認刪除當前作品嗎？"),
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                viewModel.delete(onBack)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PoemCreationOptionsCard(
    isTrad: Boolean,
    selectedCipai: CipaiWithCount?,
    rhymeSystem: RhymeSystem,
    prosodyAssistEnabled: Boolean,
    analysis: PoemProsodyAnalysis?,
    onOpenCipaiPicker: () -> Unit,
    onOpenCipaiDetail: (String) -> Unit,
    onRhymeSystemChange: (RhymeSystem) -> Unit,
    onProsodyAssistChange: (Boolean) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Optional Cipai association
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(onClick = onOpenCipaiPicker),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bi(isTrad, "关联词牌（可选）", "關聯詞牌（可選）"),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (selectedCipai != null) {
                            if (isTrad) selectedCipai.canonicalNameTrad else selectedCipai.canonicalNameSimp
                        } else {
                            bi(isTrad, "未关联（近体诗或自由体）", "未關聯（近體詩或自由體）")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (selectedCipai != null) {
                    TextButton(
                        onClick = { onOpenCipaiDetail(selectedCipai.id) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = bi(isTrad, "看谱", "看譜"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            // Rhyme book selector
            Text(
                text = bi(isTrad, "韵书", "韻書"),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RhymeSystem.entries.forEach { system ->
                    val selected = rhymeSystem == system
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .background(
                                color = if (selected) {
                                    ShiikaThemeExtras.colors.accentSoft
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLowest
                                },
                                shape = RoundedCornerShape(8.dp),
                            )
                            .border(
                                width = if (selected) 0.9.dp else 0.5.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = RoundedCornerShape(8.dp),
                            )
                            .clickable { onRhymeSystemChange(system) }
                            .padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = rhymeSystemLabel(system, isTrad),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            // Optional prosody check toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bi(isTrad, "格律辅助", "格律輔助"),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = bi(
                            isTrad,
                            "实时校验平仄与韵脚（可选）",
                            "實時校驗平仄與韻腳（可選）",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = prosodyAssistEnabled,
                    onCheckedChange = onProsodyAssistChange,
                )
            }

            if (prosodyAssistEnabled && analysis != null) {
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                val summaryLine = buildList {
                    analysis.detectedForm?.takeIf { it.isNotBlank() }?.let { add(it) }
                    if (analysis.dominantRhymeGroups.isNotEmpty()) {
                        add(
                            bi(isTrad, "韵部：", "韻部：") +
                                analysis.dominantRhymeGroups.take(2).joinToString(" / "),
                        )
                    }
                    if (analysis.patternMatchedLength == false) {
                        add(bi(isTrad, "字数与所选词谱未完全对齐", "字數與所選詞譜未完全對齊"))
                    }
                }.joinToString(" · ")
                if (summaryLine.isNotBlank()) {
                    Text(
                        text = summaryLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                analysis.lines.forEach { line ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            line.chars.forEach { ch ->
                                val toneMark = when (ch.tone) {
                                    Tone.PING -> "平"
                                    Tone.ZE -> "仄"
                                    Tone.BOTH -> "中"
                                    Tone.UNKNOWN -> "？"
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = ch.char,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (ch.isViolation) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                    Text(
                                        text = if (ch.isRhymePosition) {
                                            bi(isTrad, "韵", "韻")
                                        } else {
                                            toneMark
                                        },
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp,
                                        color = if (ch.isRhymePosition || ch.isViolation) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            ShiikaThemeExtras.colors.subtle
                                        },
                                    )
                                }
                            }
                        }
                        if (line.violations.isNotEmpty()) {
                            Text(
                                text = line.violations.joinToString(" · ") { violationLabel(it, isTrad) },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkedPoemCard(
    isTrad: Boolean,
    linkedPoem: PoemSummary?,
    onPick: () -> Unit,
    onUnlink: () -> Unit,
    onOpenPoem: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = bi(isTrad, "关联原诗（可选）", "關聯原詩（可選）"),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (linkedPoem != null) {
                val pTitle = if (isTrad) linkedPoem.titleTrad else linkedPoem.titleSimp
                val pDynasty = if (isTrad) linkedPoem.dynastyNameTrad else linkedPoem.dynastyNameSimp
                val pAuthor = if (isTrad) linkedPoem.authorNameTrad else linkedPoem.authorNameSimp
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPoem(linkedPoem.id) }
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "$pDynasty · $pAuthor《$pTitle》",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = bi(isTrad, "点击查看原诗", "點擊查看原詩"),
                        style = MaterialTheme.typography.bodySmall,
                        color = ShiikaThemeExtras.colors.subtle,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = onPick,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(bi(isTrad, "更换", "更換"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(
                        onClick = onUnlink,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(bi(isTrad, "解除关联", "解除關聯"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = bi(isTrad, "未关联原诗", "未關聯原詩"),
                        style = MaterialTheme.typography.bodySmall,
                        color = ShiikaThemeExtras.colors.subtle,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onPick,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(bi(isTrad, "选择原诗", "選擇原詩"), color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CipaiPickerSheet(
    isTrad: Boolean,
    cipaiList: List<CipaiWithCount>,
    selectedId: String?,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(filter, cipaiList, isTrad) {
        val kw = filter.trim()
        if (kw.isEmpty()) cipaiList
        else cipaiList.filter { item ->
            item.canonicalNameSimp.contains(kw) ||
                item.canonicalNameTrad.contains(kw) ||
                item.aliases.any { it.aliasSimp.contains(kw) || it.aliasTrad.contains(kw) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp, max = 520.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = bi(isTrad, "选择词牌", "選擇詞牌"),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                if (selectedId != null) {
                    TextButton(
                        onClick = { onSelect(null) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(bi(isTrad, "清除", "清除"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it },
                singleLine = true,
                placeholder = { Text(bi(isTrad, "筛选词牌名或别名", "篩選詞牌名或別名")) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(filtered, key = { it.id }) { cipai ->
                    val name = if (isTrad) cipai.canonicalNameTrad else cipai.canonicalNameSimp
                    val isSelected = cipai.id == selectedId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSelect(cipai.id) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) {
                            ShiikaThemeExtras.colors.accentSoft
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${cipai.poemCount} 首",
                                style = MaterialTheme.typography.labelSmall,
                                color = ShiikaThemeExtras.colors.subtle,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PoemLinkPickerSheet(
    isTrad: Boolean,
    query: String,
    results: List<PoemSummary>,
    onQueryChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSelect: (PoemSummary) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp, max = 520.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = bi(isTrad, "关联原诗", "關聯原詩"),
                style = MaterialTheme.typography.titleLarge,
            )
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text(bi(isTrad, "输入诗题、作者或名句检索", "輸入詩題、作者或名句檢索")) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            if (results.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (query.isBlank()) {
                            bi(isTrad, "输入关键词查找要关联的原诗", "輸入關鍵詞查找要關聯的原詩")
                        } else {
                            bi(isTrad, "未找到相关诗词", "未找到相關詩詞")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = ShiikaThemeExtras.colors.subtle,
                    )
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(results, key = { it.id }) { summary ->
                        val title = if (isTrad) summary.titleTrad else summary.titleSimp
                        val dynasty = if (isTrad) summary.dynastyNameTrad else summary.dynastyNameSimp
                        val author = if (isTrad) summary.authorNameTrad else summary.authorNameSimp
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(summary) },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "$dynasty · $author",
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
