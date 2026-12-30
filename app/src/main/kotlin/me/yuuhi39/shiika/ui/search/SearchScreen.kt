package me.yuuhi39.shiika.ui.search

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import me.yuuhi39.shiika.data.FormCategory
import me.yuuhi39.shiika.data.PoemSummary
import me.yuuhi39.shiika.data.Scope
import me.yuuhi39.shiika.ui.common.PoemSummaryCard
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.formCategoryDescription
import me.yuuhi39.shiika.ui.common.formCategoryLabel
import me.yuuhi39.shiika.ui.common.scopeLabel
import me.yuuhi39.shiika.ui.reader.MultiReferenceLookupContent
import me.yuuhi39.shiika.ui.reader.ReferenceLookupUiState
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

@Composable
fun SearchScreen(
    isTrad: Boolean,
    onPoemClick: (String) -> Unit,
    onDynastyClick: (id: String, name: String) -> Unit,
    onFormClick: (category: FormCategory, label: String) -> Unit,
    onCollectionClick: (id: String, name: String) -> Unit,
    onCipaiClick: (id: String) -> Unit,
    onAuthorClick: (id: String) -> Unit,
    onOpenPackManager: () -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsState()
    val scope by viewModel.scope.collectAsState()
    val mode by viewModel.mode.collectAsState()
    val browseState by viewModel.browseState.collectAsState()
    val referenceState by viewModel.referenceState.collectAsState()
    val results = viewModel.results.collectAsLazyPagingItems()

    SearchScreenContent(
        isTrad = isTrad,
        query = query,
        scope = scope,
        mode = mode,
        browseState = browseState,
        referenceState = referenceState,
        results = results,
        onQueryChange = viewModel::updateQuery,
        onScopeChange = viewModel::updateScope,
        onModeChange = viewModel::updateMode,
        onSelectDimension = viewModel::selectDimension,
        onFilterAuthorsByDynasty = viewModel::filterAuthorsByDynasty,
        onSelectRhymeChar = viewModel::selectRhymeChar,
        onPoemClick = onPoemClick,
        onDynastyClick = onDynastyClick,
        onFormClick = onFormClick,
        onCollectionClick = onCollectionClick,
        onCipaiClick = onCipaiClick,
        onAuthorClick = onAuthorClick,
        onOpenPackManager = onOpenPackManager,
    )
}

@Composable
internal fun SearchScreenContent(
    isTrad: Boolean,
    query: String,
    scope: Scope,
    mode: SearchMode,
    browseState: BrowseDimensionsUiState,
    referenceState: ReferenceLookupUiState?,
    results: LazyPagingItems<PoemSummary>?,
    onQueryChange: (String) -> Unit,
    onScopeChange: (Scope) -> Unit,
    onModeChange: (SearchMode) -> Unit,
    onSelectDimension: (LibraryDimension) -> Unit,
    onFilterAuthorsByDynasty: (String?) -> Unit,
    onSelectRhymeChar: (String) -> Unit,
    onPoemClick: (String) -> Unit,
    onDynastyClick: (id: String, name: String) -> Unit,
    onFormClick: (category: FormCategory, label: String) -> Unit,
    onCollectionClick: (id: String, name: String) -> Unit,
    onCipaiClick: (id: String) -> Unit,
    onAuthorClick: (id: String) -> Unit,
    onOpenPackManager: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current

    ResponsiveContentBox {
        Column(modifier = Modifier.fillMaxSize()) {
            // Fixed top tonal search bar (10dp radius, no hard border).
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .heightIn(min = 48.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 14.dp, end = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = bi(
                                    isTrad,
                                    "搜诗词、作者、词牌或查字词韵典",
                                    "搜詩詞、作者、詞牌或查字詞韻典",
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ShiikaThemeExtras.colors.subtle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = bi(isTrad, "清空", "清空"),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (query.isBlank()) {
                BrowseDimensionsContent(
                    isTrad = isTrad,
                    state = browseState,
                    onSelectDimension = { dim ->
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectDimension(dim)
                    },
                    onFilterAuthorsByDynasty = onFilterAuthorsByDynasty,
                    onDynastyClick = onDynastyClick,
                    onFormClick = onFormClick,
                    onCollectionClick = onCollectionClick,
                    onCipaiClick = onCipaiClick,
                    onAuthorClick = onAuthorClick,
                )
                return@Column
            }

            // Mode switcher: 诗词检索 | 辞典查检
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SearchUnderlineTab(
                    label = bi(isTrad, "诗词检索", "詩詞檢索"),
                    selected = mode == SearchMode.POEMS,
                    onClick = { onModeChange(SearchMode.POEMS) },
                )
                SearchUnderlineTab(
                    label = bi(isTrad, "辞典查检", "辭典查檢"),
                    selected = mode == SearchMode.REFERENCE,
                    onClick = { onModeChange(SearchMode.REFERENCE) },
                )
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            if (mode == SearchMode.REFERENCE) {
                val activeRef = referenceState ?: ReferenceLookupUiState(query = query.trim(), loading = true)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    MultiReferenceLookupContent(
                        state = activeRef,
                        isTrad = isTrad,
                        onSelectRhymeChar = onSelectRhymeChar,
                        onAuthorClick = onAuthorClick,
                        onCipaiClick = onCipaiClick,
                        onOpenPackManager = onOpenPackManager,
                    )
                }
                return@Column
            }

            // Poem search scope tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Scope.entries.forEach { entry ->
                    SearchUnderlineTab(
                        label = scopeLabel(entry, isTrad),
                        selected = scope == entry,
                        onClick = { onScopeChange(entry) },
                    )
                }
            }
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            val matchedAuthors = referenceState?.reference?.authors.orEmpty()
            val matchedCipai = referenceState?.reference?.cipai.orEmpty()
            val hasQuickEntities = matchedAuthors.isNotEmpty() || matchedCipai.isNotEmpty()
            val poemCount = results?.itemCount ?: 0
            val refreshState = results?.loadState?.refresh

            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    refreshState is LoadState.Loading && poemCount == 0 && !hasQuickEntities -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            strokeWidth = 2.dp,
                        )
                    }

                    else -> {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            // One-tap shortcut to multi-reference dictionary lookup.
                            item(key = "ref_shortcut") {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { onModeChange(SearchMode.REFERENCE) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = bi(
                                                isTrad,
                                                "查检「${query.trim()}」的字词、成语、古注与韵典",
                                                "查檢「${query.trim()}」的字詞、成語、古註與韻典",
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            if (matchedAuthors.isNotEmpty()) {
                                items(matchedAuthors.take(3), key = { "author_${it.author.id}" }) { detail ->
                                    val name = if (isTrad) detail.author.nameTrad else detail.author.nameSimp
                                    val dyn = detail.author.dynastySpan
                                        ?: if (isTrad) detail.primaryDynasty.nameTrad else detail.primaryDynasty.nameSimp
                                    DimensionRowCard(
                                        title = name,
                                        subtitle = bi(isTrad, "作者 · $dyn", "作者 · $dyn"),
                                        countText = "${detail.poemCount} 首",
                                        onClick = { onAuthorClick(detail.author.id) },
                                    )
                                }
                            }

                            if (matchedCipai.isNotEmpty()) {
                                items(matchedCipai.take(3), key = { "cipai_${it.cipai.id}" }) { match ->
                                    val name = if (isTrad) match.cipai.canonicalNameTrad else match.cipai.canonicalNameSimp
                                    DimensionRowCard(
                                        title = name,
                                        subtitle = bi(isTrad, "词牌 · 查看词谱与作品", "詞牌 · 查看詞譜與作品"),
                                        countText = bi(isTrad, "${match.variantCount} 谱", "${match.variantCount} 譜"),
                                        onClick = { onCipaiClick(match.cipai.id) },
                                    )
                                }
                            }

                            if (results != null) {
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

                            if (poemCount == 0 && refreshState is LoadState.NotLoading) {
                                item(key = "empty_poems") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 36.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = bi(isTrad, "未检索到相关诗词", "未檢索到相關詩詞"),
                                            style = MaterialTheme.typography.bodyMedium,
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
    }
}

@Composable
private fun BrowseDimensionsContent(
    isTrad: Boolean,
    state: BrowseDimensionsUiState,
    onSelectDimension: (LibraryDimension) -> Unit,
    onFilterAuthorsByDynasty: (String?) -> Unit,
    onDynastyClick: (id: String, name: String) -> Unit,
    onFormClick: (category: FormCategory, label: String) -> Unit,
    onCollectionClick: (id: String, name: String) -> Unit,
    onCipaiClick: (id: String) -> Unit,
    onAuthorClick: (id: String) -> Unit,
) {
    val roots = remember(state.dynasties) { state.dynasties.filter { it.parentId == null } }
    val childrenByParent = remember(state.dynasties) {
        state.dynasties.filter { it.parentId != null }.groupBy { it.parentId }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "book_spines") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LibraryDimension.entries.forEach { dim ->
                    val label = when (dim) {
                        LibraryDimension.DYNASTY -> bi(isTrad, "朝代", "朝代")
                        LibraryDimension.FORM -> bi(isTrad, "体裁", "體裁")
                        LibraryDimension.COLLECTION -> bi(isTrad, "总集", "總集")
                        LibraryDimension.CIPAI -> bi(isTrad, "词牌", "詞牌")
                        LibraryDimension.AUTHOR -> bi(isTrad, "作者", "作者")
                    }
                    VerticalBookSpine(
                        label = label,
                        selected = state.selectedDimension == dim,
                        onClick = { onSelectDimension(dim) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (state.loading) {
            item(key = "loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                }
            }
            return@LazyColumn
        }

        when (state.selectedDimension) {
            LibraryDimension.DYNASTY -> {
                roots.forEach { dynasty ->
                    val name = if (isTrad) dynasty.nameTrad else dynasty.nameSimp
                    val children = childrenByParent[dynasty.id].orEmpty()
                    item(key = "dyn_${dynasty.id}") {
                        DimensionRowCard(
                            title = name,
                            subtitle = if (children.isNotEmpty()) {
                                bi(isTrad, "含全部子朝代作品", "含全部子朝代作品")
                            } else null,
                            countText = "${dynasty.poemCount} 首",
                            onClick = { onDynastyClick(dynasty.id, name) },
                        )
                    }
                    if (children.isNotEmpty()) {
                        items(children, key = { "dyn_${it.id}" }) { child ->
                            val childName = if (isTrad) child.nameTrad else child.nameSimp
                            DimensionRowCard(
                                title = childName,
                                subtitle = null,
                                countText = "${child.poemCount} 首",
                                indented = true,
                                onClick = { onDynastyClick(child.id, childName) },
                            )
                        }
                    }
                }
            }

            LibraryDimension.FORM -> {
                items(state.formCategories, key = { it.formCategory.name }) { entry ->
                    val label = formCategoryLabel(entry.formCategory, isTrad)
                    DimensionRowCard(
                        title = label,
                        subtitle = formCategoryDescription(entry.formCategory, isTrad),
                        countText = "${entry.poemCount} 首",
                        onClick = { onFormClick(entry.formCategory, label) },
                    )
                }
            }

            LibraryDimension.COLLECTION -> {
                items(state.collections, key = { it.id }) { col ->
                    val name = if (isTrad) col.nameTrad else col.nameSimp
                    val sub = listOfNotNull(col.dynastyHint, col.description)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                        .ifBlank { null }
                    DimensionRowCard(
                        title = name,
                        subtitle = sub,
                        countText = "${col.poemCount} 首",
                        onClick = { onCollectionClick(col.id, name) },
                    )
                }
            }

            LibraryDimension.CIPAI -> {
                items(state.cipaiList, key = { it.id }) { cipai ->
                    val name = if (isTrad) cipai.canonicalNameTrad else cipai.canonicalNameSimp
                    val aliasText = cipai.aliases.takeIf { it.isNotEmpty() }?.joinToString(" / ") {
                        if (isTrad) it.aliasTrad else it.aliasSimp
                    }
                    DimensionRowCard(
                        title = name,
                        subtitle = aliasText?.let { bi(isTrad, "别名：$it", "別名：$it") },
                        countText = "${cipai.poemCount} 首",
                        onClick = { onCipaiClick(cipai.id) },
                    )
                }
            }

            LibraryDimension.AUTHOR -> {
                item(key = "author_dynasty_tabs") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DynastyUnderlineTab(
                                label = bi(isTrad, "全部", "全部"),
                                selected = state.selectedAuthorDynastyId == null,
                                onClick = { onFilterAuthorsByDynasty(null) },
                            )
                            roots.forEach { dyn ->
                                val dynName = if (isTrad) dyn.nameTrad else dyn.nameSimp
                                DynastyUnderlineTab(
                                    label = dynName,
                                    selected = state.selectedAuthorDynastyId == dyn.id,
                                    onClick = { onFilterAuthorsByDynasty(dyn.id) },
                                )
                            }
                        }
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
                items(state.authors, key = { it.id }) { author ->
                    val name = if (isTrad) author.nameTrad else author.nameSimp
                    val dyn = author.dynastySpan
                        ?: if (isTrad) author.primaryDynastyNameTrad else author.primaryDynastyNameSimp
                    DimensionRowCard(
                        title = name,
                        subtitle = dyn,
                        countText = "${author.poemCount} 首",
                        onClick = { onAuthorClick(author.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun VerticalBookSpine(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val bgColor = if (selected) {
        ShiikaThemeExtras.colors.accentSoft
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val textColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .height(80.dp)
            .background(color = bgColor, shape = RoundedCornerShape(4.dp))
            .border(width = 0.75.dp, color = borderColor, shape = RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            label.forEach { ch ->
                Text(
                    text = ch.toString(),
                    fontFamily = ShiikaThemeExtras.wenKai,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = textColor,
                )
            }
        }
    }
}

@Composable
private fun SearchUnderlineTab(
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
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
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
private fun DynastyUnderlineTab(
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
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(14.dp)
                .height(1.5.dp)
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent),
        )
    }
}

@Composable
private fun DimensionRowCard(
    title: String,
    subtitle: String?,
    countText: String,
    indented: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (indented) 22.dp else 0.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (indented) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        },
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = if (indented) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = countText,
                style = MaterialTheme.typography.labelMedium,
                color = ShiikaThemeExtras.colors.subtle,
            )
        }
    }
}
