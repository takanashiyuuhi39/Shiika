package me.yuuhi39.shiika.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Typeface as AndroidTypeface
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface as ComposeTypeface
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsControllerCompat

private const val WENKAI_ASSET_PATH = "fonts/LXGWWenKai-Regular.ttf"

@Immutable
data class ShiikaExtendedColors(
    val subtle: Color,
    val accentSoft: Color,
    val isDark: Boolean,
)

private val XuanExtendedColors = ShiikaExtendedColors(
    subtle = Color(0xFF979288),
    accentSoft = Color(0x14A23B32), // rgba(162,59,50,0.08)
    isDark = false,
)

private val EyeCareExtendedColors = ShiikaExtendedColors(
    subtle = Color(0xFF7B8D80),
    accentSoft = Color(0x178F3E35), // rgba(143,62,53,0.09)
    isDark = false,
)

private val DarkExtendedColors = ShiikaExtendedColors(
    subtle = Color(0xFF6E6A63),
    accentSoft = Color(0x1FCE7368), // rgba(206,115,104,0.12)
    isDark = true,
)

// 素白宣（浅色默认） — DESIGN.md §2.1
private val XuanLightColorScheme = lightColorScheme(
    primary = Color(0xFFA23B32),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF3E9E5),
    onPrimaryContainer = Color(0xFFA23B32),
    secondary = Color(0xFF6A665F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFECE8DF),
    onSecondaryContainer = Color(0xFF57534C),
    tertiary = Color(0xFF7B756B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFECE8DF),
    onTertiaryContainer = Color(0xFF57534C),
    background = Color(0xFFFAF8F4),
    onBackground = Color(0xFF1E1E1C),
    surface = Color(0xFFFAF8F4),
    onSurface = Color(0xFF1E1E1C),
    surfaceVariant = Color(0xFFF3F0EA),
    onSurfaceVariant = Color(0xFF6A665F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F3EE),
    surfaceContainer = Color(0xFFF3F0EA),
    surfaceContainerHigh = Color(0xFFECE8E0),
    surfaceContainerHighest = Color(0xFFE5E0D6),
    outline = Color(0xFFCFC7B8),
    outlineVariant = Color(0xFFE5E0D6),
    inverseSurface = Color(0xFF2C2A27),
    inverseOnSurface = Color(0xFFFAF8F4),
    inversePrimary = Color(0xFFE8988E),
    error = Color(0xFFA23B32),
    onError = Color(0xFFFFFFFF),
)

// 浅竹青（护眼） — DESIGN.md §2.1
private val EyeCareColorScheme = lightColorScheme(
    primary = Color(0xFF8F3E35),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4E2DC),
    onPrimaryContainer = Color(0xFF8F3E35),
    secondary = Color(0xFF506155),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6E2D8),
    onSecondaryContainer = Color(0xFF3E5244),
    tertiary = Color(0xFF5E7063),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD6E2D8),
    onTertiaryContainer = Color(0xFF3E5244),
    background = Color(0xFFECF2EC),
    onBackground = Color(0xFF1C261F),
    surface = Color(0xFFECF2EC),
    onSurface = Color(0xFF1C261F),
    surfaceVariant = Color(0xFFE1EAE2),
    onSurfaceVariant = Color(0xFF506155),
    surfaceContainerLowest = Color(0xFFF3F7F3),
    surfaceContainerLow = Color(0xFFE7EFE8),
    surfaceContainer = Color(0xFFE1EAE2),
    surfaceContainerHigh = Color(0xFFD9E4DB),
    surfaceContainerHighest = Color(0xFFCEDBD0),
    outline = Color(0xFFB4C5B7),
    outlineVariant = Color(0xFFCEDBD0),
    inverseSurface = Color(0xFF253028),
    inverseOnSurface = Color(0xFFECF2EC),
    inversePrimary = Color(0xFFE39A91),
    error = Color(0xFF8F3E35),
    onError = Color(0xFFFFFFFF),
)

// 静夜墨（深色） — DESIGN.md §2.1
private val NightInkDarkColorScheme = darkColorScheme(
    primary = Color(0xFFCE7368),
    onPrimary = Color(0xFF2B1412),
    primaryContainer = Color(0xFF2C2121),
    onPrimaryContainer = Color(0xFFCE7368),
    secondary = Color(0xFF9D988E),
    onSecondary = Color(0xFF161617),
    secondaryContainer = Color(0xFF262629),
    onSecondaryContainer = Color(0xFFABA69C),
    tertiary = Color(0xFF8D887F),
    onTertiary = Color(0xFF161617),
    tertiaryContainer = Color(0xFF262629),
    onTertiaryContainer = Color(0xFFABA69C),
    background = Color(0xFF161617),
    onBackground = Color(0xFFE6E2D9),
    surface = Color(0xFF161617),
    onSurface = Color(0xFFE6E2D9),
    surfaceVariant = Color(0xFF1F1F21),
    onSurfaceVariant = Color(0xFF9D988E),
    surfaceContainerLowest = Color(0xFF1B1B1D),
    surfaceContainerLow = Color(0xFF1A1A1C),
    surfaceContainer = Color(0xFF1F1F21),
    surfaceContainerHigh = Color(0xFF252528),
    surfaceContainerHighest = Color(0xFF2B2B2E),
    outline = Color(0xFF3D3B37),
    outlineVariant = Color(0xFF2B2B2E),
    inverseSurface = Color(0xFFE6E2D9),
    inverseOnSurface = Color(0xFF161617),
    inversePrimary = Color(0xFFA23B32),
    error = Color(0xFFCE7368),
    onError = Color(0xFF2B1412),
)

@Volatile
private var cachedWenKaiFontFamily: FontFamily? = null
private val customFontCache = ConcurrentHashMap<String, FontFamily>()

fun loadWenKaiFontFamily(context: Context): FontFamily {
    cachedWenKaiFontFamily?.let { return it }
    val loaded = runCatching {
        val assets = context.applicationContext.assets
        FontFamily(
            Font(assetManager = assets, path = WENKAI_ASSET_PATH, weight = FontWeight.Normal),
            Font(assetManager = assets, path = WENKAI_ASSET_PATH, weight = FontWeight.Medium),
            Font(assetManager = assets, path = WENKAI_ASSET_PATH, weight = FontWeight.SemiBold),
        )
    }.getOrDefault(FontFamily.Serif)
    cachedWenKaiFontFamily = loaded
    return loaded
}

fun loadReaderFontFamily(context: Context, fontFile: File?): FontFamily {
    if (fontFile == null || !fontFile.isFile) {
        return loadWenKaiFontFamily(context)
    }
    val key = "${fontFile.absolutePath}|${fontFile.lastModified()}|${fontFile.length()}"
    customFontCache[key]?.let { return it }
    val nativeTf = runCatching {
        AndroidTypeface.Builder(fontFile).build()
    }.getOrNull() ?: return loadWenKaiFontFamily(context)
    val family = FontFamily(ComposeTypeface(nativeTf))
    customFontCache[key] = family
    return family
}

private val LocalShiikaColors = staticCompositionLocalOf { XuanExtendedColors }
private val LocalWenKaiFontFamily = staticCompositionLocalOf<FontFamily> { FontFamily.Serif }

object ShiikaThemeExtras {
    val colors: ShiikaExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalShiikaColors.current

    val wenKai: FontFamily
        @Composable
        @ReadOnlyComposable
        get() = LocalWenKaiFontFamily.current
}

// DESIGN.md §3.2
private fun shiikaTypography(wenKai: FontFamily) = Typography(
    headlineLarge = TextStyle(
        fontFamily = wenKai,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.08.em,
    ),
    headlineMedium = TextStyle(
        fontFamily = wenKai,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.12.em,
    ),
    titleLarge = TextStyle(
        fontFamily = wenKai,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.06.em,
    ),
    titleMedium = TextStyle(
        fontFamily = wenKai,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.04.em,
    ),
    titleSmall = TextStyle(
        fontFamily = wenKai,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.04.em,
    ),
    bodyLarge = TextStyle(
        fontFamily = wenKai,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.04.em,
    ),
    bodyMedium = TextStyle(
        fontFamily = wenKai,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.04.em,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.02.em,
    ),
    labelLarge = TextStyle(
        fontFamily = wenKai,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.06.em,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.02.em,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.02.em,
    ),
)

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun ShiikaTheme(
    themeKey: String = if (isSystemInDarkTheme()) "dark" else "xuan_paper",
    applySystemBars: Boolean = true,
    fontFile: File? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val activeFont = remember(
        context,
        fontFile?.absolutePath,
        fontFile?.lastModified(),
        fontFile?.length(),
    ) {
        loadReaderFontFamily(context, fontFile)
    }
    val typography = remember(activeFont) { shiikaTypography(activeFont) }

    val (colorScheme, extended) = when (themeKey) {
        "eye_care" -> EyeCareColorScheme to EyeCareExtendedColors
        "dark" -> NightInkDarkColorScheme to DarkExtendedColors
        else -> XuanLightColorScheme to XuanExtendedColors
    }

    if (applySystemBars) {
        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = view.context.findActivity()?.window ?: return@SideEffect
                val bgArgb = colorScheme.background.toArgb()
                @Suppress("DEPRECATION")
                window.statusBarColor = bgArgb
                @Suppress("DEPRECATION")
                window.navigationBarColor = bgArgb
                val controller = WindowInsetsControllerCompat(window, view)
                val lightIcons = !extended.isDark
                controller.isAppearanceLightStatusBars = lightIcons
                controller.isAppearanceLightNavigationBars = lightIcons
            }
        }
    }

    CompositionLocalProvider(
        LocalShiikaColors provides extended,
        LocalWenKaiFontFamily provides activeFont,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content,
        )
    }
}

// DESIGN.md §6.3: constrain content max width to 640dp centered on tablets/landscape.
@Composable
fun ResponsiveContentBox(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            content = content,
        )
    }
}
