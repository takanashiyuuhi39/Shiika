package me.yuuhi39.shiika.ui.profile

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import java.util.Locale
import kotlin.math.roundToInt
import me.yuuhi39.shiika.data.FontInfo
import me.yuuhi39.shiika.settings.GlobalAppearance
import me.yuuhi39.shiika.settings.ReaderTheme
import me.yuuhi39.shiika.settings.ScriptMode
import me.yuuhi39.shiika.settings.WritingMode
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.common.readerThemeLabel
import me.yuuhi39.shiika.ui.common.writingModeLabel
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

@Composable
fun PreferencesScreen(
    isTrad: Boolean,
    onBack: () -> Unit,
    viewModel: PreferencesViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val appearance by viewModel.globalAppearance.collectAsState()
    val customFonts by viewModel.customFonts.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.notices.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val importFontLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val name = queryDisplayName(context, uri)
                ?: bi(isTrad, "自定义字体", "自定義字體")
            viewModel.importFont(name, isTrad) {
                context.contentResolver.openInputStream(uri)
            }
        }
    }

    PreferencesScreenContent(
        isTrad = isTrad,
        appearance = appearance,
        defaultFont = viewModel.defaultFont,
        customFonts = customFonts,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onThemeChange = viewModel::setTheme,
        onScriptModeChange = viewModel::setScriptMode,
        onWritingModeChange = viewModel::setWritingMode,
        onFontSizeChange = viewModel::setFontSizeSp,
        onLineHeightChange = viewModel::setLineHeightMultiplier,
        onLetterSpacingChange = viewModel::setLetterSpacingEm,
        onPagePaddingChange = viewModel::setPagePaddingDp,
        onShowPingZeChange = viewModel::setDefaultShowPingZe,
        onShowRhymeChange = viewModel::setDefaultShowRhyme,
        onSelectFont = { id -> viewModel.selectFont(id, isTrad) },
        onImportFont = { importFontLauncher.launch(arrayOf("*/*")) },
        onDeleteFont = { id -> viewModel.deleteFont(id, isTrad) },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PreferencesScreenContent(
    isTrad: Boolean,
    appearance: GlobalAppearance,
    defaultFont: FontInfo,
    customFonts: List<FontInfo>,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onBack: () -> Unit,
    onThemeChange: (ReaderTheme) -> Unit,
    onScriptModeChange: (ScriptMode) -> Unit,
    onWritingModeChange: (WritingMode) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onLetterSpacingChange: (Float) -> Unit,
    onPagePaddingChange: (Int) -> Unit,
    onShowPingZeChange: (Boolean) -> Unit,
    onShowRhymeChange: (Boolean) -> Unit,
    onSelectFont: (String) -> Unit,
    onImportFont: () -> Unit,
    onDeleteFont: (String) -> Unit,
) {
    var deleteFontTarget by remember { mutableStateOf<FontInfo?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = bi(isTrad, "偏好管理", "偏好管理"),
                        style = MaterialTheme.typography.titleLarge,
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
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                // 1. Paper theme, script & writing mode
                item(key = "display") {
                    PrefSection(title = bi(isTrad, "显示与排版", "顯示與排版")) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text(
                                text = bi(isTrad, "主题纸色", "主題紙色"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ReaderTheme.entries.forEach { theme ->
                                    PrefSegment(
                                        label = readerThemeLabel(theme, isTrad),
                                        selected = appearance.readerTheme == theme,
                                        onClick = { onThemeChange(theme) },
                                    )
                                }
                            }

                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                            Text(
                                text = bi(isTrad, "简繁切换", "簡繁切換"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PrefSegment(
                                    label = bi(isTrad, "简体", "簡體"),
                                    selected = appearance.scriptMode == ScriptMode.SIMP,
                                    onClick = { onScriptModeChange(ScriptMode.SIMP) },
                                    modifier = Modifier.weight(1f),
                                )
                                PrefSegment(
                                    label = bi(isTrad, "繁体", "繁體"),
                                    selected = appearance.scriptMode == ScriptMode.TRAD,
                                    onClick = { onScriptModeChange(ScriptMode.TRAD) },
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                            Text(
                                text = bi(isTrad, "默认横竖排", "默認橫直排"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                WritingMode.entries.forEach { mode ->
                                    PrefSegment(
                                        label = writingModeLabel(mode, isTrad),
                                        selected = appearance.writingMode == mode,
                                        onClick = { onWritingModeChange(mode) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Typography sliders
                item(key = "typography") {
                    PrefSection(title = bi(isTrad, "默认字号与间距", "默認字號與間距")) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PrefSlider(
                                title = bi(isTrad, "字号", "字號"),
                                valueText = bi(
                                    isTrad,
                                    "${appearance.fontSizeSp.roundToInt()} 号",
                                    "${appearance.fontSizeSp.roundToInt()} 號",
                                ),
                                value = appearance.fontSizeSp,
                                valueRange = 14f..34f,
                                steps = 19,
                                onValueChange = { onFontSizeChange(it.roundToInt().toFloat()) },
                            )
                            PrefSlider(
                                title = bi(isTrad, "行距", "行距"),
                                valueText = String.format(Locale.CHINA, "%.2f 倍", appearance.lineHeightMultiplier),
                                value = appearance.lineHeightMultiplier,
                                valueRange = 1.4f..2.6f,
                                steps = 23,
                                onValueChange = { onLineHeightChange((it * 20f).roundToInt() / 20f) },
                            )
                            PrefSlider(
                                title = bi(isTrad, "字距", "字距"),
                                valueText = String.format(Locale.CHINA, "%.2f 倍", appearance.letterSpacingEm),
                                value = appearance.letterSpacingEm,
                                valueRange = 0f..0.25f,
                                steps = 24,
                                onValueChange = { onLetterSpacingChange((it * 100f).roundToInt() / 100f) },
                            )
                            PrefSlider(
                                title = bi(isTrad, "页边距", "頁邊距"),
                                valueText = "${appearance.pagePaddingDp}",
                                value = appearance.pagePaddingDp.toFloat(),
                                valueRange = 12f..44f,
                                steps = 7,
                                onValueChange = { onPagePaddingChange(((it / 4f).roundToInt() * 4).coerceIn(12, 44)) },
                            )
                        }
                    }
                }

                // 3. Default prosody switches (independent, both default false)
                item(key = "prosody_defaults") {
                    PrefSection(title = bi(isTrad, "默认格律标注", "默認格律標註")) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                            PrefSwitchRow(
                                title = bi(isTrad, "平仄", "平仄"),
                                description = bi(
                                    isTrad,
                                    "默认关闭；开启后在正文显示平仄与古多音角标点",
                                    "默認關閉；開啟後在正文顯示平仄與古多音角標點",
                                ),
                                checked = appearance.showPingZe,
                                onCheckedChange = onShowPingZeChange,
                            )
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            PrefSwitchRow(
                                title = bi(isTrad, "韵脚", "韻腳"),
                                description = bi(
                                    isTrad,
                                    "默认关闭；开启后以细朱点标出句末押韵字",
                                    "默認關閉；開啟後以細朱點標出句末押韻字",
                                ),
                                checked = appearance.showRhyme,
                                onCheckedChange = onShowRhymeChange,
                            )
                        }
                    }
                }

                // 4. Fonts & custom font import
                item(key = "fonts") {
                    PrefSection(title = bi(isTrad, "字体", "字體")) {
                        val effectiveId = if (
                            appearance.fontId == "default" || customFonts.any { it.id == appearance.fontId }
                        ) {
                            appearance.fontId
                        } else {
                            "default"
                        }
                        PrefFontRow(
                            font = defaultFont,
                            selected = effectiveId == "default",
                            isTrad = isTrad,
                            onSelect = { onSelectFont("default") },
                            onDelete = null,
                        )
                        customFonts.forEach { font ->
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                            PrefFontRow(
                                font = font,
                                selected = effectiveId == font.id,
                                isTrad = isTrad,
                                onSelect = { onSelectFont(font.id) },
                                onDelete = { deleteFontTarget = font },
                            )
                        }
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onImportFont,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                            ) {
                                Text(bi(isTrad, "导入本地字体文件", "導入本地字體文件"))
                            }
                            Text(
                                text = bi(
                                    isTrad,
                                    "支持常见字库文件（上限 40 兆字节），切换后原生界面、正文与诗笺同步生效。",
                                    "支持常見字庫文件（上限 40 兆字節），切換後原生界面、正文與詩箋同步生效。",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = ShiikaThemeExtras.colors.subtle,
                            )
                        }
                    }
                }
            }
        }
    }

    deleteFontTarget?.let { font ->
        AlertDialog(
            onDismissRequest = { deleteFontTarget = null },
            title = { Text(bi(isTrad, "删除自定义字体", "刪除自定義字體")) },
            text = {
                Text(
                    bi(
                        isTrad,
                        "确定删除「${font.displayName}」？若为当前生效字体，将自动回退至霞鹜文楷。",
                        "確定刪除「${font.displayName}」？若為當前生效字體，將自動回退至霞鶩文楷。",
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteFontTarget = null
                        onDeleteFont(font.id)
                    },
                ) {
                    Text(bi(isTrad, "删除", "刪除"), color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteFontTarget = null }) {
                    Text(bi(isTrad, "取消", "取消"))
                }
            },
        )
    }
}

@Composable
private fun PrefSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun PrefSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .background(
                color = if (selected) {
                    ShiikaThemeExtras.colors.accentSoft
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLowest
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
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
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
    }
}

@Composable
private fun PrefSlider(
    title: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
        )
    }
}

@Composable
private fun PrefSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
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
private fun PrefFontRow(
    font: FontInfo,
    selected: Boolean,
    isTrad: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onSelect)
            .padding(start = 16.dp, end = if (onDelete != null) 4.dp else 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .border(
                    width = if (selected) 4.5.dp else 1.2.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                    shape = CircleShape,
                ),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = font.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (font.builtIn) {
                    bi(isTrad, "内置默认", "內置默認")
                } else {
                    bi(isTrad, "已导入", "已導入")
                },
                style = MaterialTheme.typography.bodySmall,
                color = ShiikaThemeExtras.colors.subtle,
            )
        }
        if (onDelete != null) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.semantics {
                    contentDescription = bi(isTrad, "删除字体${font.displayName}", "刪除字體${font.displayName}")
                },
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
}.getOrNull()
