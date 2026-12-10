package store.taleemerp.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** TaleemERP brand colours, the same as the website (light and dark). */
object Brand {
    val Primary = Color(0xFF0B7A5C)
    val PrimaryDark = Color(0xFF22C58B)
    val Secondary = Color(0xFF4F46E5)
    val SecondaryDark = Color(0xFF818CF8)
    val Accent = Color(0xFFF59E0B)
    val Navy = Color(0xFF0B1324)
    val Success = Color(0xFF15803D)
    val Warning = Color(0xFFD97706)
    val Danger = Color(0xFFDC2626)
}

private val Light = lightColorScheme(
    primary = Brand.Primary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5F2E7),
    onPrimaryContainer = Color(0xFF00382A),
    secondary = Brand.Secondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E1FC),
    onSecondaryContainer = Color(0xFF1E1A6B),
    tertiary = Brand.Accent,
    onTertiary = Color(0xFF3A2400),
    background = Color(0xFFF6F8FA),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEEF2F6),
    onSurfaceVariant = Color(0xFF5B6B80),
    surfaceContainer = Color(0xFFF1F4F8),
    surfaceContainerHigh = Color(0xFFEAEFF4),
    outline = Color(0xFFCBD3DE),
    outlineVariant = Color(0xFFE3E8EF),
    error = Brand.Danger,
    onError = Color.White,
)

private val Dark = darkColorScheme(
    primary = Brand.PrimaryDark,
    onPrimary = Color(0xFF00281D),
    primaryContainer = Color(0xFF0E4A39),
    onPrimaryContainer = Color(0xFFC3F4E0),
    secondary = Brand.SecondaryDark,
    onSecondary = Color(0xFF14105A),
    secondaryContainer = Color(0xFF2C2A73),
    onSecondaryContainer = Color(0xFFE2E1FC),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF3A2400),
    background = Color(0xFF0A101D),
    onBackground = Color(0xFFE5EAF2),
    surface = Color(0xFF111A2B),
    onSurface = Color(0xFFE5EAF2),
    surfaceVariant = Color(0xFF18233A),
    onSurfaceVariant = Color(0xFF93A1B6),
    surfaceContainer = Color(0xFF141E31),
    surfaceContainerHigh = Color(0xFF1A2539),
    outline = Color(0xFF34425E),
    outlineVariant = Color(0xFF1F2B44),
    error = Color(0xFFF05252),
    onError = Color.White,
)

/** Extra colours Material 3 has no slot for. */
@Immutable
data class TaleemColors(val success: Color, val warning: Color, val hero: Color, val onHero: Color)

val LocalTaleemColors = staticCompositionLocalOf { TaleemColors(Brand.Success, Brand.Warning, Brand.Navy, Color.White) }

private val AppTypography = Typography().run {
    copy(
        headlineLarge = headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold),
        bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

enum class ThemeMode { System, Light, Dark }

/** App theme. The system font is used on purpose: no font download, instant start. */
@Composable
fun TaleemTheme(mode: ThemeMode = ThemeMode.System, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val scheme: ColorScheme = if (dark) Dark else Light
    val extra = if (dark) {
        TaleemColors(success = Color(0xFF22C55E), warning = Color(0xFFF59E0B), hero = Color(0xFF070C17), onHero = Color.White)
    } else {
        TaleemColors(success = Brand.Success, warning = Brand.Warning, hero = Brand.Navy, onHero = Color.White)
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalTaleemColors provides extra) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
