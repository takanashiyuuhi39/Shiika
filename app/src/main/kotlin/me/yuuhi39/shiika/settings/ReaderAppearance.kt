package me.yuuhi39.shiika.settings

import me.yuuhi39.shiika.prosody.RhymeSystem
import org.json.JSONObject

enum class WritingMode(val cssValue: String) {
    HORIZONTAL_TB("horizontal-tb"),
    VERTICAL_RL("vertical-rl"),
}

enum class ScriptMode {
    SIMP,
    TRAD,
}

enum class ReaderTheme {
    FOLLOW_SYSTEM,
    XUAN_PAPER,
    EYE_CARE,
    DARK,
}

enum class AppearanceField {
    WRITING_MODE,
    SCRIPT_MODE,
    READER_THEME,
    FONT_SIZE_SP,
    LINE_HEIGHT_MULTIPLIER,
    LETTER_SPACING_EM,
    PAGE_PADDING_DP,
    SHOW_PING_ZE,
    SHOW_RHYME,
    RHYME_SYSTEM,
}

data class GlobalAppearance(
    val writingMode: WritingMode = WritingMode.HORIZONTAL_TB,
    val scriptMode: ScriptMode = ScriptMode.SIMP,
    val readerTheme: ReaderTheme = ReaderTheme.FOLLOW_SYSTEM,
    val fontSizeSp: Float = 19f,
    val lineHeightMultiplier: Float = 2.05f,
    val letterSpacingEm: Float = 0.06f,
    val pagePaddingDp: Int = 24,
    val fontId: String = "default",
    val showPingZe: Boolean = false,
    val showRhyme: Boolean = false,
) {
    fun resolve(override: PoemAppearanceOverride?, isSystemDark: Boolean): EffectiveAppearance {
        val resolvedTheme = override?.readerTheme ?: readerTheme
        val resolvedWritingMode = override?.writingMode ?: writingMode
        val cssTheme = when (resolvedTheme) {
            ReaderTheme.FOLLOW_SYSTEM -> if (isSystemDark) "dark" else "xuan_paper"
            ReaderTheme.XUAN_PAPER -> "xuan_paper"
            ReaderTheme.EYE_CARE -> "eye_care"
            ReaderTheme.DARK -> "dark"
        }
        val baseLineHeight = override?.lineHeightMultiplier
            ?: if (resolvedWritingMode == WritingMode.VERTICAL_RL && lineHeightMultiplier == 2.05f) {
                2.15f
            } else lineHeightMultiplier
        val baseLetterSpacing = override?.letterSpacingEm
            ?: if (resolvedWritingMode == WritingMode.VERTICAL_RL && letterSpacingEm == 0.06f) {
                0.12f
            } else letterSpacingEm
        return EffectiveAppearance(
            writingMode = resolvedWritingMode,
            scriptMode = override?.scriptMode ?: scriptMode,
            readerTheme = resolvedTheme,
            cssTheme = cssTheme,
            fontSizeSp = (override?.fontSizeSp ?: fontSizeSp).coerceIn(14f, 34f),
            lineHeightMultiplier = baseLineHeight.coerceIn(1.4f, 2.6f),
            letterSpacingEm = baseLetterSpacing.coerceIn(0f, 0.25f),
            pagePaddingDp = (override?.pagePaddingDp ?: pagePaddingDp).coerceIn(8, 48),
            overriddenFields = override?.overriddenFields ?: emptySet(),
            fontId = fontId.ifBlank { "default" },
            showPingZe = override?.showPingZe ?: showPingZe,
            showRhyme = override?.showRhyme ?: showRhyme,
        )
    }
}

data class PoemAppearanceOverride(
    val writingMode: WritingMode? = null,
    val scriptMode: ScriptMode? = null,
    val readerTheme: ReaderTheme? = null,
    val fontSizeSp: Float? = null,
    val lineHeightMultiplier: Float? = null,
    val letterSpacingEm: Float? = null,
    val pagePaddingDp: Int? = null,
    val showPingZe: Boolean? = null,
    val showRhyme: Boolean? = null,
    val rhymeSystem: RhymeSystem? = null,
) {
    val overriddenFields: Set<AppearanceField>
        get() = buildSet {
            if (writingMode != null) add(AppearanceField.WRITING_MODE)
            if (scriptMode != null) add(AppearanceField.SCRIPT_MODE)
            if (readerTheme != null) add(AppearanceField.READER_THEME)
            if (fontSizeSp != null) add(AppearanceField.FONT_SIZE_SP)
            if (lineHeightMultiplier != null) add(AppearanceField.LINE_HEIGHT_MULTIPLIER)
            if (letterSpacingEm != null) add(AppearanceField.LETTER_SPACING_EM)
            if (pagePaddingDp != null) add(AppearanceField.PAGE_PADDING_DP)
            if (showPingZe != null) add(AppearanceField.SHOW_PING_ZE)
            if (showRhyme != null) add(AppearanceField.SHOW_RHYME)
            if (rhymeSystem != null) add(AppearanceField.RHYME_SYSTEM)
        }

    val hasOverrides: Boolean get() = overriddenFields.isNotEmpty()

    fun toSparseJson(): String {
        val obj = JSONObject()
        writingMode?.let { obj.put("writingMode", it.name) }
        scriptMode?.let { obj.put("scriptMode", it.name) }
        readerTheme?.let { obj.put("readerTheme", it.name) }
        fontSizeSp?.let { obj.put("fontSizeSp", it.toDouble()) }
        lineHeightMultiplier?.let { obj.put("lineHeightMultiplier", it.toDouble()) }
        letterSpacingEm?.let { obj.put("letterSpacingEm", it.toDouble()) }
        pagePaddingDp?.let { obj.put("pagePaddingDp", it) }
        showPingZe?.let { obj.put("showPingZe", it) }
        showRhyme?.let { obj.put("showRhyme", it) }
        rhymeSystem?.let { obj.put("rhymeSystem", it.name) }
        return obj.toString()
    }

    companion object {
        fun fromSparseJson(json: String?): PoemAppearanceOverride {
            if (json.isNullOrBlank()) return PoemAppearanceOverride()
            return runCatching {
                val obj = JSONObject(json)
                val legacyProsody = if (obj.has("prosodyEnabled")) obj.getBoolean("prosodyEnabled") else null
                val showPingZe = if (obj.has("showPingZe")) obj.getBoolean("showPingZe") else legacyProsody
                val showRhyme = if (obj.has("showRhyme")) obj.getBoolean("showRhyme") else legacyProsody
                PoemAppearanceOverride(
                    writingMode = obj.optString("writingMode").takeIf { it.isNotEmpty() }
                        ?.let { runCatching { WritingMode.valueOf(it) }.getOrNull() },
                    scriptMode = obj.optString("scriptMode").takeIf { it.isNotEmpty() }
                        ?.let { runCatching { ScriptMode.valueOf(it) }.getOrNull() },
                    readerTheme = obj.optString("readerTheme").takeIf { it.isNotEmpty() }
                        ?.let { runCatching { ReaderTheme.valueOf(it) }.getOrNull() },
                    fontSizeSp = if (obj.has("fontSizeSp")) obj.getDouble("fontSizeSp").toFloat() else null,
                    lineHeightMultiplier = if (obj.has("lineHeightMultiplier")) {
                        obj.getDouble("lineHeightMultiplier").toFloat()
                    } else null,
                    letterSpacingEm = if (obj.has("letterSpacingEm")) {
                        obj.getDouble("letterSpacingEm").toFloat()
                    } else null,
                    pagePaddingDp = if (obj.has("pagePaddingDp")) obj.getInt("pagePaddingDp") else null,
                    showPingZe = showPingZe,
                    showRhyme = showRhyme,
                    rhymeSystem = obj.optString("rhymeSystem").takeIf { it.isNotEmpty() }
                        ?.let { runCatching { RhymeSystem.valueOf(it) }.getOrNull() },
                )
            }.getOrDefault(PoemAppearanceOverride())
        }
    }
}

data class EffectiveAppearance(
    val writingMode: WritingMode,
    val scriptMode: ScriptMode,
    val readerTheme: ReaderTheme,
    val cssTheme: String,
    val fontSizeSp: Float,
    val lineHeightMultiplier: Float,
    val letterSpacingEm: Float,
    val pagePaddingDp: Int,
    val overriddenFields: Set<AppearanceField>,
    val fontId: String = "default",
    val showPingZe: Boolean = false,
    val showRhyme: Boolean = false,
) {
    val isTrad: Boolean get() = scriptMode == ScriptMode.TRAD
}
