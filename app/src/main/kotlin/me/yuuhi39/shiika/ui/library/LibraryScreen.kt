package me.yuuhi39.shiika.ui.library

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import me.yuuhi39.shiika.data.FormCategory
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.formCategoryDescription
import me.yuuhi39.shiika.ui.common.formCategoryLabel
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

@Composable
fun LibraryScreen(
    isTrad: Boolean,
    onDynastyClick: (id: String, name: String) -> Unit,
    onFormClick: (category: FormCategory, label: String) -> Unit,
    onCipaiClick: (id: String) -> Unit,
    onCollectionClick: (id: String, name: String) -> Unit,
    onAuthorClick: (id: String) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val haptics = LocalHapticFeedback.current

    ResponsiveContentBox {
        Column(modifier = Modifier.fillMaxSize()) {
            // DESIGN.md §5.1 / §5.2: 5 equal-width vertical book-spine index cells (4dp radius, 0.75dp border).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LibraryDimension.entries.forEach { dim ->
                    val label = when (dim) {
                        LibraryDimension.DYNASTY -> bi(isTrad, "朝代", "朝代")
                        LibraryDimension.FORM -> bi(isTrad, "体裁", "體裁")
                        LibraryDimension.CIPAI -> bi(isTrad, "词牌", "詞牌")
                        LibraryDimension.COLLECTION -> bi(isTrad, "作品集", "作品集")
                        LibraryDimension.AUTHOR -> bi(isTrad, "作者", "作者")
                    }
                    VerticalBookSpine(
                        label = label,
                        selected = state.selectedDimension == dim,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectDimension(dim)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (state.loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.dp)
                }
                return@Column
            }

            when (state.selectedDimension) {
                LibraryDimension.DYNASTY -> {
                    val roots = remember(state.dynasties) { state.dynasties.filter { it.parentId == null } }
                    val childrenByParent = remember(state.dynasties) {
                        state.dynasties.filter { it.parentId != null }.groupBy { it.parentId }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        roots.forEach { dynasty ->
                            val name = if (isTrad) dynasty.nameTrad else dynasty.nameSimp
                            val children = childrenByParent[dynasty.id].orEmpty()
                            item(key = "dyn_${dynasty.id}") {
                                DimensionRowCard(
                                    title = name,
                                    subtitle = if (children.isNotEmpty()) {
                                        bi(isTrad, "含全部子朝代作品", "含全部子朝代作品")
                                    } else null,
                                    countText = bi(isTrad, "${dynasty.poemCount} 首", "${dynasty.poemCount} 首"),
                                    onClick = { onDynastyClick(dynasty.id, name) },
                                )
                            }
                            if (children.isNotEmpty()) {
                                items(children, key = { "dyn_${it.id}" }) { child ->
                                    val childName = if (isTrad) child.nameTrad else child.nameSimp
                                    DimensionRowCard(
                                        title = childName,
                                        subtitle = null,
                                        countText = bi(isTrad, "${child.poemCount} 首", "${child.poemCount} 首"),
                                        indented = true,
                                        onClick = { onDynastyClick(child.id, childName) },
                                    )
                                }
                            }
                        }
                    }
                }

                LibraryDimension.FORM -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.formCategories, key = { it.formCategory.name }) { entry ->
                            val label = formCategoryLabel(entry.formCategory, isTrad)
                            DimensionRowCard(
                                title = label,
                                subtitle = formCategoryDescription(entry.formCategory, isTrad),
                                countText = bi(isTrad, "${entry.poemCount} 首", "${entry.poemCount} 首"),
                                onClick = { onFormClick(entry.formCategory, label) },
                            )
                        }
                    }
                }

                LibraryDimension.CIPAI -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.cipaiList, key = { it.id }) { cipai ->
                            val name = if (isTrad) cipai.canonicalNameTrad else cipai.canonicalNameSimp
                            val aliasText = cipai.aliases.takeIf { it.isNotEmpty() }?.joinToString(" / ") {
                                if (isTrad) it.aliasTrad else it.aliasSimp
                            }
                            DimensionRowCard(
                                title = name,
                                subtitle = aliasText?.let { bi(isTrad, "别名：$it", "別名：$it") },
                                countText = bi(isTrad, "${cipai.poemCount} 首", "${cipai.poemCount} 首"),
                                onClick = { onCipaiClick(cipai.id) },
                            )
                        }
                    }
                }

                LibraryDimension.COLLECTION -> {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(state.collections, key = { it.id }) { col ->
                            val name = if (isTrad) col.nameTrad else col.nameSimp
                            val sub = listOfNotNull(col.dynastyHint, col.description)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                                .ifBlank { null }
                            DimensionRowCard(
                                title = name,
                                subtitle = sub,
                                countText = bi(isTrad, "${col.poemCount} 首", "${col.poemCount} 首"),
                                onClick = { onCollectionClick(col.id, name) },
                            )
                        }
                    }
                }

                LibraryDimension.AUTHOR -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DynastyUnderlineTab(
                                label = bi(isTrad, "全部", "全部"),
                                selected = state.selectedAuthorDynastyId == null,
                                onClick = { viewModel.filterAuthorsByDynasty(null) },
                            )
                            state.dynasties.filter { it.parentId == null }.forEach { dyn ->
                                val dynName = if (isTrad) dyn.nameTrad else dyn.nameSimp
                                DynastyUnderlineTab(
                                    label = dynName,
                                    selected = state.selectedAuthorDynastyId == dyn.id,
                                    onClick = { viewModel.filterAuthorsByDynasty(dyn.id) },
                                )
                            }
                        }
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(state.authors, key = { it.id }) { author ->
                                val name = if (isTrad) author.nameTrad else author.nameSimp
                                val dyn = author.dynastySpan
                                    ?: if (isTrad) author.primaryDynastyNameTrad else author.primaryDynastyNameSimp
                                DimensionRowCard(
                                    title = name,
                                    subtitle = dyn,
                                    countText = bi(isTrad, "${author.poemCount} 首", "${author.poemCount} 首"),
                                    onClick = { onAuthorClick(author.id) },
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
