package me.yuuhi39.shiika.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.yuuhi39.shiika.data.CommentaryKind
import me.yuuhi39.shiika.data.Granularity
import me.yuuhi39.shiika.data.PoemDetail
import me.yuuhi39.shiika.data.PoemVariant
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.toTraditionalIfNeeded
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

internal data class CommentaryDisplayEntry(
    val id: String,
    val sourceWork: String,
    val sourceAuthor: String?,
    val content: String,
)

internal data class PoemCommentarySections(
    val titleNotes: List<CommentaryDisplayEntry>,
    val commentaries: List<CommentaryDisplayEntry>,
    val variants: List<PoemVariant>,
) {
    val totalCount: Int get() = titleNotes.size + commentaries.size + variants.size
    val isEmpty: Boolean get() = totalCount == 0
}

private val WHITESPACE_REGEX = Regex("\\s+")

private fun normalizeForDedup(text: String): String =
    text.trim().replace(WHITESPACE_REGEX, "")

private fun sliceTradBaseText(
    tradParagraphs: List<String>,
    variant: PoemVariant,
): String? {
    val pIdx = variant.paragraphIndex ?: return null
    val start = variant.startOffset ?: return null
    val end = variant.endOffset ?: return null
    if (pIdx !in tradParagraphs.indices) return null
    val paragraph = tradParagraphs[pIdx]
    if (start < 0 || end <= start || end > paragraph.length) return null
    return paragraph.substring(start, end).takeIf { it.isNotBlank() }
}

internal fun buildPoemCommentarySections(
    detail: PoemDetail,
    isTrad: Boolean,
): PoemCommentarySections {
    val rawTitleNotes = detail.commentaries.filter { it.kind == CommentaryKind.TITLE_NOTE }
    val rawCommentaries = detail.commentaries.filter { it.kind == CommentaryKind.COMMENTARY }

    val existingTitleNoteTexts = HashSet<String>()
    for (entry in rawTitleNotes) {
        normalizeForDedup(entry.contentSimp).takeIf { it.isNotEmpty() }?.let(existingTitleNoteTexts::add)
        normalizeForDedup(entry.contentTrad).takeIf { it.isNotEmpty() }?.let(existingTitleNoteTexts::add)
    }

    val prefaceSimp = detail.poem.prefaceSimp?.trim().orEmpty()
    val prefaceTrad = detail.poem.prefaceTrad?.trim().orEmpty()
    val prefaceDisplay = if (isTrad) {
        prefaceTrad.ifBlank { toTraditionalIfNeeded(prefaceSimp, true) }
    } else {
        prefaceSimp.ifBlank { prefaceTrad }
    }
    val prefaceDuplicate = (prefaceSimp.isNotEmpty() && normalizeForDedup(prefaceSimp) in existingTitleNoteTexts) ||
        (prefaceTrad.isNotEmpty() && normalizeForDedup(prefaceTrad) in existingTitleNoteTexts) ||
        (prefaceDisplay.isNotEmpty() && normalizeForDedup(prefaceDisplay) in existingTitleNoteTexts)

    val titleNotes = buildList {
        if (prefaceDisplay.isNotEmpty() && !prefaceDuplicate) {
            val dynasty = if (isTrad) detail.dynasty.nameTrad else detail.dynasty.nameSimp
            val author = if (isTrad) detail.author.nameTrad else detail.author.nameSimp
            add(
                CommentaryDisplayEntry(
                    id = "preface:${detail.poem.id}",
                    sourceWork = bi(isTrad, "原题小序", "原題小序"),
                    sourceAuthor = "$dynasty·$author",
                    content = prefaceDisplay,
                ),
            )
        }
        for (c in rawTitleNotes) {
            val body = if (isTrad) {
                c.contentTrad.trim().ifBlank { toTraditionalIfNeeded(c.contentSimp.trim(), true) }
            } else {
                c.contentSimp.trim()
            }
            if (body.isEmpty()) continue
            add(
                CommentaryDisplayEntry(
                    id = c.id,
                    sourceWork = c.sourceWork.trim()
                        .takeIf { it.isNotBlank() }
                        ?.let { toTraditionalIfNeeded(it, isTrad) }
                        ?: bi(isTrad, "古籍文献", "古籍文獻"),
                    sourceAuthor = c.sourceAuthor?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { toTraditionalIfNeeded(it, isTrad) },
                    content = body,
                ),
            )
        }
    }

    val commentaries = rawCommentaries.mapNotNull { c ->
        val body = if (isTrad) {
            c.contentTrad.trim().ifBlank { toTraditionalIfNeeded(c.contentSimp.trim(), true) }
        } else {
            c.contentSimp.trim()
        }
        if (body.isEmpty()) return@mapNotNull null
        CommentaryDisplayEntry(
            id = c.id,
            sourceWork = c.sourceWork.trim()
                .takeIf { it.isNotBlank() }
                ?.let { toTraditionalIfNeeded(it, isTrad) }
                ?: bi(isTrad, "古籍文献", "古籍文獻"),
            sourceAuthor = c.sourceAuthor?.trim()
                ?.takeIf { it.isNotBlank() }
                ?.let { toTraditionalIfNeeded(it, isTrad) },
            content = body,
        )
    }

    val variants = if (!isTrad) {
        detail.variants
    } else {
        val tradParagraphs = detail.poem.contentTrad.split("\n")
        detail.variants.map { v ->
            v.copy(
                baseText = sliceTradBaseText(tradParagraphs, v)
                    ?: toTraditionalIfNeeded(v.baseText, true),
                variantText = toTraditionalIfNeeded(v.variantText, true),
                sourceNote = v.sourceNote?.let { toTraditionalIfNeeded(it, true) },
            )
        }
    }

    return PoemCommentarySections(
        titleNotes = titleNotes,
        commentaries = commentaries,
        variants = variants,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PoemCommentarySheet(
    sections: PoemCommentarySections,
    isTrad: Boolean,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        PoemCommentarySheetBody(sections = sections, isTrad = isTrad)
    }
}

@Composable
internal fun PoemCommentarySheetBody(
    sections: PoemCommentarySections,
    isTrad: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 220.dp, max = 560.dp)
            .padding(bottom = 24.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = bi(isTrad, "评注", "評註"),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!sections.isEmpty) {
                Text(
                    text = bi(isTrad, "共 ${sections.totalCount} 条", "共 ${sections.totalCount} 條"),
                    style = MaterialTheme.typography.bodySmall,
                    color = ShiikaThemeExtras.colors.subtle,
                )
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )

        if (sections.isEmpty) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = bi(
                        isTrad,
                        "暂未收录该篇文献评注与校记",
                        "暫未收錄該篇文獻評註與校記",
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (sections.titleNotes.isNotEmpty()) {
                    item(key = "section_title_notes") {
                        CommentarySectionHeader(title = bi(isTrad, "题注", "題註"))
                    }
                    items(sections.titleNotes, key = { "tn_${it.id}" }) { entry ->
                        CommentaryCard(entry = entry)
                    }
                }

                if (sections.commentaries.isNotEmpty()) {
                    if (sections.titleNotes.isNotEmpty()) {
                        item(key = "spacer_commentaries") {
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                    item(key = "section_commentaries") {
                        CommentarySectionHeader(title = bi(isTrad, "历代评注", "歷代評註"))
                    }
                    items(sections.commentaries, key = { "cm_${it.id}" }) { entry ->
                        CommentaryCard(entry = entry)
                    }
                }

                if (sections.variants.isNotEmpty()) {
                    if (sections.titleNotes.isNotEmpty() || sections.commentaries.isNotEmpty()) {
                        item(key = "spacer_variants") {
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                    item(key = "section_variants") {
                        CommentarySectionHeader(title = bi(isTrad, "异文校记", "異文校記"))
                    }
                    items(sections.variants, key = { "vr_${it.id}" }) { variant ->
                        VariantCard(variant = variant, isTrad = isTrad)
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentarySectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
    )
}

@Composable
private fun CommentaryCard(entry: CommentaryDisplayEntry) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = entry.sourceWork,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                )
                entry.sourceAuthor?.let { author ->
                    Text(
                        text = author,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = entry.content,
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun VariantCard(
    variant: PoemVariant,
    isTrad: Boolean,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (variant.granularity == Granularity.INLINE && variant.paragraphIndex != null) {
                val pIdx = variant.paragraphIndex!!
                Text(
                    text = bi(isTrad, "第 ${pIdx + 1} 句", "第 ${pIdx + 1} 句"),
                    style = MaterialTheme.typography.labelSmall,
                    color = ShiikaThemeExtras.colors.subtle,
                )
            }
            Text(
                text = bi(isTrad, "底本：${variant.baseText}", "底本：${variant.baseText}"),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = bi(isTrad, "异文：${variant.variantText}", "異文：${variant.variantText}"),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            variant.sourceNote?.takeIf { it.isNotBlank() }?.let { note ->
                Text(
                    text = bi(isTrad, "说明：$note", "說明：$note"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
