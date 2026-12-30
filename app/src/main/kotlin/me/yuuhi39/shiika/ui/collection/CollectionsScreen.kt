package me.yuuhi39.shiika.ui.collection

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import me.yuuhi39.shiika.data.Folder
import me.yuuhi39.shiika.data.FolderType
import me.yuuhi39.shiika.data.FolderWithCount
import me.yuuhi39.shiika.data.isDefaultFolderId
import me.yuuhi39.shiika.ui.common.CreateFolderDialog
import me.yuuhi39.shiika.ui.common.DeleteConfirmDialog
import me.yuuhi39.shiika.ui.common.RenameFolderDialog
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.folderDisplayName
import me.yuuhi39.shiika.ui.common.folderTypeLabel
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

@Composable
fun CollectionsScreen(
    isTrad: Boolean,
    onBack: () -> Unit,
    onFolderClick: (folderId: String) -> Unit,
    viewModel: CollectionsViewModel = hiltViewModel(),
) {
    val folders by viewModel.folders.collectAsState()
    CollectionsScreenContent(
        isTrad = isTrad,
        folders = folders,
        onBack = onBack,
        onFolderClick = onFolderClick,
        onCreateFolder = viewModel::createFolder,
        onRenameFolder = viewModel::renameFolder,
        onDeleteFolder = viewModel::deleteFolder,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CollectionsScreenContent(
    isTrad: Boolean,
    folders: List<FolderWithCount>,
    onBack: () -> Unit,
    onFolderClick: (folderId: String) -> Unit,
    onCreateFolder: (name: String, type: FolderType) -> Unit,
    onRenameFolder: (id: String, name: String) -> Unit,
    onDeleteFolder: (id: String) -> Unit,
) {
    var showCreateFolder by remember { mutableStateOf(false) }
    var renamingFolder by remember { mutableStateOf<Folder?>(null) }
    var deletingFolder by remember { mutableStateOf<FolderWithCount?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = bi(isTrad, "我的收藏", "我的收藏"),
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
                    TextButton(
                        onClick = { showCreateFolder = true },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(bi(isTrad, "新建", "新建"))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        ResponsiveContentBox(modifier = Modifier.padding(padding)) {
            if (folders.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = bi(isTrad, "暂无收藏夹，点击右上角新建", "暫無收藏夾，點擊右上角新建"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(folders, key = { it.folder.id }) { entry ->
                        val isDefault = isDefaultFolderId(entry.folder.id)
                        var menuExpanded by remember { mutableStateOf(false) }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onFolderClick(entry.folder.id) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = folderDisplayName(entry.folder, isTrad),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (isDefault) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                            ) {
                                                Text(
                                                    text = bi(isTrad, "默认", "預設"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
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
                                                renamingFolder = entry.folder
                                            },
                                        )
                                        if (!isDefault) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = bi(isTrad, "删除", "刪除"),
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    deletingFolder = entry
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
        }
    }

    if (showCreateFolder) {
        CreateFolderDialog(
            isTrad = isTrad,
            allowedTypes = FolderType.entries,
            defaultType = FolderType.MIXED,
            onDismiss = { showCreateFolder = false },
            onConfirm = { name, type ->
                onCreateFolder(name, type)
                showCreateFolder = false
            },
        )
    }

    renamingFolder?.let { folder ->
        RenameFolderDialog(
            isTrad = isTrad,
            initialName = folderDisplayName(folder, isTrad),
            onDismiss = { renamingFolder = null },
            onConfirm = { newName ->
                onRenameFolder(folder.id, newName)
                renamingFolder = null
            },
        )
    }

    deletingFolder?.let { entry ->
        if (isDefaultFolderId(entry.folder.id)) {
            deletingFolder = null
        } else {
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
                    onDeleteFolder(entry.folder.id)
                    deletingFolder = null
                },
            )
        }
    }
}
