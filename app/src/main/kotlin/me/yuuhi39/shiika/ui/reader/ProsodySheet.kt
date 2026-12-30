package me.yuuhi39.shiika.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.yuuhi39.shiika.prosody.RhymeSystem
import me.yuuhi39.shiika.settings.AppearanceField
import me.yuuhi39.shiika.settings.EffectiveAppearance
import me.yuuhi39.shiika.ui.common.ProsodyLegendRow
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.rhymeSystemLabel
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProsodySheet(
    effective: EffectiveAppearance,
    showPingZe: Boolean,
    showRhyme: Boolean,
    rhymeSystem: RhymeSystem,
    prosodySummary: String?,
    prosodyRecommended: Boolean,
    onDismiss: () -> Unit,
    onShowPingZeChange: (Boolean) -> Unit,
    onShowRhymeChange: (Boolean) -> Unit,
    onRhymeSystemChange: (RhymeSystem) -> Unit,
    onResetProsody: () -> Unit,
) {
    val isTrad = effective.isTrad
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hasProsodyOverride = AppearanceField.SHOW_PING_ZE in effective.overriddenFields ||
        AppearanceField.SHOW_RHYME in effective.overriddenFields ||
        AppearanceField.RHYME_SYSTEM in effective.overriddenFields

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = bi(isTrad, "格律标注", "格律標註"),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val subtitle = when {
                    (showPingZe || showRhyme) && !prosodySummary.isNullOrBlank() -> prosodySummary
                    !prosodyRecommended -> bi(
                        isTrad,
                        "此体裁默认关闭，可按需分别开启平仄或韵脚",
                        "此體裁默認關閉，可按需分別開啟平仄或韻腳",
                    )
                    else -> bi(
                        isTrad,
                        "平仄与韵脚彼此独立，以极轻角标点显示",
                        "平仄與韻腳彼此獨立，以極輕角標點顯示",
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            ProsodyToggleRow(
                title = bi(isTrad, "平仄", "平仄"),
                description = bi(
                    isTrad,
                    "在正文侧边标注平声、仄声与古多音两读",
                    "在正文側邊標註平聲、仄聲與古多音兩讀",
                ),
                checked = showPingZe,
                overridden = AppearanceField.SHOW_PING_ZE in effective.overriddenFields,
                isTrad = isTrad,
                onCheckedChange = onShowPingZeChange,
            )

            ProsodyToggleRow(
                title = bi(isTrad, "韵脚", "韻腳"),
                description = bi(
                    isTrad,
                    "以细朱点标出句末押韵字位置",
                    "以細朱點標出句末押韻字位置",
                ),
                checked = showRhyme,
                overridden = AppearanceField.SHOW_RHYME in effective.overriddenFields,
                isTrad = isTrad,
                onCheckedChange = onShowRhymeChange,
            )

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = bi(isTrad, "韵书选择", "韻書選擇"),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (AppearanceField.RHYME_SYSTEM in effective.overriddenFields) {
                    OverrideBadge(isTrad = isTrad)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RhymeSystem.entries.forEach { system ->
                    val selected = rhymeSystem == system
                    Box(
                        modifier = Modifier
                            .weight(1f)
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
                            .clickable { onRhymeSystemChange(system) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = rhymeSystemLabel(system, isTrad),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                        )
                    }
                }
            }

            ProsodyLegendRow(cssTheme = effective.cssTheme, isTrad = isTrad)

            if (hasProsodyOverride) {
                Spacer(Modifier.height(2.dp))
                OutlinedButton(
                    onClick = onResetProsody,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(bi(isTrad, "重置格律为默认", "重置格律為默認"))
                }
            }
        }
    }
}

@Composable
private fun ProsodyToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    overridden: Boolean,
    isTrad: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (overridden) {
                    OverrideBadge(isTrad = isTrad)
                }
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun OverrideBadge(isTrad: Boolean) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = ShiikaThemeExtras.colors.accentSoft,
    ) {
        Text(
            text = bi(isTrad, "已覆盖", "已覆蓋"),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}
