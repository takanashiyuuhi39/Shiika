package me.yuuhi39.shiika.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import me.yuuhi39.shiika.data.DictionaryLookupResult
import me.yuuhi39.shiika.data.DictionaryStatus
import me.yuuhi39.shiika.ui.common.bi

data class DictionarySheetState(
    val query: String,
    val loading: Boolean = true,
    val result: DictionaryLookupResult? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DictionarySheet(
    state: DictionarySheetState,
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 520.dp)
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
                    val normalized = state.result?.normalizedQuery
                    if (!normalized.isNullOrBlank() && normalized != state.query.trim()) {
                        Text(
                            text = bi(isTrad, "归一词头：$normalized", "歸一詞頭：$normalized"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val statusLabel = when (state.result?.status) {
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

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when {
                state.loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                    }
                }

                state.result == null || state.result.status == DictionaryStatus.NOT_INSTALLED -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = bi(
                                isTrad,
                                "本地离线辞典暂未安装，请于后续版本下载完整辞典包",
                                "本地離線辭典暫未安裝，請於後續版本下載完整辭典包",
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                state.result.moedictEntries.isEmpty() && state.result.kangxiEntries.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (state.result.status == DictionaryStatus.INSTALLED_SEED) {
                                bi(
                                    isTrad,
                                    "当前内置种子辞典未收录「${state.query}」",
                                    "當前內置種子辭典未收錄「${state.query}」",
                                )
                            } else {
                                bi(
                                    isTrad,
                                    "离线辞典未收录「${state.query}」",
                                    "離線辭典未收錄「${state.query}」",
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                else -> {
                    if (state.result.moedictEntries.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = bi(isTrad, "《萌典》释义", "《萌典》釋義"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            state.result.moedictEntries.forEach { entry ->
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
                        }
                    }

                    if (state.result.kangxiEntries.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = bi(isTrad, "《康熙字典》古注", "《康熙字典》古註"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                            )
                            state.result.kangxiEntries.forEach { entry ->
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
                                            if (entry.charTrad != entry.charSimp) {
                                                "${entry.charTrad}（${entry.charSimp}）"
                                            } else entry.charTrad
                                        } else {
                                            if (entry.charSimp != entry.charTrad) {
                                                "${entry.charSimp}（${entry.charTrad}）"
                                            } else entry.charSimp
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Text(
                                                text = headChar,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            val meta = buildList {
                                                entry.radical?.takeIf { it.isNotBlank() }?.let {
                                                    add(bi(isTrad, "部首：$it", "部首：$it"))
                                                }
                                                entry.strokes?.let {
                                                    add(bi(isTrad, "${it} 画", "${it} 畫"))
                                                }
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
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}
