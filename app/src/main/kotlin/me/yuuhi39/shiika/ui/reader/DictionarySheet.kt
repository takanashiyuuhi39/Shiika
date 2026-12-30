package me.yuuhi39.shiika.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.yuuhi39.shiika.data.AuthorDetail
import me.yuuhi39.shiika.data.CipaiMatch
import me.yuuhi39.shiika.data.DictionaryStatus
import me.yuuhi39.shiika.data.IdiomEntry
import me.yuuhi39.shiika.data.KangxiEntry
import me.yuuhi39.shiika.data.MoedictEntry
import me.yuuhi39.shiika.data.ReferenceLookupRepository
import me.yuuhi39.shiika.data.ReferenceLookupResult
import me.yuuhi39.shiika.data.ShuowenEntry
import me.yuuhi39.shiika.prosody.ProsodyEngine
import me.yuuhi39.shiika.prosody.RhymeLookup
import me.yuuhi39.shiika.ui.common.aliasTypeLabel
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.rhymeSystemLabel
import me.yuuhi39.shiika.ui.common.toneLabel
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

private val LOOKUP_EDGE_PUNCT = Regex("""^[\p{P}\p{Z}\s]+|[\p{P}\p{Z}\s]+$""")
private const val MAX_RHYME_CHARS = 8

data class ReferenceLookupUiState(
    val query: String,
    val loading: Boolean = true,
    val reference: ReferenceLookupResult? = null,
    val rhymeChars: List<String> = emptyList(),
    val selectedRhymeChar: String? = null,
    val rhymeLookups: List<RhymeLookup> = emptyList(),
)

fun extractHanCharsForRhyme(query: String): List<String> {
    val cleaned = query.replace(LOOKUP_EDGE_PUNCT, "")
    if (cleaned.isEmpty()) return emptyList()
    val result = LinkedHashSet<String>()
    var offset = 0
    while (offset < cleaned.length && result.size < MAX_RHYME_CHARS) {
        val cp = cleaned.codePointAt(offset)
        if (Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN) {
            result.add(String(Character.toChars(cp)))
        }
        offset += Character.charCount(cp)
    }
    return result.toList()
}

suspend fun lookupRhymesForChar(char: String): List<RhymeLookup> =
    if (char.codePointCount(0, char.length) != 1) {
        emptyList()
    } else {
        withContext(Dispatchers.Default) { ProsodyEngine.lookupRhymes(char) }
    }

suspend fun executeReferenceLookup(
    repository: ReferenceLookupRepository,
    query: String,
): ReferenceLookupUiState {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return ReferenceLookupUiState(query = "", loading = false)
    val reference = repository.lookup(trimmed)
    val rhymeChars = extractHanCharsForRhyme(trimmed)
    val selected = rhymeChars.firstOrNull()
    val rhymes = selected?.let { lookupRhymesForChar(it) }.orEmpty()
    return ReferenceLookupUiState(
        query = trimmed,
        loading = false,
        reference = reference,
        rhymeChars = rhymeChars,
        selectedRhymeChar = selected,
        rhymeLookups = rhymes,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DictionarySheet(
    state: ReferenceLookupUiState,
    isTrad: Boolean,
    onDismiss: () -> Unit,
    onSelectRhymeChar: (String) -> Unit,
    onAuthorClick: (String) -> Unit,
    onCipaiClick: (String) -> Unit,
    onOpenPackManager: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.query,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val normalized = state.reference?.dictionary?.normalizedQuery
                    if (!normalized.isNullOrBlank() && normalized != state.query.trim()) {
                        Text(
                            text = bi(isTrad, "归一词头：$normalized", "歸一詞頭：$normalized"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val statusLabel = when (state.reference?.dictionary?.status) {
                    DictionaryStatus.INSTALLED_FULL -> bi(isTrad, "离线完整辞典", "離線完整辭典")
                    DictionaryStatus.INSTALLED_SEED -> bi(isTrad, "内置种子辞典", "內置種子辭典")
                    DictionaryStatus.NOT_INSTALLED -> bi(isTrad, "辞典包未安装", "辭典包未安裝")
                    null -> null
                }
                if (statusLabel != null) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            MultiReferenceLookupContent(
                state = state,
                isTrad = isTrad,
                onSelectRhymeChar = onSelectRhymeChar,
                onAuthorClick = { id ->
                    onDismiss()
                    onAuthorClick(id)
                },
                onCipaiClick = { id ->
                    onDismiss()
                    onCipaiClick(id)
                },
                onOpenPackManager = {
                    onDismiss()
                    onOpenPackManager()
                },
            )
        }
    }
}

@Composable
fun MultiReferenceLookupContent(
    state: ReferenceLookupUiState,
    isTrad: Boolean,
    onSelectRhymeChar: (String) -> Unit,
    onAuthorClick: (String) -> Unit,
    onCipaiClick: (String) -> Unit,
    onOpenPackManager: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.loading) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 36.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
        }
        return
    }

    val reference = state.reference
    val dict = reference?.dictionary
    val moedict = dict?.moedictEntries.orEmpty()
    val idioms = dict?.idiomEntries.orEmpty()
    val kangxi = dict?.kangxiEntries.orEmpty()
    val shuowen = dict?.shuowenEntries.orEmpty()
    val authors = reference?.authors.orEmpty()
    val cipai = reference?.cipai.orEmpty()
    val hasRhymeHits = state.rhymeLookups.any { it.matches.isNotEmpty() }
    val hasAnyHit = moedict.isNotEmpty() || idioms.isNotEmpty() ||
        kangxi.isNotEmpty() || shuowen.isNotEmpty() ||
        hasRhymeHits || authors.isNotEmpty() || cipai.isNotEmpty()
    val needsFullPackBanner = dict == null ||
        dict.status == DictionaryStatus.INSTALLED_SEED ||
        dict.status == DictionaryStatus.NOT_INSTALLED

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!hasAnyHit) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = when (dict?.status) {
                        DictionaryStatus.NOT_INSTALLED -> bi(
                            isTrad,
                            "本地离线辞典暂未安装，可前往词库管理导入全量辞典包",
                            "本地離線辭典暫未安裝，可前往詞庫管理導入全量辭典包",
                        )
                        DictionaryStatus.INSTALLED_SEED -> bi(
                            isTrad,
                            "当前内置种子辞典与库内索引未命中「${state.query}」",
                            "當前內置種子辭典與庫內索引未命中「${state.query}」",
                        )
                        else -> bi(
                            isTrad,
                            "暂未查得「${state.query}」的相关词条",
                            "暫未查得「${state.query}」的相關詞條",
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 1. 字词（重编国语辞典）
        if (moedict.isNotEmpty()) {
            LookupSection(title = bi(isTrad, "字词 · 重编国语辞典", "字詞 · 重編國語辭典")) {
                moedict.forEach { entry ->
                    MoedictCard(entry = entry, isTrad = isTrad)
                }
            }
        }

        // 2. 成语典故
        if (idioms.isNotEmpty()) {
            LookupSection(title = bi(isTrad, "成语典故", "成語典故")) {
                idioms.forEach { entry ->
                    IdiomCard(entry = entry, isTrad = isTrad)
                }
            }
        }

        // 3. 古注（康熙字典 + 说文解字）
        if (kangxi.isNotEmpty() || shuowen.isNotEmpty()) {
            LookupSection(title = bi(isTrad, "古注 · 康熙与说文", "古註 · 康熙與說文")) {
                kangxi.forEach { entry ->
                    KangxiCard(entry = entry, isTrad = isTrad)
                }
                shuowen.forEach { entry ->
                    ShuowenCard(entry = entry, isTrad = isTrad)
                }
            }
        }

        // 4. 韵典（平水韵 / 词林正韵 / 中华通韵）
        if (state.rhymeChars.isNotEmpty() && (hasRhymeHits || state.rhymeLookups.isNotEmpty())) {
            RhymeSection(
                rhymeChars = state.rhymeChars,
                selectedChar = state.selectedRhymeChar,
                rhymeLookups = state.rhymeLookups,
                isTrad = isTrad,
                onSelectChar = onSelectRhymeChar,
            )
        }

        // 5. 作者
        if (authors.isNotEmpty()) {
            LookupSection(title = bi(isTrad, "作者", "作者")) {
                authors.forEach { detail ->
                    AuthorMatchCard(
                        detail = detail,
                        isTrad = isTrad,
                        onClick = { onAuthorClick(detail.author.id) },
                    )
                }
            }
        }

        // 6. 词牌
        if (cipai.isNotEmpty()) {
            LookupSection(title = bi(isTrad, "词牌", "詞牌")) {
                cipai.forEach { match ->
                    CipaiMatchCard(
                        match = match,
                        isTrad = isTrad,
                        onClick = { onCipaiClick(match.cipai.id) },
                    )
                }
            }
        }

        if (needsFullPackBanner) {
            SeedUpgradePromptCard(
                status = dict?.status ?: DictionaryStatus.NOT_INSTALLED,
                hasHits = hasAnyHit,
                isTrad = isTrad,
                onOpenPackManager = onOpenPackManager,
            )
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun LookupSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
private fun MoedictCard(
    entry: MoedictEntry,
    isTrad: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val headword = if (isTrad) {
                if (entry.headwordTrad != entry.headwordSimp) {
                    "${entry.headwordTrad}（${entry.headwordSimp}）"
                } else entry.headwordTrad
            } else {
                if (entry.headwordSimp != entry.headwordTrad) {
                    "${entry.headwordSimp}（${entry.headwordTrad}）"
                } else entry.headwordSimp
            }
            Text(
                text = headword,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            val reading = listOfNotNull(
                entry.pinyin?.takeIf { it.isNotBlank() },
                entry.bopomofo?.takeIf { it.isNotBlank() },
            ).joinToString("  ·  ")
            if (reading.isNotBlank()) {
                Text(
                    text = reading,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            entry.definitions.forEachIndexed { idx, def ->
                Text(
                    text = "${idx + 1}. $def",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun IdiomCard(
    entry: IdiomEntry,
    isTrad: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val headword = if (isTrad) {
                if (entry.headwordTrad != entry.headwordSimp) {
                    "${entry.headwordTrad}（${entry.headwordSimp}）"
                } else entry.headwordTrad
            } else {
                if (entry.headwordSimp != entry.headwordTrad) {
                    "${entry.headwordSimp}（${entry.headwordTrad}）"
                } else entry.headwordSimp
            }
            Text(
                text = headword,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            entry.pinyin?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LabeledTextBlock(
                label = bi(isTrad, "释义", "釋義"),
                body = entry.definition,
            )
            val origin = listOfNotNull(
                entry.source?.takeIf { it.isNotBlank() },
                entry.sourceText?.takeIf { it.isNotBlank() },
            ).joinToString("：")
            if (origin.isNotBlank()) {
                LabeledTextBlock(
                    label = bi(isTrad, "典源", "典源"),
                    body = origin,
                )
            }
            val referenceText = listOfNotNull(
                entry.allusion?.takeIf { it.isNotBlank() },
                entry.sourceReference?.takeIf { it.isNotBlank() },
            ).joinToString("\n")
            if (referenceText.isNotBlank()) {
                LabeledTextBlock(
                    label = bi(isTrad, "出处", "出處"),
                    body = referenceText,
                )
            }
            entry.citations?.takeIf { it.isNotBlank() }?.let {
                LabeledTextBlock(label = bi(isTrad, "书证", "書證"), body = it)
            }
            entry.examples?.takeIf { it.isNotBlank() }?.let {
                LabeledTextBlock(label = bi(isTrad, "例句", "例句"), body = it)
            }
            entry.sourceComment?.takeIf { it.isNotBlank() }?.let {
                LabeledTextBlock(label = bi(isTrad, "附注", "附註"), body = it)
            }
        }
    }
}

@Composable
private fun LabeledTextBlock(
    label: String,
    body: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ShiikaThemeExtras.colors.subtle,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun KangxiCard(
    entry: KangxiEntry,
    isTrad: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val headChar = if (isTrad) {
                if (entry.charTrad != entry.charSimp) "${entry.charTrad}（${entry.charSimp}）"
                else entry.charTrad
            } else {
                if (entry.charSimp != entry.charTrad) "${entry.charSimp}（${entry.charTrad}）"
                else entry.charSimp
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = bi(isTrad, "康熙字典", "康熙字典"),
                    style = MaterialTheme.typography.labelSmall,
                    color = ShiikaThemeExtras.colors.subtle,
                )
                Text(
                    text = headChar,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val meta = buildList {
                    entry.radical?.takeIf { it.isNotBlank() }?.let { add("部首：$it") }
                    entry.strokes?.let { add(bi(isTrad, "$it 画", "$it 畫")) }
                }.joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = entry.explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ShuowenCard(
    entry: ShuowenEntry,
    isTrad: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val headChar = if (isTrad) {
                if (entry.charTrad != entry.charSimp) "${entry.charTrad}（${entry.charSimp}）"
                else entry.charTrad
            } else {
                if (entry.charSimp != entry.charTrad) "${entry.charSimp}（${entry.charTrad}）"
                else entry.charSimp
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = bi(isTrad, "说文解字", "說文解字"),
                    style = MaterialTheme.typography.labelSmall,
                    color = ShiikaThemeExtras.colors.subtle,
                )
                Text(
                    text = headChar,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                entry.radical?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = "部首：$it",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = entry.explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (entry.variants.isNotEmpty()) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
                Text(
                    text = bi(isTrad, "重文与异体", "重文與異體"),
                    style = MaterialTheme.typography.labelSmall,
                    color = ShiikaThemeExtras.colors.subtle,
                )
                entry.variants.forEach { variant ->
                    val glyph = if (isTrad) {
                        variant.charTrad?.takeIf { it.isNotBlank() } ?: variant.charSimp.orEmpty()
                    } else {
                        variant.charSimp?.takeIf { it.isNotBlank() } ?: variant.charTrad.orEmpty()
                    }
                    val line = if (glyph.isNotBlank()) "$glyph：${variant.explanation}" else variant.explanation
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RhymeSection(
    rhymeChars: List<String>,
    selectedChar: String?,
    rhymeLookups: List<RhymeLookup>,
    isTrad: Boolean,
    onSelectChar: (String) -> Unit,
) {
    LookupSection(title = bi(isTrad, "韵典", "韻典")) {
        if (rhymeChars.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rhymeChars.forEach { ch ->
                    val selected = ch == selectedChar
                    Box(
                        modifier = Modifier
                            .widthIn(min = 48.dp)
                            .heightIn(min = 48.dp)
                            .background(
                                color = if (selected) {
                                    ShiikaThemeExtras.colors.accentSoft
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainer
                                },
                                shape = RoundedCornerShape(8.dp),
                            )
                            .border(
                                width = if (selected) 0.9.dp else 0.5.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = RoundedCornerShape(8.dp),
                            )
                            .clickable { onSelectChar(ch) }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = ch,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        }

        rhymeLookups.forEach { book ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = rhymeSystemLabel(book.system, isTrad),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = toneLabel(book.tone, isTrad),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (book.isPolyphonic) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = ShiikaThemeExtras.colors.accentSoft,
                            ) {
                                Text(
                                    text = bi(isTrad, "多音", "多音"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }

                    if (book.matches.isEmpty()) {
                        Text(
                            text = bi(
                                isTrad,
                                "此韵书未收「${book.char}」",
                                "此韻書未收「${book.char}」",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = ShiikaThemeExtras.colors.subtle,
                        )
                    } else {
                        book.matches.forEach { match ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${match.reading.group}（${match.reading.sound}）",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (match.commonCharacters.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = bi(isTrad, "同韵常用：", "同韻常用："),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ShiikaThemeExtras.colors.subtle,
                                        )
                                        Text(
                                            text = match.commonCharacters.joinToString(" "),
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
private fun AuthorMatchCard(
    detail: AuthorDetail,
    isTrad: Boolean,
    onClick: () -> Unit,
) {
    val name = if (isTrad) detail.author.nameTrad else detail.author.nameSimp
    val dynasty = detail.author.dynastySpan
        ?: if (isTrad) detail.primaryDynasty.nameTrad else detail.primaryDynasty.nameSimp
    val aliases = buildList {
        detail.author.courtesyName?.takeIf { it.isNotBlank() }?.let {
            add(bi(isTrad, "字$it", "字$it"))
        }
        detail.aliases.take(3).forEach { alias ->
            val label = aliasTypeLabel(alias.aliasType, isTrad)
            val text = if (isTrad) alias.aliasTrad else alias.aliasSimp
            add("$label$text")
        }
    }.distinct().joinToString(" · ")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "$name · $dynasty",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val sub = listOf(aliases, bi(isTrad, "收录 ${detail.poemCount} 首", "收錄 ${detail.poemCount} 首"))
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CipaiMatchCard(
    match: CipaiMatch,
    isTrad: Boolean,
    onClick: () -> Unit,
) {
    val name = if (isTrad) match.cipai.canonicalNameTrad else match.cipai.canonicalNameSimp
    val aliasText = match.aliases.take(3).joinToString(" / ") {
        if (isTrad) it.aliasTrad else it.aliasSimp
    }
    val sub = buildList {
        if (aliasText.isNotBlank()) add(bi(isTrad, "又名：$aliasText", "又名：$aliasText"))
        add(bi(isTrad, "${match.variantCount} 种词谱", "${match.variantCount} 種詞譜"))
    }.joinToString(" · ")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SeedUpgradePromptCard(
    status: DictionaryStatus,
    hasHits: Boolean,
    isTrad: Boolean,
    onOpenPackManager: () -> Unit,
) {
    val msg = when {
        status == DictionaryStatus.NOT_INSTALLED -> bi(
            isTrad,
            "尚未安装离线辞典包，导入全量辞典即可查检国语辞典、成语典故、康熙字典与说文解字。",
            "尚未安裝離線辭典包，導入全量辭典即可查檢國語辭典、成語典故、康熙字典與說文解字。",
        )
        hasHits -> bi(
            isTrad,
            "当前仅使用内置种子辞典；如需更多词条、成语典故与说文古注，可导入全量辞典包。",
            "當前僅使用內置種子辭典；如需更多詞條、成語典故與說文古註，可導入全量辭典包。",
        )
        else -> bi(
            isTrad,
            "内置种子辞典收录有限；导入全量辞典包即可离线查检完整辞书。",
            "內置種子辭典收錄有限；導入全量辭典包即可離線查檢完整辭書。",
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                TextButton(
                    onClick = onOpenPackManager,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = bi(isTrad, "前往词库管理", "前往詞庫管理"),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
