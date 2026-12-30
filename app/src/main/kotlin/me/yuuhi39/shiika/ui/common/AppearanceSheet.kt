package me.yuuhi39.shiika.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt
import me.yuuhi39.shiika.prosody.RhymeSystem
import me.yuuhi39.shiika.settings.AppearanceField
import me.yuuhi39.shiika.settings.EffectiveAppearance
import me.yuuhi39.shiika.settings.ReaderTheme
import me.yuuhi39.shiika.settings.ScriptMode
import me.yuuhi39.shiika.settings.WritingMode
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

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
    prosodyEnabled: Boolean? = null,
    prosodyRhymeSystem: RhymeSystem? = null,
    prosodyRecommended: Boolean = false,
    prosodySummary: String? = null,
    onProsodyEnabledChange: ((Boolean) -> Unit)? = null,
    onProsodyRhymeSystemChange: ((RhymeSystem) -> Unit)? = null,
) {
    val isTrad = effective.isTrad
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
                                "未修改项实时继承全局默认；仅保存本篇覆盖项",
                                "未修改項實時繼承全局默認；僅保存本篇覆蓋項",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            SettingLabel(
                title = bi(isTrad, "排版方向", "排版方向"),
                overridden = isPoemOverrideMode && AppearanceField.WRITING_MODE in effective.overriddenFields,
                isTrad = isTrad,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WritingMode.entries.forEach { mode ->
                    SegmentedOption(
                        label = writingModeLabel(mode, isTrad),
                        selected = effective.writingMode == mode,
                        onClick = { onWritingModeChange(mode) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            SettingLabel(
                title = bi(isTrad, "简繁显示", "簡繁顯示"),
                overridden = isPoemOverrideMode && AppearanceField.SCRIPT_MODE in effective.overriddenFields,
                isTrad = isTrad,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SegmentedOption(
                    label = bi(isTrad, "简体", "簡體"),
                    selected = effective.scriptMode == ScriptMode.SIMP,
                    onClick = { onScriptModeChange(ScriptMode.SIMP) },
                    modifier = Modifier.weight(1f),
                )
                SegmentedOption(
                    label = bi(isTrad, "繁体", "繁體"),
                    selected = effective.scriptMode == ScriptMode.TRAD,
                    onClick = { onScriptModeChange(ScriptMode.TRAD) },
                    modifier = Modifier.weight(1f),
                )
            }

            SettingLabel(
                title = bi(isTrad, "阅读主题", "閱讀主題"),
                overridden = isPoemOverrideMode && AppearanceField.READER_THEME in effective.overriddenFields,
                isTrad = isTrad,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReaderTheme.entries.forEach { theme ->
                    SegmentedOption(
                        label = readerThemeLabel(theme, isTrad),
                        selected = effective.readerTheme == theme,
                        onClick = { onThemeChange(theme) },
                    )
                }
            }

            SliderSetting(
                title = bi(isTrad, "字号", "字號"),
                valueText = bi(isTrad, "${effective.fontSizeSp.roundToInt()} 号", "${effective.fontSizeSp.roundToInt()} 號"),
                value = effective.fontSizeSp,
                valueRange = 14f..34f,
                steps = 19,
                overridden = isPoemOverrideMode && AppearanceField.FONT_SIZE_SP in effective.overriddenFields,
                isTrad = isTrad,
                onValueChange = { onFontSizeChange(it.roundToInt().toFloat()) },
            )

            SliderSetting(
                title = bi(isTrad, "行距", "行距"),
                valueText = String.format(Locale.CHINA, "%.2f 倍", effective.lineHeightMultiplier),
                value = effective.lineHeightMultiplier,
                valueRange = 1.4f..2.6f,
                steps = 23,
                overridden = isPoemOverrideMode && AppearanceField.LINE_HEIGHT_MULTIPLIER in effective.overriddenFields,
                isTrad = isTrad,
                onValueChange = {
                    val snapped = (it * 20f).roundToInt() / 20f
                    onLineHeightChange(snapped)
                },
            )

            SliderSetting(
                title = bi(isTrad, "字距", "字距"),
                valueText = String.format(Locale.CHINA, "%.2f 倍", effective.letterSpacingEm),
                value = effective.letterSpacingEm,
                valueRange = 0f..0.25f,
                steps = 24,
                overridden = isPoemOverrideMode && AppearanceField.LETTER_SPACING_EM in effective.overriddenFields,
                isTrad = isTrad,
                onValueChange = {
                    val snapped = (it * 100f).roundToInt() / 100f
                    onLetterSpacingChange(snapped)
                },
            )

            SliderSetting(
                title = bi(isTrad, "页边距", "頁邊距"),
                valueText = "${effective.pagePaddingDp}",
                value = effective.pagePaddingDp.toFloat(),
                valueRange = 12f..44f,
                steps = 7,
                overridden = isPoemOverrideMode && AppearanceField.PAGE_PADDING_DP in effective.overriddenFields,
                isTrad = isTrad,
                onValueChange = {
                    val snapped = ((it / 4f).roundToInt() * 4).coerceIn(12, 44)
                    onPagePaddingChange(snapped)
                },
            )

            if (isPoemOverrideMode &&
                prosodyEnabled != null &&
                prosodyRhymeSystem != null &&
                onProsodyEnabledChange != null &&
                onProsodyRhymeSystemChange != null
            ) {
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = bi(isTrad, "格律标注", "格律標註"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (AppearanceField.PROSODY_ENABLED in effective.overriddenFields) {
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
                        }
                        val sub = when {
                            prosodyEnabled && !prosodySummary.isNullOrBlank() -> prosodySummary
                            !prosodyRecommended -> bi(
                                isTrad,
                                "此体裁默认关闭，可按需手动开启逐字平仄",
                                "此體裁默認關閉，可按需手動開啟逐字平仄",
                            )
                            else -> bi(
                                isTrad,
                                "极轻角标点标注平仄与韵脚，不改变正文字色",
                                "極輕角標點標註平仄與韻腳，不改變正文字色",
                            )
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = prosodyEnabled,
                        onCheckedChange = onProsodyEnabledChange,
                    )
                }

                if (prosodyEnabled) {
                    SettingLabel(
                        title = bi(isTrad, "韵书选择", "韻書選擇"),
                        overridden = AppearanceField.RHYME_SYSTEM in effective.overriddenFields,
                        isTrad = isTrad,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RhymeSystem.entries.forEach { system ->
                            SegmentedOption(
                                label = rhymeSystemLabel(system, isTrad),
                                selected = prosodyRhymeSystem == system,
                                onClick = { onProsodyRhymeSystemChange(system) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    ProsodyLegendRow(cssTheme = effective.cssTheme, isTrad = isTrad)
                }
            }

            if (isPoemOverrideMode && onResetOverrides != null) {
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onResetOverrides,
                    enabled = effective.overriddenFields.isNotEmpty(),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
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
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bi(isTrad, "联网功能授权", "聯網功能授權"),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = bi(
                                isTrad,
                                "默认纯离线；开启后仅在作者百科、扩展包下载或远程同步时按需联网，可随时关闭",
                                "默認純離線；開啟後僅在作者百科、擴展包下載或遠程同步時按需聯網，可隨時關閉",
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
private fun SegmentedOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .background(
                color = if (selected) ShiikaThemeExtras.colors.accentSoft else MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(8.dp),
            )
            .border(
                width = if (selected) 0.9.dp else 0.5.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProsodyLegendRow(
    cssTheme: String,
    isTrad: Boolean,
) {
    val pingColor = when (cssTheme) {
        "eye_care" -> Color(0xFF3C666E)
        "dark" -> Color(0xFF7FA7B0)
        else -> Color(0xFF4B7078)
    }
    val zeColor = when (cssTheme) {
        "eye_care" -> Color(0xFF7B6B58)
        "dark" -> Color(0xFFADA08F)
        else -> Color(0xFF8C7762)
    }
    val bothColor = when (cssTheme) {
        "eye_care" -> Color(0x998F3E35)
        "dark" -> Color(0xADCE7368)
        else -> Color(0x94A23B32)
    }
    val rhymeColor = when (cssTheme) {
        "eye_care" -> Color(0xD68F3E35)
        "dark" -> Color(0xE0CE7368)
        else -> Color(0xD6A23B32)
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
    ) {
        ProsodyLegendItem(color = pingColor, hollow = false, label = bi(isTrad, "平声", "平聲"))
        ProsodyLegendItem(color = zeColor, hollow = false, label = bi(isTrad, "仄声", "仄聲"))
        ProsodyLegendItem(color = bothColor, hollow = true, label = bi(isTrad, "古多音", "古多音"))
        ProsodyLegendItem(color = rhymeColor, hollow = false, label = bi(isTrad, "韵脚", "韻腳"))
    }
}

@Composable
private fun ProsodyLegendItem(
    color: Color,
    hollow: Boolean,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Canvas(modifier = Modifier.size(7.dp)) {
            if (hollow) {
                drawCircle(
                    color = color,
                    radius = size.minDimension / 2f - 0.8.dp.toPx(),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
            } else {
                drawCircle(color = color, radius = size.minDimension / 2f)
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
