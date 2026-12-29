package me.yuuhi39.shiika.settings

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
}

data class GlobalAppearance(
    val writingMode: WritingMode = WritingMode.HORIZONTAL_TB,
    val scriptMode: ScriptMode = ScriptMode.SIMP,
    val readerTheme: ReaderTheme = ReaderTheme.FOLLOW_SYSTEM,
    val fontSizeSp: Float = 20f,
    val lineHeightMultiplier: Float = 1.8f,
    val letterSpacingEm: Float = 0.05f,
    val pagePaddingDp: Int = 20,
) {
    fun resolve(override: PoemAppearanceOverride?, isSystemDark: Boolean): EffectiveAppearance {
        val resolvedTheme = override?.readerTheme ?: readerTheme
        val cssTheme = when (resolvedTheme) {
            ReaderTheme.FOLLOW_SYSTEM -> if (isSystemDark) "dark" else "xuan_paper"
            ReaderTheme.XUAN_PAPER -> "xuan_paper"
            ReaderTheme.EYE_CARE -> "eye_care"
            ReaderTheme.DARK -> "dark"
        }
        return EffectiveAppearance(
            writingMode = override?.writingMode ?: writingMode,
            scriptMode = override?.scriptMode ?: scriptMode,
            readerTheme = resolvedTheme,
            cssTheme = cssTheme,
            fontSizeSp = (override?.fontSizeSp ?: fontSizeSp).coerceIn(14f, 36f),
            lineHeightMultiplier = (override?.lineHeightMultiplier ?: lineHeightMultiplier).coerceIn(1.2f, 2.8f),
            letterSpacingEm = (override?.letterSpacingEm ?: letterSpacingEm).coerceIn(0f, 0.35f),
            pagePaddingDp = (override?.pagePaddingDp ?: pagePaddingDp).coerceIn(8, 48),
            overriddenFields = override?.overriddenFields ?: emptySet(),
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
        return obj.toString()
    }

    companion object {
        fun fromSparseJson(json: String?): PoemAppearanceOverride {
            if (json.isNullOrBlank()) return PoemAppearanceOverride()
            return runCatching {
                val obj = JSONObject(json)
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
) {
    val isTrad: Boolean get() = scriptMode == ScriptMode.TRAD
}
