package me.yuuhi39.shiika.ui.collection

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.folderDisplayName
import me.yuuhi39.shiika.ui.common.folderTypeLabel
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderDetailScreen(
    isTrad: Boolean,
    onBack: () -> Unit,
    onPoemClick: (String) -> Unit,
    onAuthorClick: (String) -> Unit,
    viewModel: FolderDetailViewModel = hiltViewModel(),
) {
    val folder by viewModel.folder.collectAsState()
    val entries by viewModel.entries.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = folder?.let { folderDisplayName(it, isTrad) } ?: bi(isTrad, "收藏夹", "收藏夾"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        folder?.let {
                            Text(
                                text = "${folderTypeLabel(it.targetType, isTrad)} · ${bi(isTrad, "${entries.size} 项", "${entries.size} 項")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = bi(isTrad, "返回", "返回"),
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
        if (entries.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = bi(isTrad, "此收藏夹尚无收录内容", "此收藏夾尚無收錄內容"),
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
                items(entries, key = { it.bookmark.id }) { item ->
                    when (item) {
                        is FolderBookmarkEntry.PoemItem -> {
                            val summary = item.summary
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = summary != null) {
                                        onPoemClick(summary?.id ?: item.bookmark.targetId)
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = if (summary != null) {
                                                if (isTrad) summary.titleTrad else summary.titleSimp
                                            } else bi(isTrad, "未知诗文", "未知詩文"),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (summary != null) {
                                            val dynasty = if (isTrad) summary.dynastyNameTrad else summary.dynastyNameSimp
                                            val author = if (isTrad) summary.authorNameTrad else summary.authorNameSimp
                                            val firstLine = if (isTrad) summary.firstLineTrad else summary.firstLineSimp
                                            Text(
                                                text = "$dynasty · $author",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            if (firstLine.isNotBlank()) {
                                                Text(
                                                    text = firstLine,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    TextButton(onClick = { viewModel.removeBookmark(item.bookmark.id) }) {
                                        Text(
                                            text = bi(isTrad, "取消收藏", "取消收藏"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    }
                                }
                            }
                        }

                        is FolderBookmarkEntry.AuthorItem -> {
                            val summary = item.summary
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = summary != null) {
                                        onAuthorClick(summary?.id ?: item.bookmark.targetId)
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = if (summary != null) {
                                                if (isTrad) summary.nameTrad else summary.nameSimp
                                            } else bi(isTrad, "未知作者", "未知作者"),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (summary != null) {
                                            val dynasty = if (isTrad) summary.primaryDynastyNameTrad else summary.primaryDynastyNameSimp
                                            Text(
                                                text = "$dynasty · ${bi(isTrad, "${summary.poemCount} 篇", "${summary.poemCount} 篇")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    TextButton(onClick = { viewModel.removeBookmark(item.bookmark.id) }) {
                                        Text(
                                            text = bi(isTrad, "取消收藏", "取消收藏"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.labelMedium,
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
}
