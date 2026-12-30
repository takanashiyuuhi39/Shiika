package me.yuuhi39.shiika.ui.author

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.BookmarkType
import me.yuuhi39.shiika.data.WikiSource
import me.yuuhi39.shiika.ui.common.BookmarkFolderSheet
import me.yuuhi39.shiika.ui.common.PoemSummaryCard
import me.yuuhi39.shiika.ui.common.aliasTypeLabel
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.formatYearRange
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AuthorDetailScreen(
    isTrad: Boolean,
    onBack: () -> Unit,
    onPoemClick: (String) -> Unit,
    viewModel: AuthorDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val authorBookmarks by viewModel.authorBookmarks.collectAsState()
    val onlineWikiConsent by viewModel.onlineWikiConsent.collectAsState()
    val works = viewModel.works.collectAsLazyPagingItems()
    val detail = state.detail

    var showBookmarkSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val isBookmarked = authorBookmarks.isNotEmpty()
    val bookmarkedFolderIds = remember(authorBookmarks) {
        authorBookmarks.mapTo(HashSet()) { it.folderId }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (detail != null) {
                            if (isTrad) detail.author.nameTrad else detail.author.nameSimp
                        } else {
                            bi(isTrad, "作者详情", "作者詳情")
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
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
                    if (detail != null) {
                        TextButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (isBookmarked) {
                                    showBookmarkSheet = true
                                } else {
                                    viewModel.quickBookmarkToDefault {
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            val result = snackbarHostState.showSnackbar(
                                                message = bi(isTrad, "已放入默认收藏夹", "已放入預設收藏夾"),
                                                actionLabel = bi(isTrad, "修改", "修改"),
                                                duration = SnackbarDuration.Long,
                                            )
                                            if (result == SnackbarResult.ActionPerformed) {
                                                showBookmarkSheet = true
                                            }
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = if (isBookmarked) {
                                    bi(isTrad, "已藏", "已藏")
                                } else {
                                    bi(isTrad, "收藏", "收藏")
                                },
                                color = if (isBookmarked) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = if (isBookmarked) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        when {
            state.loading -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            state.notFound || detail == null -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(bi(isTrad, "未找到该作者", "未找到該作者"))
                }
            }

            else -> {
                val author = detail.author
                val name = if (isTrad) author.nameTrad else author.nameSimp
                val primaryDynasty = if (isTrad) detail.primaryDynasty.nameTrad else detail.primaryDynasty.nameSimp
                val yearRange = formatYearRange(author.birthYear, author.deathYear)

                ResponsiveContentBox(modifier = Modifier.padding(padding)) {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "header") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                val metaParts = buildList {
                                    add(primaryDynasty)
                                    author.dynastySpan?.takeIf { it.isNotBlank() && it != primaryDynasty }
                                        ?.let { add(it) }
                                    yearRange?.let { add(it) }
                                }
                                Text(
                                    text = metaParts.joinToString(" · "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (!author.courtesyName.isNullOrBlank()) {
                                    Text(
                                        text = bi(isTrad, "字：${author.courtesyName}", "字：${author.courtesyName}"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (detail.aliases.isNotEmpty()) {
                                    Spacer(Modifier.height(2.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        detail.aliases.forEach { alias ->
                                            val aliasName = if (isTrad) alias.aliasTrad else alias.aliasSimp
                                            val aliasType = aliasTypeLabel(alias.aliasType, isTrad)
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                            ) {
                                                Text(
                                                    text = "$aliasType · $aliasName",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                if (!author.localBio.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = author.localBio!!,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    val wiki = state.wikiCache
                    when {
                        wiki != null -> {
                            item(key = "wiki_cache") {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = wiki.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val sourceLabel = when (wiki.source) {
                                                WikiSource.WIKIPEDIA -> bi(isTrad, "维基百科 · 本地缓存", "維基百科 · 本地緩存")
                                                WikiSource.WIKISOURCE -> bi(isTrad, "维基文库 · 本地缓存", "維基文庫 · 本地緩存")
                                            }
                                            Text(
                                                text = sourceLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = wiki.summary,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }

                        state.wikiLoading -> {
                            item(key = "wiki_loading") {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 1.5.dp,
                                        )
                                        Text(
                                            text = bi(isTrad, "正在获取维基百科简介", "正在獲取維基百科簡介"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        !onlineWikiConsent -> {
                            item(key = "wiki_consent") {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = bi(
                                                isTrad,
                                                "当前处于纯离线模式，未开启按需维基百科简介。",
                                                "當前處於純離線模式，未開啟按需維基百科簡介。",
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        OutlinedButton(
                                            onClick = viewModel::enableOnlineWikiAndFetch,
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text(
                                                text = bi(isTrad, "开启按需维基百科简介", "開啟按需維基百科簡介"),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                style = MaterialTheme.typography.labelLarge,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // When onlineWikiConsent == true and wiki == null, silently degrade to local bio only.
                    }

                    item(key = "works_heading") {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = bi(
                                isTrad,
                                "收录作品（${detail.poemCount}）",
                                "收錄作品（${detail.poemCount}）",
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    items(
                        count = works.itemCount,
                        key = works.itemKey { it.id },
                    ) { index ->
                        val item = works[index]
                        if (item != null) {
                            PoemSummaryCard(
                                summary = item,
                                isTrad = isTrad,
                                onClick = { onPoemClick(item.id) },
                            )
                        }
                    }
                }
                }
            }
        }
    }

    if (showBookmarkSheet) {
        BookmarkFolderSheet(
            isTrad = isTrad,
            targetType = BookmarkType.AUTHOR,
            folders = folders,
            bookmarkedFolderIds = bookmarkedFolderIds,
            onDismiss = { showBookmarkSheet = false },
            onToggleFolder = viewModel::toggleBookmark,
            onCreateFolder = viewModel::createFolder,
        )
    }
}
