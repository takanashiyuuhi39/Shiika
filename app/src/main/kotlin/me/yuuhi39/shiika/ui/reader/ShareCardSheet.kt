package me.yuuhi39.shiika.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

@Composable
fun ShareCardSheet(
    request: ShareCardRequest,
    cssTheme: String,
    onDismiss: () -> Unit,
    onSharePlainText: () -> Unit,
    onError: (String) -> Unit,
    fontFile: File? = null,
) {
    val templateState = remember { mutableStateOf(ShareCardTemplate.VERTICAL_3_4) }
    val pageIndexState = remember { mutableIntStateOf(0) }
    ShareCardSheetInternal(
        request = request,
        cssTheme = cssTheme,
        templateState = templateState,
        pageIndexState = pageIndexState,
        onDismiss = onDismiss,
        onSharePlainText = onSharePlainText,
        onError = onError,
        onPreviewRendered = null,
        fontFile = fontFile,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShareCardSheetInternal(
    request: ShareCardRequest,
    cssTheme: String,
    templateState: MutableState<ShareCardTemplate>,
    pageIndexState: MutableIntState,
    onDismiss: () -> Unit,
    onSharePlainText: () -> Unit,
    onError: (String) -> Unit,
    onPreviewRendered: ((ImageBitmap) -> Unit)? = null,
    fontFile: File? = null,
) {
    val context = LocalContext.current
    val isTrad = request.isTrad
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var template by templateState
    var pageIndex by pageIndexState
    var exporting by remember { mutableStateOf(false) }

    val typeface = remember(context, fontFile?.absolutePath, fontFile?.lastModified(), fontFile?.length()) {
        ShareCardRenderer.loadTypeface(context, fontFile)
    }
    val palette = remember(cssTheme) { ShareCardPalette.forCssTheme(cssTheme) }
    val pages = remember(request, template, typeface) {
        ShareCardRenderer.paginate(request, template, typeface)
    }

    LaunchedEffect(pages.size) {
        if (pageIndex >= pages.size) pageIndex = 0
    }

    // Let Compose and ART GC (NativeAllocationRegistry on API 26+) manage the preview bitmap lifecycle.
    var previewImage by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(request, template, pageIndex, cssTheme, pages) {
        val safeIndex = pageIndex.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
        val rendered = withContext(Dispatchers.Default) {
            ShareCardRenderer.renderPageBitmap(
                request = request,
                page = pages[safeIndex],
                pageIndex = safeIndex,
                totalPages = pages.size,
                template = template,
                palette = palette,
                typeface = typeface,
                scale = 0.5f,
            ).asImageBitmap()
        }
        previewImage = rendered
        onPreviewRendered?.invoke(rendered)
    }

    DisposableEffect(Unit) {
        onDispose {
            previewImage = null
        }
    }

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
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (request.isExcerpt) {
                            bi(isTrad, "分享选段诗笺", "分享選段詩箋")
                        } else {
                            bi(isTrad, "分享诗笺", "分享詩箋")
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (pages.size > 1) {
                        Text(
                            text = bi(
                                isTrad,
                                "长篇已自动切分为 ${pages.size} 页，导出时逐页生成",
                                "長篇已自動切分為 ${pages.size} 頁，導出時逐頁生成",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            // Live paginated preview card
            val aspect = template.widthPx.toFloat() / template.heightPx.toFloat()
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier
                        .heightIn(max = 340.dp)
                        .aspectRatio(aspect),
                ) {
                    val image = previewImage
                    if (image != null) {
                        Image(
                            bitmap = image,
                            contentDescription = bi(isTrad, "诗笺预览", "詩箋預覽"),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                        }
                    }
                }
            }

            if (pages.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PageStepButton(
                        label = bi(isTrad, "上一页", "上一頁"),
                        enabled = pageIndex > 0,
                        onClick = { pageIndex = (pageIndex - 1).coerceAtLeast(0) },
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = "${pageIndex + 1} / ${pages.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(16.dp))
                    PageStepButton(
                        label = bi(isTrad, "下一页", "下一頁"),
                        enabled = pageIndex < pages.lastIndex,
                        onClick = { pageIndex = (pageIndex + 1).coerceAtMost(pages.lastIndex) },
                    )
                }
            }

            // Template options
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TemplateOption(
                    label = bi(isTrad, "竖排书笺", "直排書箋"),
                    selected = template == ShareCardTemplate.VERTICAL_3_4,
                    onClick = {
                        template = ShareCardTemplate.VERTICAL_3_4
                        pageIndex = 0
                    },
                    modifier = Modifier.weight(1f),
                )
                TemplateOption(
                    label = bi(isTrad, "横排书笺", "橫排書箋"),
                    selected = template == ShareCardTemplate.HORIZONTAL_3_4,
                    onClick = {
                        template = ShareCardTemplate.HORIZONTAL_3_4
                        pageIndex = 0
                    },
                    modifier = Modifier.weight(1f),
                )
                TemplateOption(
                    label = bi(isTrad, "横排长笺", "橫排長箋"),
                    selected = template == ShareCardTemplate.HORIZONTAL_9_16,
                    onClick = {
                        template = ShareCardTemplate.HORIZONTAL_9_16
                        pageIndex = 0
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            // Action buttons: Plain text share + Export & share image(s)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSharePlainText()
                    },
                    enabled = !exporting,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(bi(isTrad, "纯文本分享", "純文本分享"))
                }
                Button(
                    onClick = {
                        if (exporting) return@Button
                        exporting = true
                        scope.launch {
                            val result = runCatching {
                                withContext(Dispatchers.IO) {
                                    ShareCardRenderer.exportPagesToCache(
                                        context = context,
                                        request = request,
                                        template = template,
                                        cssTheme = cssTheme,
                                        fontFile = fontFile,
                                    )
                                }
                            }
                            exporting = false
                            result.onSuccess { files ->
                                if (files.isEmpty()) {
                                    onError(bi(isTrad, "生成诗笺失败", "生成詩箋失敗"))
                                } else {
                                    val chooser = ShareCardRenderer.buildShareIntent(
                                        context = context,
                                        files = files,
                                        chooserTitle = bi(isTrad, "分享诗笺", "分享詩箋"),
                                    )
                                    onDismiss()
                                    context.startActivity(chooser)
                                }
                            }.onFailure {
                                onError(bi(isTrad, "导出诗笺失败，请重试", "導出詩箋失敗，請重試"))
                            }
                        }
                    },
                    enabled = !exporting,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .weight(1.2f)
                        .heightIn(min = 48.dp),
                ) {
                    if (exporting) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        Text(
                            text = if (pages.size > 1) {
                                bi(isTrad, "分享全部 ${pages.size} 张", "分享全部 ${pages.size} 張")
                            } else {
                                bi(isTrad, "分享诗笺图片", "分享詩箋圖片")
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(8.dp))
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
            .padding(horizontal = 8.dp, vertical = 8.dp),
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
private fun PageStepButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
