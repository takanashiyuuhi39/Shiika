package me.yuuhi39.shiika.ui.reader

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import me.yuuhi39.shiika.data.Excerpt
import me.yuuhi39.shiika.data.Granularity
import me.yuuhi39.shiika.data.Note
import me.yuuhi39.shiika.data.NoteType
import me.yuuhi39.shiika.data.PoemDetail
import me.yuuhi39.shiika.prosody.PoemProsodyAnalysis
import me.yuuhi39.shiika.prosody.Tone
import me.yuuhi39.shiika.settings.EffectiveAppearance
import me.yuuhi39.shiika.ui.common.formCategoryLabel
import me.yuuhi39.shiika.ui.common.subgenreLabel
import org.json.JSONArray
import org.json.JSONObject

const val READER_ASSET_HOST = "appassets.androidplatform.net"
const val READER_ASSET_PREFIX = "/assets/reader/"
const val READER_FONT_PREFIX = "/assets/fonts/"
const val READER_CUSTOM_FONT_PREFIX = "/custom-fonts/"
const val READER_INDEX_URL = "https://$READER_ASSET_HOST${READER_ASSET_PREFIX}index.html"

fun buildCustomFontUrl(fileName: String): String =
    "https://$READER_ASSET_HOST$READER_CUSTOM_FONT_PREFIX${Uri.encode(fileName)}"

data class RectBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val width: Float,
    val height: Float,
) {
    val isValid: Boolean
        get() = left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite() &&
            (width > 0f || height > 0f)
}

data class SelectionRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val width: Float,
    val height: Float,
    val firstRect: RectBounds? = null,
    val rectCount: Int,
    val dpr: Float,
    val scrollLeft: Float,
    val scrollTop: Float,
    val viewportWidth: Float,
    val viewportHeight: Float,
    val writingMode: String,
    val isCrossParagraph: Boolean,
    val isNonContent: Boolean,
    val cleared: Boolean,
) {
    val hasValidBounds: Boolean
        get() = rectCount > 0 &&
            left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite() &&
            (width > 0f || height > 0f)

    companion object {
        fun fromJson(json: String): SelectionRect {
            val obj = JSONObject(json)
            val firstObj = obj.optJSONObject("firstRect")
            val firstRect = firstObj?.let {
                RectBounds(
                    left = it.optDouble("left", 0.0).toFloat(),
                    top = it.optDouble("top", 0.0).toFloat(),
                    right = it.optDouble("right", 0.0).toFloat(),
                    bottom = it.optDouble("bottom", 0.0).toFloat(),
                    width = it.optDouble("width", 0.0).toFloat(),
                    height = it.optDouble("height", 0.0).toFloat(),
                )
            }
            return SelectionRect(
                left = obj.optDouble("left", 0.0).toFloat(),
                top = obj.optDouble("top", 0.0).toFloat(),
                right = obj.optDouble("right", 0.0).toFloat(),
                bottom = obj.optDouble("bottom", 0.0).toFloat(),
                width = obj.optDouble("width", 0.0).toFloat(),
                height = obj.optDouble("height", 0.0).toFloat(),
                firstRect = firstRect,
                rectCount = obj.optInt("rectCount", 0),
                dpr = obj.optDouble("dpr", 1.0).toFloat(),
                scrollLeft = obj.optDouble("scrollLeft", 0.0).toFloat(),
                scrollTop = obj.optDouble("scrollTop", 0.0).toFloat(),
                viewportWidth = obj.optDouble("viewportWidth", 0.0).toFloat(),
                viewportHeight = obj.optDouble("viewportHeight", 0.0).toFloat(),
                writingMode = obj.optString("writingMode", "horizontal-tb"),
                isCrossParagraph = obj.optBoolean("isCrossParagraph", false),
                isNonContent = obj.optBoolean("isNonContent", false),
                cleared = obj.optBoolean("cleared", false),
            )
        }
    }
}

data class ReaderSelectionEvent(
    val paragraphIdx: Int,
    val utf16Start: Int,
    val utf16End: Int,
    val quoted: String,
    val prefix: String,
    val suffix: String,
    val rectJson: String,
    val rect: SelectionRect,
) {
    val isCleared: Boolean get() = rect.cleared
    val isCrossParagraph: Boolean get() = rect.isCrossParagraph
    val isNonContent: Boolean get() = rect.isNonContent
    val isValidSingleParagraph: Boolean
        get() = !isCleared && !isCrossParagraph && !isNonContent &&
            paragraphIdx >= 0 && utf16Start >= 0 && utf16End > utf16Start
}

interface ReaderBridgeListener {
    fun onSelectionChanged(event: ReaderSelectionEvent) {}
    fun onVariantClick(variantId: String) {}
    fun onAnnotationClick(noteId: String) {}
    fun onEntityClick(type: String, id: String) {}
}

class ShiikaJsBridge(
    private val mainHandler: Handler = Handler(Looper.getMainLooper()),
    @Volatile var listener: ReaderBridgeListener? = null,
) {
    @JavascriptInterface
    fun onSelectionChanged(
        paragraphIdx: Int,
        utf16Start: Int,
        utf16End: Int,
        quoted: String,
        prefix: String,
        suffix: String,
        rectJson: String,
    ) {
        val rect = runCatching { SelectionRect.fromJson(rectJson) }.getOrElse {
            SelectionRect(
                left = 0f, top = 0f, right = 0f, bottom = 0f,
                width = 0f, height = 0f, rectCount = 0, dpr = 1f,
                scrollLeft = 0f, scrollTop = 0f, viewportWidth = 0f, viewportHeight = 0f,
                writingMode = "horizontal-tb", isCrossParagraph = false,
                isNonContent = false, cleared = true,
            )
        }
        val event = ReaderSelectionEvent(
            paragraphIdx = paragraphIdx,
            utf16Start = utf16Start,
            utf16End = utf16End,
            quoted = quoted,
            prefix = prefix,
            suffix = suffix,
            rectJson = rectJson,
            rect = rect,
        )
        mainHandler.post { listener?.onSelectionChanged(event) }
    }

    @JavascriptInterface
    fun onVariantClick(variantId: String) {
        mainHandler.post { listener?.onVariantClick(variantId) }
    }

    @JavascriptInterface
    fun onAnnotationClick(noteId: String) {
        mainHandler.post { listener?.onAnnotationClick(noteId) }
    }

    @JavascriptInterface
    fun onEntityClick(type: String, id: String) {
        mainHandler.post { listener?.onEntityClick(type, id) }
    }
}

/**
 * Suppresses Android's native floating text-selection ActionMode toolbar (Copy/Web Search/Share)
 * while preserving text selection drag handles inside WebView.
 */
internal class SuppressingActionModeCallback(
    private val delegate: ActionMode.Callback?,
    private val onIntercept: () -> Unit,
) : ActionMode.Callback2() {
    override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
        onIntercept()
        menu.clear()
        return true
    }

    override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean {
        onIntercept()
        menu.clear()
        return false
    }

    override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean = false

    override fun onDestroyActionMode(mode: ActionMode) {
        delegate?.onDestroyActionMode(mode)
    }

    override fun onGetContentRect(mode: ActionMode, view: android.view.View, outRect: Rect) {
        // Move any fallback anchor rect strictly offscreen.
        outRect.set(-10000, -10000, -10000, -10000)
    }
}

class ShiikaWebViewClient(
    private val assetLoader: WebViewAssetLoader,
    private val onPageReady: () -> Unit,
) : WebViewClient() {
    val blockedExternalRequests: CopyOnWriteArrayList<String> = CopyOnWriteArrayList()

    override fun shouldInterceptRequest(
        view: WebView,
        request: WebResourceRequest,
    ): WebResourceResponse {
        val uri = request.url
        val path = uri.path ?: ""
        val isHttpsSameHost = uri.scheme.equals("https", ignoreCase = true) &&
            uri.host.equals(READER_ASSET_HOST, ignoreCase = true)

        if (isHttpsSameHost) {
            if (path.startsWith(READER_ASSET_PREFIX) || path.startsWith(READER_FONT_PREFIX)) {
                assetLoader.shouldInterceptRequest(uri)?.let { return it }
            }
            if (path.startsWith(READER_CUSTOM_FONT_PREFIX)) {
                val rel = path.removePrefix(READER_CUSTOM_FONT_PREFIX)
                val isSafeFileName = rel.isNotBlank() &&
                    '/' !in rel &&
                    '\\' !in rel &&
                    !rel.contains("..")
                if (isSafeFileName) {
                    val response = assetLoader.shouldInterceptRequest(uri)
                    if (response != null && response.data != null) {
                        val lower = rel.lowercase()
                        val mime = when {
                            lower.endsWith(".otf") -> "font/otf"
                            lower.endsWith(".ttc") -> "font/collection"
                            else -> "font/ttf"
                        }
                        return WebResourceResponse(
                            mime,
                            response.encoding,
                            200,
                            "OK",
                            mapOf("Cache-Control" to "no-store"),
                            response.data,
                        )
                    }
                    return WebResourceResponse(
                        "text/plain",
                        "UTF-8",
                        404,
                        "Not Found",
                        emptyMap(),
                        ByteArrayInputStream(ByteArray(0)),
                    )
                }
            }
        }

        blockedExternalRequests.add(uri.toString())
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            403,
            "Forbidden",
            emptyMap(),
            ByteArrayInputStream(ByteArray(0)),
        )
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val uri = request.url
        val isAllowed = uri.scheme.equals("https", ignoreCase = true) &&
            uri.host.equals(READER_ASSET_HOST, ignoreCase = true) &&
            (uri.path ?: "").startsWith(READER_ASSET_PREFIX)
        if (!isAllowed) {
            blockedExternalRequests.add(uri.toString())
        }
        return true
    }

    override fun onPageFinished(view: WebView, url: String) {
        super.onPageFinished(view, url)
        if (url == READER_INDEX_URL) {
            onPageReady()
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
class ShiikaWebView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : WebView(context, attrs, defStyleAttr) {

    val jsBridge = ShiikaJsBridge()
    private val customFontsDir = File(context.applicationContext.filesDir, "fonts").apply {
        mkdirs()
    }
    private val assetLoader = WebViewAssetLoader.Builder()
        .setDomain(READER_ASSET_HOST)
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
        .addPathHandler(
            READER_CUSTOM_FONT_PREFIX,
            WebViewAssetLoader.InternalStoragePathHandler(
                context.applicationContext,
                customFontsDir,
            ),
        )
        .build()

    @Volatile
    var actionModeInterceptCount: Int = 0
        private set

    @Volatile
    var isReaderReady: Boolean = false
        private set

    private var pendingPayloadJson: String? = null
    private var pendingStyleJson: String? = null
    private var pendingHighlightsJson: String? = null
    private var pendingProsodyJson: String? = null
    private var lastRenderedKey: String? = null
    private var lastStyleJson: String? = null
    private var lastHighlightsJson: String? = null
    private var lastProsodyJson: String? = null
    private var onReadyListeners = mutableListOf<() -> Unit>()

    val readerClient = ShiikaWebViewClient(assetLoader) {
        isReaderReady = true
        pendingPayloadJson?.let { payload ->
            pendingPayloadJson = null
            pendingStyleJson = null
            evaluateJavascript("window.ShiikaReader.render($payload);", null)
        }
        pendingStyleJson?.let { style ->
            pendingStyleJson = null
            evaluateJavascript("window.ShiikaReader.updateStyle($style);", null)
        }
        pendingHighlightsJson?.let { highlights ->
            pendingHighlightsJson = null
            evaluateJavascript("window.ShiikaReader.updateHighlights($highlights);", null)
        }
        pendingProsodyJson?.let { prosody ->
            pendingProsodyJson = null
            evaluateJavascript("window.ShiikaReader.updateProsody($prosody);", null)
        }
        val callbacks = onReadyListeners.toList()
        onReadyListeners.clear()
        callbacks.forEach { it() }
    }

    val blockedExternalRequests: List<String> get() = readerClient.blockedExternalRequests.toList()

    init {
        setBackgroundColor(Color.parseColor("#FAF8F4"))
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        overScrollMode = OVER_SCROLL_NEVER

        settings.apply {
            javaScriptEnabled = true
            // IMPORTANT: Do NOT set blockNetworkLoads = true because WebViewAssetLoader uses https://
            // appassets.androidplatform.net which Chromium blocks before shouldInterceptRequest.
            // Zero external network access is enforced unconditionally in shouldInterceptRequest + CSP.
            allowFileAccess = false
            allowContentAccess = false
            domStorageEnabled = false
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            cacheMode = WebSettings.LOAD_NO_CACHE
            textZoom = 100
        }

        webViewClient = readerClient
        addJavascriptInterface(jsBridge, "ShiikaBridge")
        loadUrl(READER_INDEX_URL)
    }

    override fun startActionMode(callback: ActionMode.Callback?): ActionMode? {
        actionModeInterceptCount++
        val wrapped = SuppressingActionModeCallback(callback) { actionModeInterceptCount++ }
        return super.startActionMode(wrapped)
    }

    override fun startActionMode(callback: ActionMode.Callback?, type: Int): ActionMode? {
        actionModeInterceptCount++
        val wrapped = SuppressingActionModeCallback(callback) { actionModeInterceptCount++ }
        return super.startActionMode(wrapped, type)
    }

    fun whenReady(action: () -> Unit) {
        if (isReaderReady) {
            action()
        } else {
            onReadyListeners.add(action)
        }
    }

    private fun applyThemeBackground(cssTheme: String) {
        val hex = when (cssTheme) {
            "eye_care" -> "#ECF2EC"
            "dark" -> "#161617"
            else -> "#FAF8F4"
        }
        setBackgroundColor(Color.parseColor(hex))
    }

    fun renderPoem(
        detail: PoemDetail,
        appearance: EffectiveAppearance,
        customFontUrl: String? = null,
    ) {
        applyThemeBackground(appearance.cssTheme)
        val key = "${detail.poem.id}|${appearance.scriptMode.name}"
        val styleJson = buildStyleJson(appearance, customFontUrl)
        if (key == lastRenderedKey && isReaderReady) {
            if (styleJson != lastStyleJson) {
                lastStyleJson = styleJson
                evaluateJavascript("window.ShiikaReader.updateStyle($styleJson);", null)
            }
            return
        }
        lastRenderedKey = key
        lastStyleJson = styleJson
        lastHighlightsJson = null
        lastProsodyJson = null
        renderPayloadJson(buildPoemPayloadJson(detail, appearance, customFontUrl))
    }

    fun renderPayloadJson(payloadJson: String) {
        lastHighlightsJson = null
        lastProsodyJson = null
        if (isReaderReady) {
            evaluateJavascript("window.ShiikaReader.render($payloadJson);", null)
        } else {
            pendingPayloadJson = payloadJson
        }
    }

    fun updateStyle(appearance: EffectiveAppearance, customFontUrl: String? = null) {
        applyThemeBackground(appearance.cssTheme)
        val styleJson = buildStyleJson(appearance, customFontUrl)
        lastStyleJson = styleJson
        if (isReaderReady) {
            evaluateJavascript("window.ShiikaReader.updateStyle($styleJson);", null)
        } else {
            pendingStyleJson = styleJson
        }
    }

    fun updateHighlights(excerpts: List<Excerpt>, notes: List<Note>, isTrad: Boolean) {
        updateHighlightsJson(buildHighlightsJson(excerpts, notes, isTrad))
    }

    fun updateHighlightsJson(highlightsJson: String) {
        if (highlightsJson == lastHighlightsJson && isReaderReady && pendingPayloadJson == null) {
            return
        }
        lastHighlightsJson = highlightsJson
        if (isReaderReady && pendingPayloadJson == null) {
            evaluateJavascript("window.ShiikaReader.updateHighlights($highlightsJson);", null)
        } else {
            pendingHighlightsJson = highlightsJson
        }
    }

    fun updateProsody(
        content: String,
        analysis: PoemProsodyAnalysis?,
        showPingZe: Boolean,
        showRhyme: Boolean,
    ) {
        updateProsodyJson(buildProsodyJson(content, analysis, showPingZe, showRhyme))
    }

    fun updateProsodyJson(prosodyJson: String) {
        if (prosodyJson == lastProsodyJson && isReaderReady && pendingPayloadJson == null) {
            return
        }
        lastProsodyJson = prosodyJson
        if (isReaderReady && pendingPayloadJson == null) {
            evaluateJavascript("window.ShiikaReader.updateProsody($prosodyJson);", null)
        } else {
            pendingProsodyJson = prosodyJson
        }
    }

    fun clearReaderSelection() {
        if (isReaderReady) {
            evaluateJavascript("window.ShiikaReader.clearSelection();", null)
        }
    }

    fun destroySafely() {
        jsBridge.listener = null
        removeJavascriptInterface("ShiikaBridge")
        stopLoading()
        destroy()
    }
}

fun buildStyleJson(
    appearance: EffectiveAppearance,
    customFontUrl: String? = null,
): String = JSONObject().apply {
    put("theme", appearance.cssTheme)
    put("writingMode", appearance.writingMode.cssValue)
    put("fontSizeSp", appearance.fontSizeSp.toDouble())
    put("lineHeightMultiplier", appearance.lineHeightMultiplier.toDouble())
    put("letterSpacingEm", appearance.letterSpacingEm.toDouble())
    put("pagePaddingDp", appearance.pagePaddingDp)
    put("customFontUrl", customFontUrl.orEmpty())
}.toString()

fun buildPoemPayloadJson(
    detail: PoemDetail,
    appearance: EffectiveAppearance,
    customFontUrl: String? = null,
): String {
    val isTrad = appearance.isTrad
    val content = if (isTrad) detail.poem.contentTrad else detail.poem.contentSimp
    val paragraphs = content.split("\n")

    val paragraphsArr = JSONArray()
    paragraphs.forEach { paragraphsArr.put(it) }

    val chenziArr = JSONArray()
    detail.chenziSpans.forEach { span ->
        chenziArr.put(
            JSONObject().apply {
                put("paragraphIndex", span.paragraphIndex)
                put("startOffset", span.startOffset)
                put("endOffset", span.endOffset)
            },
        )
    }

    val variantsArr = JSONArray()
    detail.variants.forEach { v ->
        variantsArr.put(
            JSONObject().apply {
                put("id", v.id)
                put("granularity", v.granularity.name)
                if (v.granularity == Granularity.INLINE &&
                    v.paragraphIndex != null && v.startOffset != null && v.endOffset != null
                ) {
                    put("paragraphIndex", v.paragraphIndex)
                    put("startOffset", v.startOffset)
                    put("endOffset", v.endOffset)
                }
                put("baseText", v.baseText)
                put("variantText", v.variantText)
                v.sourceNote?.let { put("sourceNote", it) }
            },
        )
    }

    val collectionsArr = JSONArray()
    detail.collections.forEach { entry ->
        collectionsArr.put(
            JSONObject().apply {
                put("id", entry.collection.id)
                put("name", if (isTrad) entry.collection.nameTrad else entry.collection.nameSimp)
                entry.note?.takeIf { it.isNotBlank() }?.let { put("note", it) }
            },
        )
    }
    val formLabel = subgenreLabel(detail.poem.subgenre, isTrad)
        .ifBlank { formCategoryLabel(detail.poem.formCategory, isTrad) }

    return JSONObject().apply {
        put("poemId", detail.poem.id)
        put("title", if (isTrad) detail.poem.titleTrad else detail.poem.titleSimp)
        put("authorId", detail.author.id)
        put("authorName", if (isTrad) detail.author.nameTrad else detail.author.nameSimp)
        put("dynastyName", if (isTrad) detail.dynasty.nameTrad else detail.dynasty.nameSimp)
        detail.cipai?.let { cipai ->
            put("cipaiId", cipai.id)
            put("cipaiName", if (isTrad) cipai.canonicalNameTrad else cipai.canonicalNameSimp)
        }
        detail.poem.gongdiao?.let { put("gongdiao", it) }
        detail.poem.qupaiName?.let { put("qupaiName", it) }
        detail.poem.yearHint?.let { put("yearHint", it) }
        detail.poem.attributionNote?.let { put("attributionNote", it) }
        val preface = if (isTrad) detail.poem.prefaceTrad else detail.poem.prefaceSimp
        if (!preface.isNullOrBlank()) {
            put("preface", preface)
        }
        put("isTrad", isTrad)
        put("variantsHeading", if (isTrad) "校記" else "校记")
        put("collections", collectionsArr)
        put("formLabel", formLabel)
        put("paragraphs", paragraphsArr)
        put("chenziSpans", chenziArr)
        put("variants", variantsArr)
        put("style", JSONObject(buildStyleJson(appearance, customFontUrl)))
    }.toString()
}

fun buildHighlightsJson(
    excerpts: List<Excerpt>,
    notes: List<Note>,
    isTrad: Boolean,
): String {
    val excerptsArr = JSONArray()
    excerpts.forEach { ex ->
        excerptsArr.put(
            JSONObject().apply {
                put("id", ex.id)
                put("paragraphIndex", ex.anchor.paragraphIndex)
                put("startOffset", ex.anchor.startOffset)
                put("endOffset", ex.anchor.endOffset)
                put("quotedText", ex.anchor.quotedText)
                put("isTrad", ex.isTrad)
            },
        )
    }

    val annotationsArr = JSONArray()
    notes.forEach { note ->
        val anchor = note.anchor
        if (note.noteType == NoteType.ANNOTATION && anchor != null) {
            annotationsArr.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("paragraphIndex", anchor.paragraphIndex)
                    put("startOffset", anchor.startOffset)
                    put("endOffset", anchor.endOffset)
                    put("quotedText", anchor.quotedText)
                },
            )
        }
    }

    return JSONObject().apply {
        put("isTrad", isTrad)
        put("excerpts", excerptsArr)
        put("annotations", annotationsArr)
    }.toString()
}

fun buildProsodyJson(
    content: String,
    analysis: PoemProsodyAnalysis?,
    showPingZe: Boolean,
    showRhyme: Boolean,
): String {
    if ((!showPingZe && !showRhyme) || analysis == null) {
        return JSONObject().apply {
            put("showPingZe", false)
            put("showRhyme", false)
            put("enabled", false)
            put("marks", JSONArray())
        }.toString()
    }

    val paragraphs = content.split("\n")
    val paraStarts = IntArray(paragraphs.size)
    var running = 0
    for (i in paragraphs.indices) {
        paraStarts[i] = running
        running += paragraphs[i].length + 1
    }

    val marksArr = JSONArray()
    var paraCursor = 0
    for (line in analysis.lines) {
        for (ch in line.chars) {
            val toneKey = when (ch.tone) {
                Tone.PING -> "ping"
                Tone.ZE -> "ze"
                Tone.BOTH -> "both"
                Tone.UNKNOWN -> null
            }
            if (toneKey == null && !ch.isRhymePosition) continue

            val globalStart = ch.utf16Offset
            val charLen = ch.char.length
            while (paraCursor < paragraphs.lastIndex &&
                globalStart >= paraStarts[paraCursor] + paragraphs[paraCursor].length + 1
            ) {
                paraCursor++
            }
            val pText = paragraphs.getOrNull(paraCursor) ?: continue
            val localStart = globalStart - paraStarts[paraCursor]
            val localEnd = localStart + charLen
            if (localStart < 0 || localEnd > pText.length) continue
            if (pText.substring(localStart, localEnd) != ch.char) continue

            marksArr.put(
                JSONObject().apply {
                    put("paragraphIndex", paraCursor)
                    put("startOffset", localStart)
                    put("endOffset", localEnd)
                    if (toneKey != null) {
                        put("tone", toneKey)
                    }
                    if (ch.isRhymePosition) {
                        put("rhyme", true)
                    }
                },
            )
        }
    }

    return JSONObject().apply {
        put("showPingZe", showPingZe)
        put("showRhyme", showRhyme)
        put("enabled", true)
        put("marks", marksArr)
    }.toString()
}
