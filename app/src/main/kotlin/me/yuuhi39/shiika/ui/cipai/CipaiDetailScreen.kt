package me.yuuhi39.shiika.ui.cipai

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import me.yuuhi39.shiika.ui.common.PoemSummaryCard
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.patternSourceLabel
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CipaiDetailScreen(
    isTrad: Boolean,
    onBack: () -> Unit,
    onPoemClick: (String) -> Unit,
    viewModel: CipaiDetailViewModel = hiltViewModel(),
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
                            if (isTrad) detail.cipai.canonicalNameTrad else detail.cipai.canonicalNameSimp
                        } else {
                            bi(isTrad, "词牌详情", "詞牌詳情")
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
                    Text(bi(isTrad, "未找到该词牌", "未找到該詞牌"))
                }
            }

            else -> {
                val cipai = detail.cipai
                val name = if (isTrad) cipai.canonicalNameTrad else cipai.canonicalNameSimp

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
                                if (detail.aliases.isNotEmpty()) {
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
                                                    text = bi(isTrad, "别名：$aliasName", "別名：$aliasName"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                if (!cipai.origin.isNullOrBlank()) {
                                    Text(
                                        text = bi(isTrad, "源流：${cipai.origin}", "源流：${cipai.origin}"),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                if (!cipai.notes.isNullOrBlank()) {
                                    Text(
                                        text = cipai.notes!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    if (detail.patterns.isNotEmpty()) {
                        item(key = "patterns_heading") {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = bi(
                                    isTrad,
                                    "词谱变体（${detail.patterns.size}）",
                                    "詞譜變體（${detail.patterns.size}）",
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        items(detail.patterns, key = { "pat_${it.id}" }) { pattern ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                        ) {
                                            Text(
                                                text = patternSourceLabel(pattern.source, isTrad),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                        Text(
                                            text = pattern.variantName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            text = "${pattern.charCount} 字",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ShiikaThemeExtras.colors.subtle,
                                        )
                                    }
                                    if (!pattern.exampleAuthor.isNullOrBlank()) {
                                        Text(
                                            text = bi(
                                                isTrad,
                                                "例词作者：${pattern.exampleAuthor}",
                                                "例詞作者：${pattern.exampleAuthor}",
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = pattern.patternText,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = FontFamily.Monospace,
                                        ),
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
}
