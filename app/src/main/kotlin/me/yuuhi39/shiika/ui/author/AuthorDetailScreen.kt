package me.yuuhi39.shiika.ui.author

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import me.yuuhi39.shiika.ui.common.PoemSummaryCard
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.formatYearRange

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AuthorDetailScreen(
    isTrad: Boolean,
    onBack: () -> Unit,
    onPoemClick: (String) -> Unit,
    viewModel: AuthorDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val works = viewModel.works.collectAsLazyPagingItems()
    val detail = state.detail

    Scaffold(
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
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

                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                ) {
                    item(key = "header") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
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
                                    color = MaterialTheme.colorScheme.primary,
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
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                            ) {
                                                Text(
                                                    text = "${alias.aliasType} · $aliasName",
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
