package me.yuuhi39.shiika.ui.home

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import java.io.File
import kotlinx.coroutines.launch
import me.yuuhi39.shiika.data.FeaturedLineDetail
import me.yuuhi39.shiika.ui.common.bi
import me.yuuhi39.shiika.ui.reader.ShareCardRequest
import me.yuuhi39.shiika.ui.reader.ShareCardSheet
import me.yuuhi39.shiika.ui.theme.ResponsiveContentBox
import me.yuuhi39.shiika.ui.theme.ShiikaThemeExtras

// Intentionally fixed in Traditional Chinese regardless of global simplified/traditional preference.
internal const val FIXED_HOME_VERTICAL_TITLE = "拾葉"

@Composable
fun HomeScreen(
    isTrad: Boolean,
    cssTheme: String,
    activeFontFile: File?,
    onPoemClick: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var shareCardRequest by remember { mutableStateOf<ShareCardRequest?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        HomeScreenContent(
            state = state,
            isTrad = isTrad,
            onPoemClick = onPoemClick,
            onNextLine = viewModel::nextFeaturedLine,
            onOpenShareCard = { featured ->
                shareCardRequest = ShareCardRequest(
                    title = if (isTrad) featured.titleTrad else featured.titleSimp,
                    dynasty = if (isTrad) featured.dynastyNameTrad else featured.dynastyNameSimp,
                    author = if (isTrad) featured.authorNameTrad else featured.authorNameSimp,
                    bodyText = if (isTrad) featured.textTrad else featured.textSimp,
                    isExcerpt = true,
                    isTrad = isTrad,
                )
            },
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
        )
    }

    shareCardRequest?.let { req ->
        ShareCardSheet(
            request = req,
            cssTheme = cssTheme,
            fontFile = activeFontFile,
            onDismiss = { shareCardRequest = null },
            onSharePlainText = {
                sharePlainText(
                    context = context,
                    text = req.plainTextForShare(),
                    chooserTitle = bi(isTrad, "分享名句", "分享名句"),
                )
            },
            onError = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
        )
    }
}

@Composable
internal fun HomeScreenContent(
    state: HomeUiState,
    isTrad: Boolean,
    onPoemClick: (String) -> Unit,
    onNextLine: () -> Unit,
    onOpenShareCard: (FeaturedLineDetail) -> Unit,
) {
    val haptics = LocalHapticFeedback.current

    ResponsiveContentBox {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            // Fixed Traditional vertical title "拾葉" in top-left corner.
            Box(
                modifier = Modifier
                    .padding(top = 4.dp, start = 2.dp)
                    .semantics { contentDescription = FIXED_HOME_VERTICAL_TITLE },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FIXED_HOME_VERTICAL_TITLE.forEach { ch ->
                        Text(
                            text = ch.toString(),
                            fontFamily = ShiikaThemeExtras.wenKai,
                            fontSize = 26.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f, fill = true).heightIn(min = 24.dp))

            when {
                state.loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.dp)
                    }
                }

                state.featuredLine == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = bi(isTrad, "暂无可展示名句", "暫無可展示名句"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                else -> {
                    val featured = state.featuredLine
                    ShiikaFeaturedQuoteCard(
                        featured = featured,
                        isTrad = isTrad,
                        onOpenPoem = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onPoemClick(featured.poemId)
                        },
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.featuredLineCount > 1) {
                            HomeTextAction(
                                label = bi(isTrad, "换一句", "換一句"),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onNextLine()
                                },
                            )
                            ActionDot()
                        }
                        HomeTextAction(
                            label = bi(isTrad, "读全文", "讀全文"),
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPoemClick(featured.poemId)
                            },
                        )
                        ActionDot()
                        HomeTextAction(
                            label = bi(isTrad, "制笺", "製箋"),
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onOpenShareCard(featured)
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1.25f, fill = true).heightIn(min = 32.dp))
        }
    }
}

@Composable
private fun ShiikaFeaturedQuoteCard(
    featured: FeaturedLineDetail,
    isTrad: Boolean,
    onOpenPoem: () -> Unit,
) {
    val lineText = if (isTrad) featured.textTrad else featured.textSimp
    val titleText = if (isTrad) featured.titleTrad else featured.titleSimp
    val authorText = if (isTrad) featured.authorNameTrad else featured.authorNameSimp
    val columns = remember(lineText) { splitFeaturedLineColumns(lineText) }
    val verticalTitle = remember(titleText) {
        val codePoints = titleText.toUnicodeChars()
        if (codePoints.size > 10) codePoints.take(9) + "…" else codePoints
    }
    val sealChars = remember(authorText) {
        val codePoints = authorText.toUnicodeChars()
        if (codePoints.size > 4) codePoints.take(4) else codePoints
    }
    val openDesc = bi(
        isTrad,
        "拾葉名句：$lineText，出自$authorText《$titleText》，点击阅读原文",
        "拾葉名句：$lineText，出自$authorText《$titleText》，點擊閱讀原文",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.background)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(4.dp),
            )
            .semantics { contentDescription = openDesc }
            .clickable(onClick = onOpenPoem)
            .padding(4.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 300.dp)
                .border(
                    width = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(2.dp),
                )
                .padding(horizontal = 22.dp, vertical = 24.dp),
        ) {
            // Bottom-left: clickable 2dp vermilion author seal + vertical poem title.
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .clickable(onClick = onOpenPoem)
                    .padding(end = 6.dp, top = 6.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .border(
                            width = 0.9.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(2.dp),
                        )
                        .padding(horizontal = 5.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        sealChars.forEach { ch ->
                            Text(
                                text = ch,
                                fontFamily = ShiikaThemeExtras.wenKai,
                                fontSize = 11.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(bottom = 2.dp),
                ) {
                    verticalTitle.forEach { ch ->
                        Text(
                            text = ch,
                            fontFamily = ShiikaThemeExtras.wenKai,
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Right side: right-to-left vertical quote columns in WenKai.
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(start = 78.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.End),
                verticalAlignment = Alignment.Top,
            ) {
                columns.asReversed().forEach { colChars ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        colChars.forEach { ch ->
                            Text(
                                text = ch,
                                fontFamily = ShiikaThemeExtras.wenKai,
                                fontSize = 19.sp,
                                lineHeight = 25.sp,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTextAction(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 64.dp)
            .clickable(onClick = onClick)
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

@Composable
private fun ActionDot() {
    Text(
        text = "·",
        style = MaterialTheme.typography.labelMedium,
        color = ShiikaThemeExtras.colors.subtle,
    )
}

private fun sharePlainText(context: Context, text: String, chooserTitle: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
}

internal fun splitFeaturedLineColumns(
    text: String,
    maxCharsPerColumn: Int = 9,
    maxColumns: Int = 4,
): List<List<String>> {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return emptyList()

    val rawClauses = mutableListOf<String>()
    val current = StringBuilder()
    var i = 0
    while (i < trimmed.length) {
        val cp = trimmed.codePointAt(i)
        val ch = String(Character.toChars(cp))
        i += Character.charCount(cp)
        when (ch) {
            "\n", "\r", "，", "。", "；", "," -> {
                if (current.isNotEmpty()) {
                    rawClauses.add(current.toString())
                    current.setLength(0)
                }
            }
            "？", "！", "?", "!" -> {
                current.append(ch)
                if (current.isNotEmpty()) {
                    rawClauses.add(current.toString())
                    current.setLength(0)
                }
            }
            else -> current.append(ch)
        }
    }
    if (current.isNotEmpty()) {
        rawClauses.add(current.toString())
    }

    val columns = mutableListOf<List<String>>()
    for (clause in rawClauses) {
        val units = clause.trim().toUnicodeChars()
        if (units.isEmpty()) continue
        var start = 0
        while (start < units.size) {
            val end = (start + maxCharsPerColumn).coerceAtMost(units.size)
            columns.add(units.subList(start, end))
            start = end
        }
    }
    return if (columns.size <= maxColumns) {
        columns
    } else {
        val kept = columns.take(maxColumns).toMutableList()
        val last = kept.last()
        kept[kept.lastIndex] = if (last.size >= maxCharsPerColumn) {
            last.dropLast(1) + "…"
        } else {
            last + "…"
        }
        kept
    }
}

private fun String.toUnicodeChars(): List<String> = buildList {
    var i = 0
    while (i < length) {
        val cp = codePointAt(i)
        add(String(Character.toChars(cp)))
        i += Character.charCount(cp)
    }
}
