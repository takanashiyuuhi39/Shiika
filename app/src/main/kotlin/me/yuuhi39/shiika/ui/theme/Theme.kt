package me.yuuhi39.shiika.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val XuanLightColorScheme = lightColorScheme(
    primary = Color(0xFF9E3B33),
    onPrimary = Color(0xFFFDF8F5),
    primaryContainer = Color(0xFFF4DFDC),
    onPrimaryContainer = Color(0xFF42120E),
    secondary = Color(0xFF3D5A6C),
    onSecondary = Color(0xFFF6FAFC),
    secondaryContainer = Color(0xFFDCE6EC),
    onSecondaryContainer = Color(0xFF162934),
    tertiary = Color(0xFF6B5E4C),
    onTertiary = Color(0xFFFDFBF7),
    tertiaryContainer = Color(0xFFECE4D6),
    onTertiaryContainer = Color(0xFF282017),
    background = Color(0xFFF8F5EE),
    onBackground = Color(0xFF1F1E1C),
    surface = Color(0xFFF8F5EE),
    onSurface = Color(0xFF1F1E1C),
    surfaceVariant = Color(0xFFEDE7DC),
    onSurfaceVariant = Color(0xFF5D5952),
    surfaceContainerLowest = Color(0xFFFDFBF7),
    surfaceContainerLow = Color(0xFFF3EFE6),
    surfaceContainer = Color(0xFFF0EBE1),
    surfaceContainerHigh = Color(0xFFE9E2D5),
    surfaceContainerHighest = Color(0xFFE1D9C9),
    outline = Color(0xFFD6CEC0),
    outlineVariant = Color(0xFFE3DCD0),
    error = Color(0xFF9E3B33),
    onError = Color(0xFFFFFFFF),
)

private val NightInkDarkColorScheme = darkColorScheme(
    primary = Color(0xFFD47970),
    onPrimary = Color(0xFF3A120E),
    primaryContainer = Color(0xFF5B2520),
    onPrimaryContainer = Color(0xFFF9DDD9),
    secondary = Color(0xFF8AA8BA),
    onSecondary = Color(0xFF132733),
    secondaryContainer = Color(0xFF253C4A),
    onSecondaryContainer = Color(0xFFD4E4EE),
    tertiary = Color(0xFFC2B29A),
    onTertiary = Color(0xFF2D251B),
    tertiaryContainer = Color(0xFF453A2C),
    onTertiaryContainer = Color(0xFFEBE0CE),
    background = Color(0xFF171614),
    onBackground = Color(0xFFEAE4D8),
    surface = Color(0xFF171614),
    onSurface = Color(0xFFEAE4D8),
    surfaceVariant = Color(0xFF2A2622),
    onSurfaceVariant = Color(0xFFA9A195),
    surfaceContainerLowest = Color(0xFF12110F),
    surfaceContainerLow = Color(0xFF1E1C19),
    surfaceContainer = Color(0xFF24211E),
    surfaceContainerHigh = Color(0xFF2D2925),
    surfaceContainerHighest = Color(0xFF37322D),
    outline = Color(0xFF454039),
    outlineVariant = Color(0xFF332F2A),
    error = Color(0xFFE28E86),
    onError = Color(0xFF3F130F),
)

private val ShiikaTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 34.sp,
        letterSpacing = 0.5.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.3.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 19.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 26.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp,
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
)

@Composable
fun ShiikaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) NightInkDarkColorScheme else XuanLightColorScheme,
        typography = ShiikaTypography,
        content = content,
    )
}
