package store.taleemerp.core.designsystem

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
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
 * Design tokens (docs/DESIGN.md). Raw values only: screens use [MaterialTheme] and
 * [LocalTaleemColors], which pick the light or the dark one.
 *
 * Colour must mean something: green is good or "tap here", gold needs attention, red is a
 * problem, blue is information. No pastel blocks, no colour just to tell cards apart.
 */
object Tk {
    val Bg = Color(0xFFF4F6FB)
    val Card = Color(0xFFFFFFFF)
    val Ink = Color(0xFF101B2E)
    val Ink2 = Color(0xFF46546C)
    val Muted = Color(0xFF5A6880)
    val Hairline = Color(0xFFC3CCD9)
    val Line = Color(0xFFE8ECF3)
    val Green = Color(0xFF0B7A5C)
    val GreenText = Color(0xFF07604A)
    val GreenSoft = Color(0xFFDDF3EA)
    val HeroStart = Color(0xFF0D1B2E)
    val HeroEnd = Color(0xFF0E4A44)
    val Tile = Color(0xFFF0F3F6)
    val Track = Color(0xFFEDF0F6)
    val SelectorTrack = Color(0xFFE6EAF1)
    val SelectorThumb = Color(0xFFFFFFFF)
    val RedText = Color(0xFFBE2B1E)
    val AmberText = Color(0xFF8F5200)
    val BlueText = Color(0xFF2450C8)
    /** Only so that Material can tell an error box from a quiet one; the app draws errors on a white card. */
    val RedSoft = Color(0xFFFFE4E1)

    val DarkBg = Color(0xFF0B1220)
    val DarkCard = Color(0xFF151F31)
    val DarkInk = Color(0xFFEAF0F8)
    val DarkInk2 = Color(0xFFB9C5D8)
    val DarkMuted = Color(0xFF9DABC0)
    val DarkHairline = Color(0xFF3B4A66)
    val DarkLine = Color(0xFF233049)
    val DarkGreen = Color(0xFF0F8867)
    val DarkGreenText = Color(0xFF5FE0B2)
    val DarkGreenSoft = Color(0xFF123B30)
    val DarkHeroStart = Color(0xFF060C16)
    val DarkHeroEnd = Color(0xFF0A332E)
    val DarkTile = Color(0xFF1F2B41)
    val DarkTrack = Color(0xFF202C42)
    val DarkSelectorTrack = Color(0xFF1A2438)
    val DarkSelectorThumb = Color(0xFF3A4966)
    val DarkRedText = Color(0xFFFF9C90)
    val DarkAmberText = Color(0xFFFFC766)
    val DarkBlueText = Color(0xFF9DBBFF)
    val DarkRedSoft = Color(0xFF43201D)

    // Status dots, the same in light and dark
    val Good = Color(0xFF16A877)
    val Attention = Color(0xFFF0A21B)
    val Problem = Color(0xFFE5402F)
    val Information = Color(0xFF3D74F0)

    // Solid marks (attendance letters, calendar days)
    val MarkRed = Color(0xFFD23B2C)
    val MarkGold = Color(0xFFF5B23B)
    val OnMarkGold = Color(0xFF3A2600)

    // The filled part of an icon
    val FillGreen = Color(0xFF6FDDB2)
    val FillGold = Color(0xFFFFC95C)
    val FillRed = Color(0xFFFF9D8F)
    val DarkFillGreen = Color(0xFF16805F)
    val DarkFillGold = Color(0xFF94681A)
    val DarkFillRed = Color(0xFF9A4036)

    // On the dark header, the same in light and dark
    val HeroMuted = Color(0xFFB9CFD2)
    val HeroGreen = Color(0xFF5FE0B2)
    val HeroRed = Color(0xFFFF9C90)
    val Cream = Color(0xFFFFF6DF)
}

internal val Light = lightColorScheme(
    primary = Tk.Green,
    onPrimary = Color.White,
    primaryContainer = Tk.GreenSoft,
    onPrimaryContainer = Tk.GreenText,
    secondary = Tk.Ink,
    onSecondary = Color.White,
    secondaryContainer = Tk.GreenSoft,
    onSecondaryContainer = Tk.GreenText,
    tertiary = Tk.BlueText,
    onTertiary = Color.White,
    background = Tk.Bg,
    onBackground = Tk.Ink,
    surface = Tk.Card,
    onSurface = Tk.Ink,
    surfaceVariant = Tk.Tile,
    onSurfaceVariant = Tk.Muted,
    surfaceContainerLowest = Tk.Card,
    surfaceContainerLow = Tk.Card,
    surfaceContainer = Tk.Card,
    surfaceContainerHigh = Tk.Card,
    surfaceContainerHighest = Tk.SelectorTrack,
    surfaceBright = Tk.Card,
    outline = Tk.Hairline,
    outlineVariant = Tk.Hairline.copy(alpha = 0.7f),
    error = Tk.RedText,
    onError = Color.White,
    errorContainer = Tk.RedSoft,
    onErrorContainer = Tk.RedText,
    surfaceTint = Tk.Card, // raised bars stay white instead of turning greenish
    inverseSurface = Tk.HeroStart,
    inverseOnSurface = Color.White,
    scrim = Color(0xFF060C16),
)

/**
 * In dark mode [ColorScheme.primary] is the light green for text, links and icons. Filled buttons
 * use [TaleemColors.button], a darker green with white text.
 */
internal val Dark = darkColorScheme(
    primary = Tk.DarkGreenText,
    onPrimary = Tk.DarkBg,
    primaryContainer = Tk.DarkGreenSoft,
    onPrimaryContainer = Tk.DarkGreenText,
    secondary = Tk.DarkInk,
    onSecondary = Tk.DarkCard,
    secondaryContainer = Tk.DarkGreenSoft,
    onSecondaryContainer = Tk.DarkGreenText,
    tertiary = Tk.DarkBlueText,
    onTertiary = Tk.DarkBg,
    background = Tk.DarkBg,
    onBackground = Tk.DarkInk,
    surface = Tk.DarkCard,
    onSurface = Tk.DarkInk,
    surfaceVariant = Tk.DarkTile,
    onSurfaceVariant = Tk.DarkMuted,
    surfaceContainerLowest = Tk.DarkCard,
    surfaceContainerLow = Tk.DarkCard,
    surfaceContainer = Tk.DarkCard,
    surfaceContainerHigh = Tk.DarkCard,
    surfaceContainerHighest = Tk.DarkSelectorTrack,
    surfaceBright = Tk.DarkTile,
    outline = Tk.DarkHairline,
    outlineVariant = Tk.DarkHairline.copy(alpha = 0.7f),
    error = Tk.DarkRedText,
    onError = Tk.DarkBg,
    errorContainer = Tk.DarkRedSoft,
    onErrorContainer = Tk.DarkRedText,
    surfaceTint = Tk.DarkCard,
    inverseSurface = Tk.DarkInk,
    inverseOnSurface = Tk.DarkCard,
    scrim = Color(0xFF060C16),
)

/** Colours Material 3 has no slot for. */
@Immutable
data class TaleemColors(
    // Coloured text
    val success: Color,
    val warning: Color,
    val danger: Color,
    val blue: Color,
    // Buttons and links
    val button: Color,
    val onButton: Color,
    val soft: Color,
    val link: Color,
    // Dark header
    val hero: Color,
    val heroEnd: Color,
    // Lines and quiet areas
    val border: Color,
    val cardEdge: Color,
    val divider: Color,
    val dash: Color,
    val track: Color,
    val tile: Color,
    val selectorTrack: Color,
    val selectorThumb: Color,
    val text2: Color,
    val subtle: Color,
    // The filled part of an icon
    val fillGreen: Color,
    val fillGold: Color,
    val fillRed: Color,
    val dark: Boolean,
    // The same in light and dark
    val onHero: Color = Color.White,
    val heroMuted: Color = Tk.HeroMuted,
    val heroIcon: Color = Tk.HeroGreen,
    val gold: Color = Tk.FillGold,
    val cream: Color = Tk.Cream,
    val good: Color = Tk.Good,
    val attention: Color = Tk.Attention,
    val problem: Color = Tk.Problem,
    val information: Color = Tk.Information,
)

internal val LightExtra = TaleemColors(
    success = Tk.GreenText, warning = Tk.AmberText, danger = Tk.RedText, blue = Tk.BlueText,
    button = Tk.Green, onButton = Color.White, soft = Tk.GreenSoft, link = Tk.GreenText,
    hero = Tk.HeroStart, heroEnd = Tk.HeroEnd,
    border = Tk.Line, cardEdge = Tk.Line, divider = Tk.Hairline.copy(alpha = 0.7f), dash = Tk.Hairline, track = Tk.Track, tile = Tk.Tile,
    selectorTrack = Tk.SelectorTrack, selectorThumb = Tk.SelectorThumb, text2 = Tk.Ink2, subtle = Tk.Muted,
    fillGreen = Tk.FillGreen, fillGold = Tk.FillGold, fillRed = Tk.FillRed, dark = false,
)

internal val DarkExtra = TaleemColors(
    success = Tk.DarkGreenText, warning = Tk.DarkAmberText, danger = Tk.DarkRedText, blue = Tk.DarkBlueText,
    button = Tk.DarkGreen, onButton = Color.White, soft = Tk.DarkGreenSoft, link = Tk.DarkGreenText,
    hero = Tk.DarkHeroStart, heroEnd = Tk.DarkHeroEnd,
    border = Tk.DarkLine, cardEdge = Tk.DarkCard, divider = Tk.DarkHairline.copy(alpha = 0.7f), dash = Tk.DarkHairline, track = Tk.DarkTrack, tile = Tk.DarkTile,
    selectorTrack = Tk.DarkSelectorTrack, selectorThumb = Tk.DarkSelectorThumb, text2 = Tk.DarkInk2, subtle = Tk.DarkMuted,
    fillGreen = Tk.DarkFillGreen, fillGold = Tk.DarkFillGold, fillRed = Tk.DarkFillRed, dark = true,
)

val LocalTaleemColors = staticCompositionLocalOf { LightExtra }

/** Sizes every screen shares. */
object Dimens {
    val Side = 16.dp
    val Gap = 14.dp
    val Button = 54.dp
    val Row = 66.dp
    val Touch = 44.dp
    val Hairline = 0.6.dp
}

val CardShape = RoundedCornerShape(22.dp)
val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
val InputShape = RoundedCornerShape(16.dp)
val ButtonShape: Shape = CircleShape

/** Inter (bundled, no download). Urdu falls back to the phone's own font. */
val Inter = FontFamily(
    Font(R.font.inter_400, FontWeight.Normal),
    Font(R.font.inter_500, FontWeight.Medium),
    Font(R.font.inter_600, FontWeight.SemiBold),
    Font(R.font.inter_700, FontWeight.Bold),
)

/** Instrument Serif Italic: only for the accent words in the home banner. */
val InstrumentSerif = FontFamily(Font(R.font.instrument_serif_italic, FontWeight.Normal, FontStyle.Italic))

/** Tabular numbers everywhere: money, marks and times line up and do not jump when they change. */
private fun s(size: Float, weight: FontWeight, line: Float, spacing: Float = 0f) =
    TextStyle(fontFamily = Inter, fontSize = size.sp, fontWeight = weight, lineHeight = line.sp, letterSpacing = spacing.em, fontFeatureSettings = "tnum")

private const val TIGHT = -0.024f

/** Type scale, mapped onto Material's names. */
val AppTypography = Typography(
    displaySmall = s(22f, FontWeight.Bold, 27f, TIGHT), // home banner
    headlineLarge = s(34f, FontWeight.Bold, 38f, TIGHT), // large title of a screen
    headlineMedium = s(26f, FontWeight.Bold, 31f, TIGHT), // big amount, title of a form
    headlineSmall = s(24f, FontWeight.Bold, 29f, TIGHT), // number in a card
    titleLarge = s(18f, FontWeight.Bold, 23f, TIGHT), // section title
    titleMedium = s(15.5f, FontWeight.SemiBold, 21f), // row title
    titleSmall = s(15f, FontWeight.SemiBold, 20f),
    bodyLarge = s(15f, FontWeight.Normal, 21.5f), // body
    bodyMedium = s(15f, FontWeight.Normal, 21.5f), // body
    bodySmall = s(13.5f, FontWeight.Normal, 18.5f), // small text
    labelLarge = s(16f, FontWeight.SemiBold, 21f), // buttons
    labelMedium = s(14f, FontWeight.SemiBold, 19f), // chips, links
    labelSmall = s(12.5f, FontWeight.Medium, 16.5f), // counters, times
)

/** Labels under the bottom tabs. */
val TabLabel = s(11.5f, FontWeight.SemiBold, 14f)

/** Text that is typed in. */
val InputText = s(16f, FontWeight.Normal, 22f)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(14.dp), // menus, plain text fields
    small = RoundedCornerShape(16.dp), // inputs, notes inside a card
    medium = RoundedCornerShape(18.dp),
    large = CardShape,
    extraLarge = RoundedCornerShape(28.dp), // sheets, dialogs
)

/**
 * Titles are large already. With very large phone text they grow only a little more, so a word such
 * as "Certificates" never breaks in two on a small phone. Everything else grows as the person asked.
 */
@Composable
fun TextStyle.titleScaled(most: Float = 1.2f): TextStyle {
    val scale = LocalDensity.current.fontScale
    return if (scale <= most) this else copy(fontSize = fontSize * (most / scale), lineHeight = lineHeight * (most / scale))
}

enum class ThemeMode { System, Light, Dark }

private val LightPress = PressTint(Tk.Ink.copy(alpha = 0.06f))
private val DarkPress = PressTint(Color.White.copy(alpha = 0.07f))

@Composable
fun TaleemTheme(mode: ThemeMode = ThemeMode.System, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val scheme: ColorScheme = if (dark) Dark else Light
    CompositionLocalProvider(LocalTaleemColors provides if (dark) DarkExtra else LightExtra) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, shapes = AppShapes) {
            CompositionLocalProvider(LocalIndication provides if (dark) DarkPress else LightPress, content = content)
        }
    }
}
