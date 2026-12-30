package me.yuuhi39.shiika.ui.reader

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import me.yuuhi39.shiika.ui.common.bi

enum class ShareCardTemplate(
    val widthPx: Int,
    val heightPx: Int,
    val isVertical: Boolean,
) {
    VERTICAL_3_4(1080, 1440, true),
    HORIZONTAL_3_4(1080, 1440, false),
    HORIZONTAL_9_16(1080, 1920, false),
}

data class ShareCardRequest(
    val title: String,
    val dynasty: String,
    val author: String,
    val bodyText: String,
    val isExcerpt: Boolean = false,
    val isTrad: Boolean = false,
) {
    fun plainTextForShare(): String = if (isExcerpt) {
        "「${bodyText.trim()}」\n—— ${dynasty}·${author}《${title}》"
    } else {
        "$title\n$dynasty · $author\n\n${bodyText.trim()}"
    }
}

data class ShareCardPage(
    val units: List<String>,
    val isFirstPage: Boolean,
)

data class ShareCardPalette(
    val background: Int,
    val text: Int,
    val muted: Int,
    val subtle: Int,
    val accent: Int,
    val border: Int,
    val borderFrame: Int,
) {
    companion object {
        fun forCssTheme(cssTheme: String): ShareCardPalette = when (cssTheme) {
            "eye_care" -> ShareCardPalette(
                background = Color.parseColor("#ECF2EC"),
                text = Color.parseColor("#1C261F"),
                muted = Color.parseColor("#506155"),
                subtle = Color.parseColor("#7B8D80"),
                accent = Color.parseColor("#8F3E35"),
                border = Color.parseColor("#CEDBD0"),
                borderFrame = Color.parseColor("#B4C5B7"),
            )
            "dark" -> ShareCardPalette(
                background = Color.parseColor("#161617"),
                text = Color.parseColor("#E6E2D9"),
                muted = Color.parseColor("#9D988E"),
                subtle = Color.parseColor("#6E6A63"),
                accent = Color.parseColor("#CE7368"),
                border = Color.parseColor("#2B2B2E"),
                borderFrame = Color.parseColor("#3D3B37"),
            )
            else -> ShareCardPalette(
                background = Color.parseColor("#FAF8F4"),
                text = Color.parseColor("#1E1E1C"),
                muted = Color.parseColor("#6A665F"),
                subtle = Color.parseColor("#979288"),
                accent = Color.parseColor("#A23B32"),
                border = Color.parseColor("#E5E0D6"),
                borderFrame = Color.parseColor("#CFC7B8"),
            )
        }
    }
}

object ShareCardRenderer {
    const val MAX_BITMAP_WIDTH = 1080
    const val MAX_BITMAP_HEIGHT = 1920
    private const val SHARE_CARDS_DIR = "share_cards"
    private const val WENKAI_ASSET_PATH = "fonts/LXGWWenKai-Regular.ttf"
    private val CLOSING_PUNCTUATION = setOf('，', '。', '？', '！', '；', '：', '、', '》', '」', '』', '）', ',', '.', '?', '!', ';', ':')

    @Volatile
    private var cachedTypeface: Typeface? = null
    private val customTypefaceCache = java.util.concurrent.ConcurrentHashMap<String, Typeface>()

    fun loadWenKaiTypeface(context: Context): Typeface {
        cachedTypeface?.let { return it }
        val loaded = runCatching {
            Typeface.createFromAsset(context.applicationContext.assets, WENKAI_ASSET_PATH)
        }.getOrDefault(Typeface.SERIF)
        cachedTypeface = loaded
        return loaded
    }

    fun loadTypeface(context: Context, fontFile: File?): Typeface {
        if (fontFile == null || !fontFile.isFile) {
            return loadWenKaiTypeface(context)
        }
        val key = "${fontFile.absolutePath}|${fontFile.lastModified()}|${fontFile.length()}"
        customTypefaceCache[key]?.let { return it }
        val loaded = runCatching {
            Typeface.Builder(fontFile).build()
        }.getOrNull() ?: return loadWenKaiTypeface(context)
        customTypefaceCache[key] = loaded
        return loaded
    }

    fun paginate(
        request: ShareCardRequest,
        template: ShareCardTemplate,
        typeface: Typeface = Typeface.SERIF,
    ): List<ShareCardPage> {
        val rawParagraphs = request.bodyText
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf("") }

        return if (template.isVertical) {
            paginateVertical(rawParagraphs)
        } else {
            paginateHorizontal(rawParagraphs, template, typeface)
        }
    }

    private fun paginateVertical(paragraphs: List<String>): List<ShareCardPage> {
        val totalCodePoints = paragraphs.sumOf { it.codePointCount(0, it.length) }
        val compact = totalCodePoints > 72
        val maxCharsPerColumn = if (compact) 18 else 15
        val maxColumnsPerPage = if (compact) 8 else 6

        val columns = mutableListOf<String>()
        paragraphs.forEachIndexed { paraIndex, paragraph ->
            val wrapped = wrapVerticalParagraph(paragraph, maxCharsPerColumn)
            columns.addAll(wrapped)
            // Keep a narrow breathing column between multi-stanza paragraphs when helpful on long texts.
            if (paraIndex < paragraphs.lastIndex && paragraphs.size in 2..4 && wrapped.size >= 2) {
                columns.add("")
            }
        }
        if (columns.isEmpty()) columns.add("")

        val pages = mutableListOf<ShareCardPage>()
        var cursor = 0
        while (cursor < columns.size) {
            // Avoid starting a page with a blank separator column.
            while (cursor < columns.size && columns[cursor].isEmpty()) {
                cursor++
            }
            if (cursor >= columns.size) break
            val end = (cursor + maxColumnsPerPage).coerceAtMost(columns.size)
            val slice = columns.subList(cursor, end).dropLastWhile { it.isEmpty() }
            if (slice.isNotEmpty()) {
                pages.add(ShareCardPage(units = slice, isFirstPage = pages.isEmpty()))
            }
            cursor = end
        }
        return pages.ifEmpty { listOf(ShareCardPage(units = listOf(""), isFirstPage = true)) }
    }

    private fun wrapVerticalParagraph(paragraph: String, maxCharsPerCol: Int): List<String> {
        val chars = paragraph.toCodePointStrings()
        if (chars.isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        var index = 0
        while (index < chars.size) {
            var end = (index + maxCharsPerCol).coerceAtMost(chars.size)
            // Avoid stranding a single closing punctuation mark at the top of the next column.
            if (end < chars.size && chars[end].length == 1 && chars[end][0] in CLOSING_PUNCTUATION) {
                if (end - index < maxCharsPerCol + 1) {
                    end += 1
                }
            }
            result.add(chars.subList(index, end).joinToString(""))
            index = end
        }
        return result
    }

    private fun paginateHorizontal(
        paragraphs: List<String>,
        template: ShareCardTemplate,
        typeface: Typeface,
    ): List<ShareCardPage> {
        val totalCodePoints = paragraphs.sumOf { it.codePointCount(0, it.length) }
        val fontSize = if (totalCodePoints <= 120) 46f else 42f
        val lineHeight = fontSize * 1.92f
        val maxLineWidth = 816f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = fontSize
        }

        val allLines = mutableListOf<String>()
        paragraphs.forEachIndexed { idx, para ->
            val wrapped = wrapHorizontalParagraph(para, paint, maxLineWidth)
            allLines.addAll(wrapped)
            if (idx < paragraphs.lastIndex) {
                allLines.add("")
            }
        }
        if (allLines.isEmpty()) allLines.add("")

        val innerTop = 144f
        val innerBottom = template.heightPx - 144f
        val footerReserve = 128f
        val firstPageHeaderReserve = 176f
        val laterPageHeaderReserve = 78f

        val firstPageCapacity = max(1, ((innerBottom - footerReserve - (innerTop + firstPageHeaderReserve)) / lineHeight).toInt())
        val laterPageCapacity = max(1, ((innerBottom - footerReserve - (innerTop + laterPageHeaderReserve)) / lineHeight).toInt())

        val pages = mutableListOf<ShareCardPage>()
        var cursor = 0
        while (cursor < allLines.size) {
            while (cursor < allLines.size && allLines[cursor].isEmpty()) {
                cursor++
            }
            if (cursor >= allLines.size) break
            val capacity = if (pages.isEmpty()) firstPageCapacity else laterPageCapacity
            val end = (cursor + capacity).coerceAtMost(allLines.size)
            val slice = allLines.subList(cursor, end).dropLastWhile { it.isEmpty() }
            if (slice.isNotEmpty()) {
                pages.add(ShareCardPage(units = slice, isFirstPage = pages.isEmpty()))
            }
            cursor = end
        }
        return pages.ifEmpty { listOf(ShareCardPage(units = listOf(""), isFirstPage = true)) }
    }

    private fun wrapHorizontalParagraph(
        paragraph: String,
        paint: Paint,
        maxWidthPx: Float,
    ): List<String> {
        val chars = paragraph.toCodePointStrings()
        if (chars.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        val line = StringBuilder()
        var i = 0
        while (i < chars.size) {
            val next = chars[i]
            val candidate = line.toString() + next
            if (line.isNotEmpty() && paint.measureText(candidate) > maxWidthPx) {
                if (next.length == 1 && next[0] in CLOSING_PUNCTUATION && paint.measureText(candidate) <= maxWidthPx + paint.textSize * 0.65f) {
                    line.append(next)
                    lines.add(line.toString())
                    line.setLength(0)
                    i++
                } else {
                    lines.add(line.toString())
                    line.setLength(0)
                }
            } else {
                line.append(next)
                i++
            }
        }
        if (line.isNotEmpty()) {
            lines.add(line.toString())
        }
        return lines
    }

    fun renderPageBitmap(
        request: ShareCardRequest,
        page: ShareCardPage,
        pageIndex: Int,
        totalPages: Int,
        template: ShareCardTemplate,
        palette: ShareCardPalette,
        typeface: Typeface,
        scale: Float = 1f,
    ): Bitmap {
        val clampedScale = scale.coerceIn(0.25f, 1f)
        val outWidth = (template.widthPx * clampedScale).roundToInt().coerceIn(1, MAX_BITMAP_WIDTH)
        val outHeight = (template.heightPx * clampedScale).roundToInt().coerceIn(1, MAX_BITMAP_HEIGHT)

        val bitmap = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(outWidth.toFloat() / template.widthPx, outHeight.toFloat() / template.heightPx)

        val width = template.widthPx.toFloat()
        val height = template.heightPx.toFloat()

        // 1. Solid paper background
        canvas.drawColor(palette.background)

        // 2. Fine double-line frame (4dp outer radius = 12px, 3dp inset = 9px, 2dp inner radius = 6px)
        val outerMargin = 54f
        val outerRect = RectF(outerMargin, outerMargin, width - outerMargin, height - 74f)
        val outerStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = palette.borderFrame
        }
        canvas.drawRoundRect(outerRect, 12f, 12f, outerStrokePaint)

        val innerRect = RectF(
            outerRect.left + 9f,
            outerRect.top + 9f,
            outerRect.right - 9f,
            outerRect.bottom - 9f,
        )
        val innerStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = palette.border
        }
        canvas.drawRoundRect(innerRect, 6f, 6f, innerStrokePaint)

        // 3. Body & colophon
        if (template.isVertical) {
            drawVerticalPage(canvas, request, page, innerRect, palette, typeface)
        } else {
            drawHorizontalPage(canvas, request, page, innerRect, palette, typeface)
        }

        // 4. Minimalist watermark ("拾叶") and optional subtle page number ("1/3") — zero QR/URL/slogan.
        val watermarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 24f
            color = applyAlpha(palette.subtle, 0.48f)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.25f
        }
        val footerBaselineY = height - 28f
        canvas.drawText(bi(request.isTrad, "拾叶", "拾葉"), width / 2f, footerBaselineY, watermarkPaint)

        if (totalPages > 1) {
            val pagePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = Typeface.SANS_SERIF
                textSize = 22f
                color = applyAlpha(palette.subtle, 0.55f)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("${pageIndex + 1}/$totalPages", outerRect.right - 4f, footerBaselineY, pagePaint)
        }

        return bitmap
    }

    private fun drawVerticalPage(
        canvas: Canvas,
        request: ShareCardRequest,
        page: ShareCardPage,
        innerRect: RectF,
        palette: ShareCardPalette,
        typeface: Typeface,
    ) {
        val totalCodePoints = request.bodyText.codePointCount(0, request.bodyText.length)
        val compact = totalCodePoints > 72 || page.units.size > 6
        val fontSize = if (compact) 44f else 52f
        val charStep = if (compact) 58f else 68f
        val colPitch = if (compact) 76f else 90f

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = fontSize
            color = palette.text
            textAlign = Paint.Align.CENTER
        }

        // Right-to-left vertical columns in the right region of innerRect.
        val contentRightX = innerRect.right - 74f
        val contentTopY = innerRect.top + 96f
        val maxColBottom = innerRect.bottom - 64f

        page.units.forEachIndexed { colIdx, colText ->
            if (colText.isEmpty()) return@forEachIndexed
            val cx = contentRightX - colIdx * colPitch
            var cy = contentTopY
            for (ch in colText.toCodePointStrings()) {
                if (cy > maxColBottom) break
                val drawChar = verticalPunctuation(ch)
                canvas.drawText(drawChar, cx, cy, textPaint)
                cy += charStep
            }
        }

        // Bottom-left vertical attribution: 2dp vermilion author seal + vertical poem title.
        drawVerticalSealAndTitle(canvas, request, innerRect, palette, typeface)
    }

    private fun drawVerticalSealAndTitle(
        canvas: Canvas,
        request: ShareCardRequest,
        innerRect: RectF,
        palette: ShareCardPalette,
        typeface: Typeface,
    ) {
        val sealChars = request.author.toCodePointStrings().take(4).ifEmpty { listOf("佚", "名") }
        val sealFontSize = 28f
        val sealStep = 34f
        val sealPaddingV = 12f
        val sealWidth = 48f
        val sealHeight = sealChars.size * sealStep + sealPaddingV * 2f

        val sealLeft = innerRect.left + 44f
        val sealBottom = innerRect.bottom - 44f
        val sealTop = sealBottom - sealHeight
        val sealRect = RectF(sealLeft, sealTop, sealLeft + sealWidth, sealBottom)

        val sealBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            color = palette.accent
        }
        canvas.drawRoundRect(sealRect, 6f, 6f, sealBorderPaint)

        val sealTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = sealFontSize
            color = palette.accent
            textAlign = Paint.Align.CENTER
        }
        val sealCenterX = sealRect.centerX()
        var sealY = sealTop + sealPaddingV + sealFontSize * 0.88f
        for (ch in sealChars) {
            canvas.drawText(ch, sealCenterX, sealY, sealTextPaint)
            sealY += sealStep
        }

        // Vertical poem title right beside the seal.
        val titleChars = request.title.toCodePointStrings().let { list ->
            if (list.size > 12) list.take(11) + "…" else list
        }
        val titleFontSize = 30f
        val titleStep = 36f
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = titleFontSize
            color = palette.muted
            textAlign = Paint.Align.CENTER
        }
        val titleX = sealRect.right + 32f
        val titleTotalHeight = titleChars.size * titleStep
        var titleY = (sealBottom - titleTotalHeight + titleFontSize * 0.88f).coerceAtLeast(innerRect.top + 84f)
        for (ch in titleChars) {
            if (titleY > sealBottom) break
            canvas.drawText(ch, titleX, titleY, titlePaint)
            titleY += titleStep
        }
    }

    private fun drawHorizontalPage(
        canvas: Canvas,
        request: ShareCardRequest,
        page: ShareCardPage,
        innerRect: RectF,
        palette: ShareCardPalette,
        typeface: Typeface,
    ) {
        val leftX = innerRect.left + 60f
        var cursorY = innerRect.top + 82f

        if (page.isFirstPage) {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textSize = 54f
                color = palette.text
                letterSpacing = 0.08f
            }
            val displayTitle = ellipsizeToWidth(request.title, titlePaint, innerRect.width() - 120f)
            canvas.drawText(displayTitle, leftX, cursorY, titlePaint)
            cursorY += 54f

            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textSize = 32f
                color = palette.muted
            }
            val meta = listOf(request.dynasty, request.author).filter { it.isNotBlank() }.joinToString(" · ")
            canvas.drawText(meta, leftX, cursorY, metaPaint)
            cursorY += 78f
        } else {
            val runningPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textSize = 30f
                color = palette.subtle
            }
            val running = ellipsizeToWidth(request.title, runningPaint, innerRect.width() - 120f)
            canvas.drawText(running, leftX, cursorY - 12f, runningPaint)
            cursorY += 46f
        }

        val totalCodePoints = request.bodyText.codePointCount(0, request.bodyText.length)
        val bodyFontSize = if (totalCodePoints <= 120) 46f else 42f
        val lineHeight = bodyFontSize * 1.92f
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = bodyFontSize
            color = palette.text
            letterSpacing = 0.04f
        }
        val bodyBottomLimit = innerRect.bottom - 142f

        for (line in page.units) {
            if (cursorY > bodyBottomLimit) break
            if (line.isNotEmpty()) {
                canvas.drawText(line, leftX, cursorY, bodyPaint)
            }
            cursorY += lineHeight
        }

        // Bottom-left horizontal seal + subtle title colophon.
        val sealText = request.author.take(4).ifBlank { "佚名" }
        val sealTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 28f
            color = palette.accent
            textAlign = Paint.Align.CENTER
        }
        val sealPaddingH = 14f
        val sealWidth = sealTextPaint.measureText(sealText) + sealPaddingH * 2f
        val sealHeight = 46f
        val sealLeft = leftX
        val sealBottom = innerRect.bottom - 44f
        val sealTop = sealBottom - sealHeight
        val sealRect = RectF(sealLeft, sealTop, sealLeft + sealWidth, sealBottom)

        val sealBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.6f
            color = palette.accent
        }
        canvas.drawRoundRect(sealRect, 6f, 6f, sealBorderPaint)
        val fm = sealTextPaint.fontMetrics
        val baseline = sealRect.centerY() - (fm.ascent + fm.descent) / 2f
        canvas.drawText(sealText, sealRect.centerX(), baseline, sealTextPaint)

        val colophonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = 28f
            color = palette.muted
        }
        val colophonMaxW = (innerRect.right - 60f) - (sealRect.right + 20f)
        val colophonText = ellipsizeToWidth("《${request.title}》", colophonPaint, colophonMaxW)
        canvas.drawText(colophonText, sealRect.right + 20f, baseline, colophonPaint)
    }

    /**
     * Renders and writes pages strictly one bitmap at a time, immediately calling [Bitmap.recycle]
     * after PNG compression to prevent OOM on long poems (e.g. 离骚 / 长恨歌).
     */
    fun exportPagesToCache(
        context: Context,
        request: ShareCardRequest,
        template: ShareCardTemplate,
        cssTheme: String,
        fontFile: File? = null,
    ): List<File> {
        val typeface = loadTypeface(context, fontFile)
        val palette = ShareCardPalette.forCssTheme(cssTheme)
        val pages = paginate(request, template, typeface)
        val outDir = File(context.cacheDir, SHARE_CARDS_DIR).apply {
            if (exists()) {
                listFiles()?.forEach { it.delete() }
            } else {
                mkdirs()
            }
        }
        val timestamp = System.currentTimeMillis()
        val files = mutableListOf<File>()
        pages.forEachIndexed { index, page ->
            val bitmap = renderPageBitmap(
                request = request,
                page = page,
                pageIndex = index,
                totalPages = pages.size,
                template = template,
                palette = palette,
                typeface = typeface,
                scale = 1f,
            )
            try {
                val file = File(outDir, "shiika_card_${timestamp}_${index + 1}.png")
                FileOutputStream(file).use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
                files.add(file)
            } finally {
                bitmap.recycle()
            }
        }
        return files
    }

    fun buildShareIntent(
        context: Context,
        files: List<File>,
        chooserTitle: String,
    ): Intent {
        val authority = "${context.packageName}.fileprovider"
        val uris: ArrayList<Uri> = ArrayList(
            files.map { file -> FileProvider.getUriForFile(context, authority, file) },
        )
        val baseIntent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uris[0])
                clipData = ClipData.newUri(context.contentResolver, chooserTitle, uris[0])
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "image/png"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                if (uris.isNotEmpty()) {
                    val clip = ClipData.newUri(context.contentResolver, chooserTitle, uris[0])
                    for (i in 1 until uris.size) {
                        clip.addItem(ClipData.Item(uris[i]))
                    }
                    clipData = clip
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        return Intent.createChooser(baseIntent, chooserTitle)
    }

    private fun verticalPunctuation(ch: String): String = when (ch) {
        "「" -> "﹁"
        "」" -> "﹂"
        "『" -> "﹃"
        "』" -> "﹄"
        "《" -> "︽"
        "》" -> "︾"
        "（", "(" -> "︵"
        "）", ")" -> "︶"
        "—" -> "︱"
        else -> ch
    }

    private fun ellipsizeToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        val chars = text.toCodePointStrings()
        val sb = StringBuilder()
        for (ch in chars) {
            if (paint.measureText(sb.toString() + ch + ellipsis) > maxWidth) break
            sb.append(ch)
        }
        return sb.append(ellipsis).toString()
    }

    private fun applyAlpha(color: Int, factor: Float): Int {
        val alpha = (Color.alpha(color) * factor).roundToInt().coerceIn(0, 255)
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun String.toCodePointStrings(): List<String> = buildList {
        var i = 0
        while (i < length) {
            val cp = codePointAt(i)
            add(String(Character.toChars(cp)))
            i += Character.charCount(cp)
        }
    }
}
