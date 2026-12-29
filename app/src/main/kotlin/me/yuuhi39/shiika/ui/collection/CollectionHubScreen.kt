package me.yuuhi39.shiika.ui.collection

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
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import me.yuuhi39.shiika.data.Folder
import me.yuuhi39.shiika.data.FolderType
import me.yuuhi39.shiika.data.FolderWithCount
import me.yuuhi39.shiika.data.Note
import me.yuuhi39.shiika.data.NoteType
import me.yuuhi39.shiika.ui.common.CreateFolderDialog
import me.yuuhi39.shiika.ui.common.DeleteConfirmDialog
import me.yuuhi39.shiika.ui.common.NoteEditorDialog
import me.yuuhi39.shiika.ui.common.RenameFolderDialog
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.folderTypeLabel
import me.yuuhi39.shiika.ui.common.formatDate
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

@Composable
fun CollectionHubScreen(
    isTrad: Boolean,
    onPoemClick: (String) -> Unit,
    onFolderClick: (folderId: String) -> Unit,
    viewModel: CollectionHubViewModel = hiltViewModel(),
) {
    val folders by viewModel.folders.collectAsState()
    val excerpts by viewModel.excerpts.collectAsState()
    val notes by viewModel.notes.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var renamingFolder by remember { mutableStateOf<Folder?>(null) }
    var deletingFolder by remember { mutableStateOf<FolderWithCount?>(null) }
    var deletingExcerpt by remember { mutableStateOf<ExcerptItem?>(null) }
    var editingNote by remember { mutableStateOf<Note?>(null) }
    var deletingNote by remember { mutableStateOf<Note?>(null) }

    ResponsiveContentBox {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UnderlineTab(
                label = bi(isTrad, "摘抄", "摘抄"),
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
            )
            UnderlineTab(
                label = bi(isTrad, "收藏夹", "收藏夾"),
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
            )
            UnderlineTab(
                label = bi(isTrad, "批注", "批註"),
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
            )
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

            1 -> FoldersTab(
                isTrad = isTrad,
                folders = folders,
                onCreateClick = { showCreateFolder = true },
                onFolderClick = { onFolderClick(it.folder.id) },
                onRenameClick = { renamingFolder = it.folder },
                onDeleteClick = { deletingFolder = it },
            )

            2 -> NotesTab(
                isTrad = isTrad,
                items = notes,
                onOpenPoem = onPoemClick,
                onEditNote = { editingNote = it },
                onDeleteNote = { deletingNote = it },
            )
        }
    }
    }

    if (showCreateFolder) {
        CreateFolderDialog(
            isTrad = isTrad,
            allowedTypes = FolderType.entries,
            defaultType = FolderType.MIXED,
            onDismiss = { showCreateFolder = false },
            onConfirm = { name, type ->
                viewModel.createFolder(name, type)
                showCreateFolder = false
            },
        )
    }

    renamingFolder?.let { folder ->
        RenameFolderDialog(
            isTrad = isTrad,
            initialName = folder.name,
            onDismiss = { renamingFolder = null },
            onConfirm = { newName ->
                viewModel.renameFolder(folder.id, newName)
                renamingFolder = null
            },
        )
    }

    deletingFolder?.let { entry ->
        DeleteConfirmDialog(
            isTrad = isTrad,
            title = bi(isTrad, "删除收藏夹", "刪除收藏夾"),
            message = bi(
                isTrad,
                "确认删除「${entry.folder.name}」？夹内的 ${entry.itemCount} 条收藏记录也将一并移除。",
                "確認刪除「${entry.folder.name}」？夾內的 ${entry.itemCount} 條收藏記錄也將一併移除。",
            ),
            onDismiss = { deletingFolder = null },
            onConfirm = {
                viewModel.deleteFolder(entry.folder.id)
                deletingFolder = null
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
                viewModel.deleteExcerpt(item.excerpt.id)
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
                viewModel.updateNoteBody(note.id, body)
                editingNote = null
            },
            onDelete = {
                viewModel.deleteNote(note.id)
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
                viewModel.deleteNote(note.id)
                deletingNote = null
            },
        )
    }
}

@Composable
private fun UnderlineTab(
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
private fun FoldersTab(
    isTrad: Boolean,
    folders: List<FolderWithCount>,
    onCreateClick: () -> Unit,
    onFolderClick: (FolderWithCount) -> Unit,
    onRenameClick: (FolderWithCount) -> Unit,
    onDeleteClick: (FolderWithCount) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "create_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = bi(isTrad, "全部收藏夹", "全部收藏夾"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onCreateClick,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(bi(isTrad, "新建收藏夹", "新建收藏夾"))
                }
            }
        }

        if (folders.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    message = bi(isTrad, "暂无收藏夹，点击右上角新建", "暫無收藏夾，點擊右上角新建"),
                    modifier = Modifier.padding(top = 48.dp),
                )
            }
        } else {
            items(folders, key = { it.folder.id }) { entry ->
                var menuExpanded by remember { mutableStateOf(false) }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onFolderClick(entry) },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.folder.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = folderTypeLabel(entry.folder.targetType, isTrad),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = bi(isTrad, "${entry.itemCount} 项", "${entry.itemCount} 項"),
                            style = MaterialTheme.typography.bodySmall,
                            color = ShiikaThemeExtras.colors.subtle,
                        )
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = bi(isTrad, "更多操作", "更多操作"),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(bi(isTrad, "重命名", "重命名")) },
                                    onClick = {
                                        menuExpanded = false
                                        onRenameClick(entry)
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = bi(isTrad, "删除", "刪除"),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDeleteClick(entry)
                                    },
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
private fun EmptyState(
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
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
