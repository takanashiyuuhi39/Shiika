package me.yuuhi39.shiika.ui.search

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import me.yuuhi39.shiika.data.Scope
import me.yuuhi39.shiika.ui.common.PoemSummaryCard
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.scopeLabel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    isTrad: Boolean,
    onPoemClick: (String) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsState()
    val scope by viewModel.scope.collectAsState()
    val results = viewModel.results.collectAsLazyPagingItems()

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = viewModel::updateQuery,
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { viewModel.updateQuery("") }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = bi(isTrad, "清空", "清空"),
                        )
                    }
                }
            },
            placeholder = {
                Text(
                    text = bi(
                        isTrad,
                        "输入单字、词句、作者别号或作品集",
                        "輸入單字、詞句、作者別號或作品集",
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Scope.entries.forEach { entry ->
                FilterChip(
                    selected = scope == entry,
                    onClick = { viewModel.updateScope(entry) },
                    label = { Text(scopeLabel(entry, isTrad)) },
                )
            }
        }

        if (query.isBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
            ) {
                Text(
                    text = bi(isTrad, "试试检索", "試試檢索"),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                val samples = listOf(
                    "明月" to Scope.ALL,
                    "子瞻" to Scope.ALL,
                    "臥看" to Scope.CONTENT_ONLY,
                    "全宋词" to Scope.COLLECTION,
                    "秋" to Scope.TITLE_ONLY,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    samples.forEach { (word, targetScope) ->
                        AssistChip(
                            onClick = {
                                viewModel.updateScope(targetScope)
                                viewModel.updateQuery(word)
                            },
                            label = { Text(word) },
                        )
                    }
                }
            }
            return
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                results.loadState.refresh is LoadState.Loading && results.itemCount == 0 -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                results.itemCount == 0 && results.loadState.refresh is LoadState.NotLoading -> {
                    Text(
                        text = bi(isTrad, "未检索到相关诗词", "未檢索到相關詩詞"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(
                            count = results.itemCount,
                            key = results.itemKey { it.id },
                        ) { index ->
                            val item = results[index]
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
