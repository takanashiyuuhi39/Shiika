package me.yuuhi39.shiika.ui.cipai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import me.yuuhi39.shiika.data.CipaiPattern
import me.yuuhi39.shiika.data.PatternSource
import me.yuuhi39.shiika.prosody.CipaiClause
import me.yuuhi39.shiika.prosody.CipaiPatternParser
import me.yuuhi39.shiika.prosody.ExpectedTone
import me.yuuhi39.shiika.prosody.ParsedCipaiPattern
import me.yuuhi39.shiika.prosody.RhymeMark
import me.yuuhi39.shiika.prosody.ToneSlot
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
    val haptics = LocalHapticFeedback.current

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
                // Prefer QINDING structured scores before legacy LONGPU text summaries.
                val orderedPatterns = remember(detail.patterns) {
                    detail.patterns.sortedBy { if (it.source == PatternSource.QINDING) 0 else 1 }
                }
                var selectedPatternIndex by rememberSaveable(cipai.id) { mutableIntStateOf(0) }
                val safePatternIndex = selectedPatternIndex.coerceIn(0, (orderedPatterns.size - 1).coerceAtLeast(0))
                val activePattern = orderedPatterns.getOrNull(safePatternIndex)
                val activeParsed = remember(activePattern?.id, activePattern?.patternText) {
                    activePattern?.let { CipaiPatternParser.parse(it.patternText) }
                }

                ResponsiveContentBox(modifier = Modifier.padding(padding)) {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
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

                        if (orderedPatterns.isNotEmpty() && activePattern != null && activeParsed != null) {
                            item(key = "patterns_section") {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = bi(
                                                isTrad,
                                                "词谱变体（${orderedPatterns.size}）",
                                                "詞譜變體（${orderedPatterns.size}）",
                                            ),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = "${activePattern.charCount} 字",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ShiikaThemeExtras.colors.subtle,
                                        )
                                    }

                                    // DESIGN.md §5.6: Minimalist underline tabs for multi-variant switching.
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            orderedPatterns.forEachIndexed { index, pattern ->
                                                val tabLabel = variantTabLabel(pattern, isTrad)
                                                CipaiVariantUnderlineTab(
                                                    label = tabLabel,
                                                    selected = index == safePatternIndex,
                                                    onClick = {
                                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        selectedPatternIndex = index
                                                    },
                                                )
                                            }
                                        }
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                        )
                                    }

                                    CipaiPatternScoreCard(
                                        pattern = activePattern,
                                        parsed = activeParsed,
                                        isTrad = isTrad,
                                    )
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

private fun variantTabLabel(pattern: CipaiPattern, isTrad: Boolean): String {
    val raw = pattern.variantName.trim()
    return if (pattern.source == PatternSource.LONGPU && !raw.contains("龙") && !raw.contains("龍")) {
        bi(isTrad, "龙谱·$raw", "龍譜·$raw")
    } else {
        raw.ifBlank { patternSourceLabel(pattern.source, isTrad) }
    }
}

@Composable
private fun CipaiVariantUnderlineTab(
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
            maxLines = 1,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CipaiPatternScoreCard(
    pattern: CipaiPattern,
    parsed: ParsedCipaiPattern,
    isTrad: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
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

            if (parsed.stanzas.isNotEmpty()) {
                val stanzaCount = parsed.stanzas.size
                parsed.stanzas.forEachIndexed { stanzaIdx, stanza ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stanzaLabel(stanzaIdx, stanzaCount, isTrad),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${stanza.charCount} 字",
                                style = MaterialTheme.typography.labelSmall,
                                color = ShiikaThemeExtras.colors.subtle,
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            stanza.clauses.forEachIndexed { clauseIdx, clause ->
                                CipaiClauseView(
                                    clause = clause,
                                    isLastInStanza = clauseIdx == stanza.clauses.lastIndex,
                                    isTrad = isTrad,
                                )
                            }
                        }
                    }
                    if (stanzaIdx < stanzaCount - 1) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                )

                // Minimalist Chinese legend + char count summary
                CipaiScoreLegend(
                    parsed = parsed,
                    isTrad = isTrad,
                )
            } else {
                // Graceful fallback for legacy plain-text summary (e.g. LONGPU).
                Text(
                    text = parsed.description ?: pattern.patternText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private fun stanzaLabel(index: Int, total: Int, isTrad: Boolean): String = when {
    total <= 1 -> bi(isTrad, "单调", "單調")
    total == 2 -> if (index == 0) bi(isTrad, "上阕", "上闋") else bi(isTrad, "下阕", "下闋")
    total == 3 -> when (index) {
        0 -> bi(isTrad, "上片", "上片")
        1 -> bi(isTrad, "中片", "中片")
        else -> bi(isTrad, "下片", "下片")
    }
    else -> bi(isTrad, "第${index + 1}叠", "第${index + 1}疊")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CipaiClauseView(
    clause: CipaiClause,
    isLastInStanza: Boolean,
    isTrad: Boolean,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        clause.slots.forEach { slot ->
            Row(verticalAlignment = Alignment.Top) {
                ToneSlotCell(slot = slot, isTrad = isTrad)
                if (slot.pauseAfter) {
                    Spacer(Modifier.width(6.dp))
                }
            }
        }
        Text(
            text = if (isLastInStanza) "。" else "，",
            style = MaterialTheme.typography.labelSmall,
            color = ShiikaThemeExtras.colors.subtle,
            modifier = Modifier.padding(top = 1.dp),
        )
    }
}

@Composable
private fun ToneSlotCell(
    slot: ToneSlot,
    isTrad: Boolean,
) {
    val rhymeLabel = when (slot.rhyme) {
        RhymeMark.NONE -> null
        RhymeMark.RHYME -> bi(isTrad, "韵", "韻")
        RhymeMark.CHANGE -> bi(isTrad, "换", "換")
        RhymeMark.REPEAT -> bi(isTrad, "叠", "疊")
        RhymeMark.LINK -> bi(isTrad, "叶", "叶")
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(16.dp),
    ) {
        ToneGlyph(
            tone = slot.expectedTone,
            color = MaterialTheme.colorScheme.onSurface,
            size = 13.dp,
        )
        Box(
            modifier = Modifier.height(14.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (rhymeLabel != null) {
                Text(
                    text = rhymeLabel,
                    fontFamily = ShiikaThemeExtras.wenKai,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ToneGlyph(
    tone: ExpectedTone,
    color: Color,
    size: Dp,
) {
    Canvas(modifier = Modifier.size(size)) {
        val strokePx = 1.3.dp.toPx()
        val radius = (this.size.minDimension - strokePx) / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        when (tone) {
            ExpectedTone.PING -> {
                drawCircle(
                    color = color,
                    radius = radius,
                    center = center,
                    style = Stroke(width = strokePx),
                )
            }
            ExpectedTone.ZE -> {
                drawCircle(
                    color = color,
                    radius = radius + strokePx * 0.25f,
                    center = center,
                )
            }
            ExpectedTone.ANY -> {
                val diameter = radius * 2f
                val topLeft = Offset(center.x - radius, center.y - radius)
                drawArc(
                    color = color,
                    startAngle = 90f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = topLeft,
                    size = Size(diameter, diameter),
                )
                drawCircle(
                    color = color,
                    radius = radius,
                    center = center,
                    style = Stroke(width = strokePx),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CipaiScoreLegend(
    parsed: ParsedCipaiPattern,
    isTrad: Boolean,
) {
    val glyphColor = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            LegendToneItem(ExpectedTone.PING, glyphColor, bi(isTrad, "平声", "平聲"))
            LegendToneItem(ExpectedTone.ZE, glyphColor, bi(isTrad, "仄声", "仄聲"))
            LegendToneItem(ExpectedTone.ANY, glyphColor, bi(isTrad, "可平可仄", "可平可仄"))
            Text(
                text = bi(isTrad, "朱字：韵 / 换 / 叠 / 叶", "朱字：韻 / 換 / 疊 / 叶"),
                style = MaterialTheme.typography.labelSmall,
                color = ShiikaThemeExtras.colors.subtle,
            )
        }
        val breakdown = if (parsed.stanzas.size > 1) {
            parsed.stanzas.mapIndexed { idx, s ->
                "${stanzaLabel(idx, parsed.stanzas.size, isTrad)} ${s.charCount} 字"
            }.joinToString(" · ")
        } else null
        Text(
            text = if (breakdown != null) {
                bi(isTrad, "共 ${parsed.charCount} 字（$breakdown）", "共 ${parsed.charCount} 字（$breakdown）")
            } else {
                bi(isTrad, "共 ${parsed.charCount} 字", "共 ${parsed.charCount} 字")
            },
            style = MaterialTheme.typography.labelSmall,
            color = ShiikaThemeExtras.colors.subtle,
        )
    }
}

@Composable
private fun LegendToneItem(
    tone: ExpectedTone,
    color: Color,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        ToneGlyph(tone = tone, color = color, size = 10.dp)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
