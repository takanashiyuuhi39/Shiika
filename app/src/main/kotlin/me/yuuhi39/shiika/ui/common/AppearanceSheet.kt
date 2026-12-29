package me.yuuhi39.shiika.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt
import me.yuuhi39.shiika.settings.AppearanceField
import me.yuuhi39.shiika.settings.EffectiveAppearance
import me.yuuhi39.shiika.settings.ReaderTheme
import me.yuuhi39.shiika.settings.ScriptMode
import me.yuuhi39.shiika.settings.WritingMode

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppearanceSheet(
    effective: EffectiveAppearance,
    isPoemOverrideMode: Boolean,
    onDismiss: () -> Unit,
    onWritingModeChange: (WritingMode) -> Unit,
    onScriptModeChange: (ScriptMode) -> Unit,
    onThemeChange: (ReaderTheme) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onLetterSpacingChange: (Float) -> Unit,
    onPagePaddingChange: (Int) -> Unit,
    onResetOverrides: (() -> Unit)? = null,
    onlineWikiConsent: Boolean = false,
    onOnlineWikiConsentChange: ((Boolean) -> Unit)? = null,
) {
    val isTrad = effective.isTrad
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPoemOverrideMode) {
                            bi(isTrad, "本篇排版覆盖", "本篇排版覆蓋")
                        } else {
                            bi(isTrad, "全局默认排版", "全局默認排版")
                        },
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (isPoemOverrideMode) {
                        Text(
                            text = bi(
                                isTrad,
                                "未修改项实时继承全局默认；仅保存本篇覆盖字段",
                                "未修改項實時繼承全局默認；僅保存本篇覆蓋欄位",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SettingLabel(
                title = bi(isTrad, "排版方向", "排版方向"),
                overridden = isPoemOverrideMode && AppearanceField.WRITING_MODE in effective.overriddenFields,
                isTrad = isTrad,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WritingMode.entries.forEach { mode ->
                    FilterChip(
                        selected = effective.writingMode == mode,
                        onClick = { onWritingModeChange(mode) },
                        label = { Text(writingModeLabel(mode, isTrad)) },
                    )
                }
            }

            SettingLabel(
                title = bi(isTrad, "简繁显示", "簡繁顯示"),
                overridden = isPoemOverrideMode && AppearanceField.SCRIPT_MODE in effective.overriddenFields,
                isTrad = isTrad,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = effective.scriptMode == ScriptMode.SIMP,
                    onClick = { onScriptModeChange(ScriptMode.SIMP) },
                    label = { Text(bi(isTrad, "简体", "簡體")) },
                )
                FilterChip(
                    selected = effective.scriptMode == ScriptMode.TRAD,
                    onClick = { onScriptModeChange(ScriptMode.TRAD) },
                    label = { Text(bi(isTrad, "繁体", "繁體")) },
                )
            }

            SettingLabel(
                title = bi(isTrad, "阅读主题", "閱讀主題"),
                overridden = isPoemOverrideMode && AppearanceField.READER_THEME in effective.overriddenFields,
                isTrad = isTrad,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ReaderTheme.entries.forEach { theme ->
                    FilterChip(
                        selected = effective.readerTheme == theme,
                        onClick = { onThemeChange(theme) },
                        label = { Text(readerThemeLabel(theme, isTrad)) },
                    )
                }
            }

            SliderSetting(
                title = bi(isTrad, "字号", "字號"),
                valueText = "${effective.fontSizeSp.roundToInt()} sp",
                value = effective.fontSizeSp,
                valueRange = 14f..34f,
                steps = 19,
                overridden = isPoemOverrideMode && AppearanceField.FONT_SIZE_SP in effective.overriddenFields,
                isTrad = isTrad,
                onValueChange = { onFontSizeChange(it.roundToInt().toFloat()) },
            )

            SliderSetting(
                title = bi(isTrad, "行距", "行距"),
                valueText = String.format(Locale.US, "%.1f×", effective.lineHeightMultiplier),
                value = effective.lineHeightMultiplier,
                valueRange = 1.2f..2.6f,
                steps = 13,
                overridden = isPoemOverrideMode && AppearanceField.LINE_HEIGHT_MULTIPLIER in effective.overriddenFields,
                isTrad = isTrad,
                onValueChange = {
                    val snapped = (it * 10f).roundToInt() / 10f
                    onLineHeightChange(snapped)
                },
            )

            SliderSetting(
                title = bi(isTrad, "字距", "字距"),
                valueText = String.format(Locale.US, "%.2f em", effective.letterSpacingEm),
                value = effective.letterSpacingEm,
                valueRange = 0f..0.30f,
                steps = 11,
                overridden = isPoemOverrideMode && AppearanceField.LETTER_SPACING_EM in effective.overriddenFields,
                isTrad = isTrad,
                onValueChange = {
                    val snapped = (it * 20f).roundToInt() / 20f
                    onLetterSpacingChange(snapped)
                },
            )

            SliderSetting(
                title = bi(isTrad, "页边距", "頁邊距"),
                valueText = "${effective.pagePaddingDp} dp",
                value = effective.pagePaddingDp.toFloat(),
                valueRange = 8f..44f,
                steps = 8,
                overridden = isPoemOverrideMode && AppearanceField.PAGE_PADDING_DP in effective.overriddenFields,
                isTrad = isTrad,
                onValueChange = {
                    val snapped = ((it / 4f).roundToInt() * 4).coerceIn(8, 44)
                    onPagePaddingChange(snapped)
                },
            )

            if (isPoemOverrideMode && onResetOverrides != null) {
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onResetOverrides,
                    enabled = effective.overriddenFields.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = bi(
                            isTrad,
                            "重置本篇为全局默认",
                            "重置本篇為全局默認",
                        ),
                    )
                }
            }

            if (!isPoemOverrideMode && onOnlineWikiConsentChange != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bi(isTrad, "按需拉取维基百科简介", "按需拉取維基百科簡介"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = bi(
                                isTrad,
                                "默认纯离线；开启后仅在无本地缓存时按需拉取，可随时关闭",
                                "默認純離線；開啟後僅在無本地緩存時按需拉取，可隨時關閉",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = onlineWikiConsent,
                        onCheckedChange = onOnlineWikiConsentChange,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingLabel(
    title: String,
    overridden: Boolean,
    isTrad: Boolean,
    valueText: String? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (overridden) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = bi(isTrad, "已覆盖", "已覆蓋"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }
        Spacer(Modifier.weight(1f))
        if (valueText != null) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SliderSetting(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    overridden: Boolean,
    isTrad: Boolean,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SettingLabel(
            title = title,
            overridden = overridden,
            isTrad = isTrad,
            valueText = valueText,
        )
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
        )
    }
}
