package me.yuuhi39.shiika.ui.creation

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import java.io.File
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.Creation
import me.yuuhi39.shiika.data.CreationKind
import me.yuuhi39.shiika.data.Note
import me.yuuhi39.shiika.data.NoteType
import me.yuuhi39.shiika.ui.common.DeleteConfirmDialog
import me.yuuhi39.shiika.ui.common.NoteEditorDialog
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.creationKindLabel
import me.yuuhi39.shiika.ui.common.formatDate
import me.yuuhi39.shiika.ui.reader.ShareCardRequest
import me.yuuhi39.shiika.ui.reader.ShareCardSheet
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

@Composable
fun CreationHubScreen(
    isTrad: Boolean,
    cssTheme: String,
    activeFontFile: File?,
    onPoemClick: (String) -> Unit,
    onCipaiClick: (String) -> Unit,
    onNewCreation: (CreationKind) -> Unit,
    onEditCreation: (Creation) -> Unit,
    viewModel: CreationHubViewModel = hiltViewModel(),
) {
    val excerpts by viewModel.excerpts.collectAsState()
    val notes by viewModel.notes.collectAsState()
    val creations by viewModel.creations.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var shareCardRequest by remember { mutableStateOf<ShareCardRequest?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        CreationHubScreenContent(
            isTrad = isTrad,
            excerpts = excerpts,
            notes = notes,
            creations = creations,
            onPoemClick = onPoemClick,
            onCipaiClick = onCipaiClick,
            onNewCreation = onNewCreation,
            onEditCreation = onEditCreation,
            onSharePoemCreation = { item ->
                shareCardRequest = ShareCardRequest(
                    title = item.title.ifBlank { bi(isTrad, "无题", "無題") },
                    dynasty = "",
                    author = bi(isTrad, "自题", "自題"),
                    bodyText = item.content,
                    isExcerpt = false,
                    isTrad = isTrad,
                )
            },
            onDeleteExcerpt = viewModel::deleteExcerpt,
            onUpdateNoteBody = viewModel::updateNoteBody,
            onDeleteNote = viewModel::deleteNote,
            onDeleteCreation = viewModel::deleteCreation,
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
        )
    }

    shareCardRequest?.let { req ->
        ShareCardSheet(
            request = req,
            cssTheme = cssTheme,
            fontFile = activeFontFile,
            onDismiss = { shareCardRequest = null },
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
}

@Composable
internal fun CreationHubScreenContent(
    isTrad: Boolean,
    excerpts: List<ExcerptItem>,
    notes: List<NoteItem>,
    creations: List<CreationListItem>,
    onPoemClick: (String) -> Unit,
    onCipaiClick: (String) -> Unit,
    onNewCreation: (CreationKind) -> Unit,
    onEditCreation: (Creation) -> Unit,
    onSharePoemCreation: (Creation) -> Unit,
    onDeleteExcerpt: (String) -> Unit,
    onUpdateNoteBody: (String, String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onDeleteCreation: (String) -> Unit,
    initialTab: Int = 0,
) {
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var creationFilter by remember { mutableStateOf<CreationKind?>(null) }
    var showNewChooser by remember { mutableStateOf(false) }
    var deletingExcerpt by remember { mutableStateOf<ExcerptItem?>(null) }
    var editingNote by remember { mutableStateOf<Note?>(null) }
    var deletingNote by remember { mutableStateOf<Note?>(null) }
    var deletingCreation by remember { mutableStateOf<Creation?>(null) }

    ResponsiveContentBox {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top 3-segment minimalist underline bar: 摘抄 | 批注 | 随笔 + trailing 新建
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CreationUnderlineTab(
                        label = bi(isTrad, "摘抄", "摘抄"),
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                    )
                    CreationUnderlineTab(
                        label = bi(isTrad, "批注", "批註"),
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                    )
                    CreationUnderlineTab(
                        label = bi(isTrad, "随笔", "隨筆"),
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                    )
                }
                TextButton(
                    onClick = { showNewChooser = true },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = bi(isTrad, "新建", "新建"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            when (selectedTab) {
                0 -> ExcerptStreamTab(
                    isTrad = isTrad,
                    items = excerpts,
                    onOpenPoem = onPoemClick,
                    onDelete = { deletingExcerpt = it },
                )

                1 -> NotesTab(
                    isTrad = isTrad,
                    items = notes,
                    onOpenPoem = onPoemClick,
                    onEditNote = { editingNote = it },
                    onDeleteNote = { deletingNote = it },
                )

                2 -> CreationsTab(
                    isTrad = isTrad,
                    filter = creationFilter,
                    onFilterChange = { creationFilter = it },
                    items = remember(creations, creationFilter) {
                        if (creationFilter == null) creations
                        else creations.filter { it.creation.kind == creationFilter }
                    },
                    onNewCreation = onNewCreation,
                    onEditCreation = onEditCreation,
                    onSharePoem = onSharePoemCreation,
                    onDeleteCreation = { deletingCreation = it },
                    onPoemClick = onPoemClick,
                    onCipaiClick = onCipaiClick,
                )
            }
        }
    }

    if (showNewChooser) {
        AlertDialog(
            onDismissRequest = { showNewChooser = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            title = {
                Text(
                    text = bi(isTrad, "新建随笔", "新建隨筆"),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable {
                                showNewChooser = false
                                onNewCreation(CreationKind.POEM)
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = bi(isTrad, "写诗", "寫詩"),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = bi(
                                    isTrad,
                                    "可选关联词牌与韵书，实时辅助平仄押韵并导出诗笺",
                                    "可選關聯詞牌與韻書，實時輔助平仄押韻並導出詩箋",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable {
                                showNewChooser = false
                                onNewCreation(CreationKind.ESSAY)
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = bi(isTrad, "小作文", "小作文"),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = bi(
                                    isTrad,
                                    "自由长文随笔，可关联库内原诗并一键回跳",
                                    "自由長文隨筆，可關聯庫內原詩並一鍵回跳",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNewChooser = false }) {
                    Text(
                        text = bi(isTrad, "取消", "取消"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }

    deletingExcerpt?.let { item ->
        DeleteConfirmDialog(
            isTrad = isTrad,
            title = bi(isTrad, "删除摘抄", "刪除摘抄"),
            message = bi(isTrad, "确认删除这条摘抄吗？", "確認刪除這條摘抄嗎？"),
            onDismiss = { deletingExcerpt = null },
            onConfirm = {
                onDeleteExcerpt(item.excerpt.id)
                deletingExcerpt = null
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
                onUpdateNoteBody(note.id, body)
                editingNote = null
            },
            onDelete = {
                onDeleteNote(note.id)
                editingNote = null
            },
        )
    }

    deletingNote?.let { note ->
        DeleteConfirmDialog(
            isTrad = isTrad,
            title = bi(isTrad, "删除批注", "刪除批註"),
            message = bi(isTrad, "确认删除这条笔记或批注吗？", "確認刪除這條筆記或批註嗎？"),
            onDismiss = { deletingNote = null },
            onConfirm = {
                onDeleteNote(note.id)
                deletingNote = null
            },
        )
    }

    deletingCreation?.let { item ->
        val label = creationKindLabel(item.kind, isTrad)
        val displayTitle = item.title.ifBlank { bi(isTrad, "无题", "無題") }
        DeleteConfirmDialog(
            isTrad = isTrad,
            title = bi(isTrad, "删除$label", "刪除$label"),
            message = bi(
                isTrad,
                "确认删除「$displayTitle」吗？",
                "確認刪除「$displayTitle」嗎？",
            ),
            onDismiss = { deletingCreation = null },
            onConfirm = {
                onDeleteCreation(item.id)
                deletingCreation = null
            },
        )
    }
}

@Composable
private fun CreationUnderlineTab(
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
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
        )
    }
}

@Composable
private fun ExcerptStreamTab(
    isTrad: Boolean,
    items: List<ExcerptItem>,
    onOpenPoem: (String) -> Unit,
    onDelete: (ExcerptItem) -> Unit,
) {
    if (items.isEmpty()) {
        EmptyState(bi(isTrad, "暂无摘抄，在阅读页选中诗句即可摘抄", "暫無摘抄，在閱讀頁選中詩句即可摘抄"))
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(items, key = { it.excerpt.id }) { item ->
            val summary = item.poemSummary
            val citation = buildList {
                if (summary != null) {
                    val title = if (isTrad) summary.titleTrad else summary.titleSimp
                    val dynasty = if (isTrad) summary.dynastyNameTrad else summary.dynastyNameSimp
                    val author = if (isTrad) summary.authorNameTrad else summary.authorNameSimp
                    add("$dynasty·$author《$title》")
                }
                add(formatDate(item.excerpt.sync.createdAt))
            }.joinToString("  ·  ")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clickable { onOpenPoem(item.excerpt.poemId) },
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outline),
                )
                Spacer(Modifier.width(14.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = item.excerpt.anchor.quotedText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = citation,
                        style = MaterialTheme.typography.bodySmall,
                        color = ShiikaThemeExtras.colors.subtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = { onDelete(item) },
                    modifier = Modifier.size(48.dp),
                ) {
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

@Composable
private fun NotesTab(
    isTrad: Boolean,
    items: List<NoteItem>,
    onOpenPoem: (String) -> Unit,
    onEditNote: (Note) -> Unit,
    onDeleteNote: (Note) -> Unit,
) {
    if (items.isEmpty()) {
        EmptyState(bi(isTrad, "暂无整首笔记或段落批注", "暫無整首筆記或段落批註"))
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(items, key = { it.note.id }) { item ->
            val note = item.note
            val summary = item.poemSummary
            val sourceLabel = if (summary != null) {
                val title = if (isTrad) summary.titleTrad else summary.titleSimp
                val dynasty = if (isTrad) summary.dynastyNameTrad else summary.dynastyNameSimp
                val author = if (isTrad) summary.authorNameTrad else summary.authorNameSimp
                "$dynasty·$author《$title》"
            } else {
                bi(isTrad, "原篇", "原篇")
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenPoem(note.poemId) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (note.noteType == NoteType.WHOLE) {
                                bi(isTrad, "整首笔记", "整首筆記")
                            } else {
                                bi(isTrad, "段落批注", "段落批註")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = sourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = formatDate(note.sync.updatedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = ShiikaThemeExtras.colors.subtle,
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
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = quoted,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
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

@Composable
private fun CreationsTab(
    isTrad: Boolean,
    filter: CreationKind?,
    onFilterChange: (CreationKind?) -> Unit,
    items: List<CreationListItem>,
    onNewCreation: (CreationKind) -> Unit,
    onEditCreation: (Creation) -> Unit,
    onSharePoem: (Creation) -> Unit,
    onDeleteCreation: (Creation) -> Unit,
    onPoemClick: (String) -> Unit,
    onCipaiClick: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterUnderlineItem(
                label = bi(isTrad, "全部", "全部"),
                selected = filter == null,
                onClick = { onFilterChange(null) },
            )
            FilterUnderlineItem(
                label = creationKindLabel(CreationKind.POEM, isTrad),
                selected = filter == CreationKind.POEM,
                onClick = { onFilterChange(CreationKind.POEM) },
            )
            FilterUnderlineItem(
                label = creationKindLabel(CreationKind.ESSAY, isTrad),
                selected = filter == CreationKind.ESSAY,
                onClick = { onFilterChange(CreationKind.ESSAY) },
            )
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )

        if (items.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = bi(isTrad, "暂无随笔作品，不妨写下一首小诗或读后感", "暫無隨筆作品，不妨寫下一首小詩或讀後感"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { onNewCreation(CreationKind.POEM) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(bi(isTrad, "写诗", "寫詩"))
                    }
                    OutlinedButton(
                        onClick = { onNewCreation(CreationKind.ESSAY) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(bi(isTrad, "小作文", "小作文"))
                    }
                }
            }
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(items, key = { it.creation.id }) { entry ->
                val item = entry.creation
                val title = item.title.ifBlank { bi(isTrad, "无题", "無題") }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditCreation(item) },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = creationKindLabel(item.kind, isTrad),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            entry.cipai?.let { cipai ->
                                val cName = if (isTrad) cipai.canonicalNameTrad else cipai.canonicalNameSimp
                                Text(
                                    text = "· $cName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.clickable { onCipaiClick(cipai.id) },
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = formatDate(item.sync.updatedAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = ShiikaThemeExtras.colors.subtle,
                            )
                        }

                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )

                        if (item.content.isNotBlank()) {
                            Text(
                                text = item.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        entry.linkedPoem?.let { poem ->
                            val pTitle = if (isTrad) poem.titleTrad else poem.titleSimp
                            val pAuthor = if (isTrad) poem.authorNameTrad else poem.authorNameSimp
                            Text(
                                text = bi(
                                    isTrad,
                                    "关联原诗：$pAuthor《$pTitle》",
                                    "關聯原詩：$pAuthor《$pTitle》",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clickable { onPoemClick(poem.id) }
                                    .padding(vertical = 2.dp),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (item.kind == CreationKind.POEM && item.content.isNotBlank()) {
                                TextButton(
                                    onClick = { onSharePoem(item) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text(
                                        text = bi(isTrad, "制笺", "製箋"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onDeleteCreation(item) },
                                modifier = Modifier.size(48.dp),
                            ) {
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
}

@Composable
private fun FilterUnderlineItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .width(12.dp)
                .height(1.5.dp)
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
        )
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
