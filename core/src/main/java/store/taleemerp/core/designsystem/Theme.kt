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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import store.taleemerp.core.R

/**
 * Design tokens. Colours are the TaleemERP website's own (resources/css/app.css), so the
 * app and the website look like one product: green #0b7a5c, amber accent, navy sidebar
 * #0b1324 and the same greys; dark mode uses the website's dark values.
 */
object Tk {
    val Navy900 = Color(0xFF0B1324)
    val Navy950 = Color(0xFF070C17)
    val Green600 = Color(0xFF0B7A5C)
    val Green700 = Color(0xFF086049)
    val Green50 = Color(0xFFE7F3EE)
    val Green200 = Color(0xFFB5DCCB)
    val Green300 = Color(0xFF22C58B)
    val Gold400 = Color(0xFFF59E0B)
    val Cream100 = Color(0xFFF5EFD6)
    val Bg = Color(0xFFF6F8FA)
    val Surface = Color.White
    val Border = Color(0xFFE3E8EF)
    val BorderInput = Color(0xFFDCE3EB)
    val Divider = Color(0xFFEEF2F6)
    val Text = Color(0xFF0F172A)
    val Text2 = Color(0xFF334155)
    val Text3 = Color(0xFF475569)
    val Muted = Color(0xFF5B6B80)
    val Subtle = Color(0xFF94A3B8)
    val Dash = Color(0xFFCBD5E1)
    val Track = Color(0xFFEEF2F6)
    val Red600 = Color(0xFFC2412D)
    val Red50 = Color(0xFFFDECEA)
    val Red200 = Color(0xFFF5C2BA)
    val Amber700 = Color(0xFFA16207)
    val Amber50 = Color(0xFFFDF3DC)
    val Amber200 = Color(0xFFF1D79A)
    val Purple700 = Color(0xFF6D28D9)
    val Purple50 = Color(0xFFEFE9FD)
    val Blue600 = Color(0xFF2563EB)
    val Blue50 = Color(0xFFE7F0FB)
    val NotifDot = Color(0xFFE85D4A)
    val HeroGlow = Color(0xFF0F3B33)
    // Deep green header (2026 refresh): the website's green, darkened, with a warm lamp glow.
    val Forest900 = Color(0xFF15372F)
    val Forest950 = Color(0xFF0E2822)
    val ForestGlow = Color(0xFF2B6152)
    val LampGlow = Color(0xFFF2C46B)

    // Dark mode
    val DarkBg = Color(0xFF0A101D)
    val DarkSurface = Color(0xFF111A2B)
    val DarkBorder = Color(0xFF1F2B44) // website dark border
    val DarkText = Color(0xFFE5EAF2)
    val DarkMuted = Color(0xFF93A1B6)
}

/** TaleemERP brand colours (kept for older code; the same green as the design handoff). */
object Brand {
    val Primary = Tk.Green600
    val PrimaryDark = Tk.Green300
    val Secondary = Color(0xFF4F46E5)
    val SecondaryDark = Color(0xFF818CF8)
    val Accent = Tk.Gold400
    val Navy = Tk.Navy900
    val Success = Tk.Green600
    val Warning = Tk.Amber700
    val Danger = Tk.Red600
}

private val Light = lightColorScheme(
    primary = Tk.Green600,
    onPrimary = Color.White,
    primaryContainer = Tk.Green50,
    onPrimaryContainer = Tk.Green700,
    secondary = Tk.Navy900,
    onSecondary = Color.White,
    secondaryContainer = Tk.Green50,
    onSecondaryContainer = Tk.Green700,
    tertiary = Tk.Gold400,
    onTertiary = Tk.Navy900,
    background = Tk.Bg,
    onBackground = Tk.Text,
    surface = Tk.Surface,
    onSurface = Tk.Text,
    surfaceVariant = Tk.Track,
    onSurfaceVariant = Tk.Muted,
    surfaceContainerLowest = Tk.Surface,
    surfaceContainerLow = Tk.Surface,
    surfaceContainer = Tk.Surface,
    surfaceContainerHigh = Tk.Surface,
    surfaceContainerHighest = Tk.Surface,
    surfaceBright = Tk.Surface,
    outline = Tk.BorderInput,
    outlineVariant = Tk.Border,
    error = Tk.Red600,
    onError = Color.White,
    errorContainer = Tk.Red50,
    onErrorContainer = Tk.Red600,
    inverseSurface = Tk.Navy900,
    inverseOnSurface = Color.White,
    scrim = Color(0x990C1424),
)

private val Dark = darkColorScheme(
    primary = Tk.Green300,
    onPrimary = Color(0xFF0B1220),
    primaryContainer = Color(0xFF143D2E),
    onPrimaryContainer = Tk.Green300,
    secondary = Tk.Green300,
    onSecondary = Tk.Navy900,
    secondaryContainer = Color(0xFF143D2E),
    onSecondaryContainer = Tk.Green300,
    tertiary = Tk.Gold400,
    onTertiary = Tk.Navy900,
    background = Tk.DarkBg,
    onBackground = Tk.DarkText,
    surface = Tk.DarkSurface,
    onSurface = Tk.DarkText,
    surfaceVariant = Color(0xFF18233A),
    onSurfaceVariant = Tk.DarkMuted,
    surfaceContainerLowest = Tk.DarkSurface,
    surfaceContainerLow = Tk.DarkSurface,
    surfaceContainer = Tk.DarkSurface,
    surfaceContainerHigh = Color(0xFF15203A),
    surfaceContainerHighest = Color(0xFF15203A),
    surfaceBright = Color(0xFF15203A),
    outline = Color(0x24FFFFFF),
    outlineVariant = Tk.DarkBorder,
    error = Color(0xFFF07A66),
    onError = Tk.Navy900,
    errorContainer = Color(0xFF3B1A16),
    onErrorContainer = Color(0xFFF5C2BA),
    inverseSurface = Tk.DarkText,
    inverseOnSurface = Tk.Navy900,
    scrim = Color(0xCC000000),
)

/** Extra colours Material 3 has no slot for. New fields go last (older code builds this by position). */
@Immutable
data class TaleemColors(
    val success: Color,
    val warning: Color,
    val hero: Color,
    val onHero: Color,
    val successBg: Color = Tk.Green50,
    val successBorder: Color = Tk.Green200,
    val warningBg: Color = Tk.Amber50,
    val warningBorder: Color = Tk.Amber200,
    val danger: Color = Tk.Red600,
    val dangerBg: Color = Tk.Red50,
    val dangerBorder: Color = Tk.Red200,
    val border: Color = Tk.Border,
    val borderInput: Color = Tk.BorderInput,
    val divider: Color = Tk.Divider,
    val text2: Color = Tk.Text2,
    val subtle: Color = Tk.Subtle,
    val dash: Color = Tk.Dash,
    val track: Color = Tk.Track,
    val gold: Color = Tk.Gold400,
    val cream: Color = Tk.Cream100,
    val heroIcon: Color = Tk.Green300,
    val purple: Color = Tk.Purple700,
    val purpleBg: Color = Tk.Purple50,
    val blue: Color = Tk.Blue600,
    val blueBg: Color = Tk.Blue50,
    val dot: Color = Tk.NotifDot,
    val selected: Color = Tk.Navy900,
    val onSelected: Color = Color.White,
    val pressed: Color = Tk.Bg,
    val dark: Boolean = false,
)

private val LightExtra = TaleemColors(success = Tk.Green600, warning = Tk.Amber700, hero = Tk.Forest900, onHero = Color.White, selected = Tk.Green600)

private val DarkExtra = TaleemColors(
    success = Tk.Green300, warning = Color(0xFFE9B949), hero = Tk.Forest950, onHero = Color.White,
    successBg = Color(0xFF143D2E), successBorder = Color(0xFF1F5C44),
    warningBg = Color(0xFF3A2C0E), warningBorder = Color(0xFF6B5216),
    danger = Color(0xFFF07A66), dangerBg = Color(0xFF3B1A16), dangerBorder = Color(0xFF6E2C22),
    border = Tk.DarkBorder, borderInput = Color(0x24FFFFFF), divider = Color(0x0FFFFFFF),
    text2 = Color(0xFFCBD5E1), subtle = Color(0xFF7C8AA0), dash = Color(0x33FFFFFF), track = Color(0xFF18233A),
    purple = Color(0xFFB79CFB), purpleBg = Color(0xFF2A2145), blue = Color(0xFF8AB4F8), blueBg = Color(0xFF16284A),
    selected = Tk.Green600, onSelected = Color.White, pressed = Color(0xFF15203A), dark = true,
)

val LocalTaleemColors = staticCompositionLocalOf { LightExtra }

/** Plus Jakarta Sans (bundled, no download). Urdu falls back to the phone's own font. */
val Jakarta = FontFamily(
    Font(R.font.jakarta_400, FontWeight.Normal),
    Font(R.font.jakarta_500, FontWeight.Medium),
    Font(R.font.jakarta_600, FontWeight.SemiBold),
    Font(R.font.jakarta_700, FontWeight.Bold),
)

/** Instrument Serif Italic: only for the gold accent words in hero headlines. */
val InstrumentSerif = FontFamily(Font(R.font.instrument_serif_italic, FontWeight.Normal, FontStyle.Italic))

private fun s(size: Float, weight: FontWeight, line: Float, spacing: Float = 0f) =
    TextStyle(fontFamily = Jakarta, fontSize = size.sp, fontWeight = weight, lineHeight = line.sp, letterSpacing = spacing.em)

/** Type scale from the handoff, mapped onto Material slots. */
val AppTypography = Typography(
    displaySmall = s(27f, FontWeight.Bold, 29f, -0.02f), // hero headline
    headlineLarge = s(28f, FontWeight.Bold, 34f, -0.02f), // big number (dark summary)
    headlineMedium = s(24f, FontWeight.Bold, 30f, -0.01f), // large screen title
    headlineSmall = s(24f, FontWeight.SemiBold, 30f), // stat value
    titleLarge = s(18f, FontWeight.Bold, 24f), // header title
    titleMedium = s(15f, FontWeight.SemiBold, 20f), // card title, names
    titleSmall = s(14f, FontWeight.SemiBold, 19f),
    bodyLarge = s(15f, FontWeight.Medium, 21f), // inputs
    bodyMedium = s(14f, FontWeight.Medium, 20f), // row titles
    bodySmall = s(12.5f, FontWeight.Normal, 17f), // captions, subtitles
    labelLarge = s(15f, FontWeight.SemiBold, 20f), // buttons
    labelMedium = s(13f, FontWeight.SemiBold, 17f), // chips, links
    labelSmall = s(11.5f, FontWeight.SemiBold, 15f), // badges, tile labels
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp), // small icon buttons
    small = RoundedCornerShape(12.dp), // inputs, search field
    medium = RoundedCornerShape(13.dp), // buttons, segment tiles
    large = RoundedCornerShape(16.dp), // cards, quick tiles
    extraLarge = RoundedCornerShape(20.dp), // hero, bottom sheets
)

enum class ThemeMode { System, Light, Dark }

@Composable
fun TaleemTheme(mode: ThemeMode = ThemeMode.System, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val scheme: ColorScheme = if (dark) Dark else Light
    CompositionLocalProvider(LocalTaleemColors provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes, content = content)
    }
}
