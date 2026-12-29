package me.yuuhi39.shiika.ui.browse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import me.yuuhi39.shiika.ui.common.PoemSummaryCard
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowseScreen(
    isTrad: Boolean,
    onBack: () -> Unit,
    onPoemClick: (String) -> Unit,
    viewModel: BrowseViewModel = hiltViewModel(),
) {
    val poems = viewModel.poems.collectAsLazyPagingItems()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = viewModel.title.ifBlank { bi(isTrad, "诗词列表", "詩詞列表") },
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
        ResponsiveContentBox(modifier = Modifier.padding(padding)) {
            when {
                poems.loadState.refresh is LoadState.Loading && poems.itemCount == 0 -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                poems.itemCount == 0 && poems.loadState.refresh is LoadState.NotLoading -> {
                    Text(
                        text = bi(isTrad, "暂无符合条件的诗词", "暫無符合條件的詩詞"),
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
                            count = poems.itemCount,
                            key = poems.itemKey { it.id },
                        ) { index ->
                            val item = poems[index]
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
