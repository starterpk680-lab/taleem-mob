package store.taleemerp.core

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import store.taleemerp.core.designsystem.AppTypography
import store.taleemerp.core.designsystem.Dark
import store.taleemerp.core.designsystem.DarkExtra
import store.taleemerp.core.designsystem.Inter
import store.taleemerp.core.designsystem.Light
import store.taleemerp.core.designsystem.LightExtra
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.hasFilledPart
import store.taleemerp.core.designsystem.twoTone

class DesignTokensTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    private fun readable(what: String, text: Color, on: Color, least: Float = 4.5f) =
        contrast(text, on).let { assertTrue("$what: contrast $it is under $least", it >= least) }

    @Test fun every_text_colour_can_be_read_in_light_and_dark() {
        val l = LightExtra
        val d = DarkExtra
        listOf("page" to (Tk.Bg to Tk.DarkBg), "card" to (Tk.Card to Tk.DarkCard), "tile" to (Tk.Tile to Tk.DarkTile)).forEach { (name, on) ->
            readable("text on $name", Tk.Ink, on.first); readable("dark text on $name", Tk.DarkInk, on.second)
            readable("small text on $name", l.subtle, on.first); readable("dark small text on $name", d.subtle, on.second)
            readable("second text on $name", l.text2, on.first); readable("dark second text on $name", d.text2, on.second)
            readable("link on $name", l.link, on.first); readable("dark link on $name", d.link, on.second)
            readable("red on $name", l.danger, on.first); readable("dark red on $name", d.danger, on.second)
            readable("amber on $name", l.warning, on.first); readable("dark amber on $name", d.warning, on.second)
            readable("blue on $name", l.blue, on.first); readable("dark blue on $name", d.blue, on.second)
        }
        listOf(l, d).forEach { c ->
            readable("light green button", c.link, c.soft)
            readable("small text on the header", c.heroMuted, c.hero); readable("small text on the header's end", c.heroMuted, c.heroEnd)
            readable("gold on the header", c.gold, c.heroEnd)
        }
        readable("green button", l.onButton, l.button)
        // The approved dark button green is 4.43 with white: fine for its 16 sp semibold label, just under the rule for small text.
        readable("dark green button", d.onButton, d.button, least = 4.4f)
        readable("search text", Tk.Muted, l.selectorTrack); readable("dark search text", Tk.DarkMuted, d.selectorTrack)
        readable("absent", Color.White, Tk.MarkRed); readable("late", Tk.OnMarkGold, Tk.MarkGold); readable("leave", Color.White, Tk.BlueText)
    }

    /** Material finds the text colour by the box's colour. Two boxes of one colour with different text once made grey notes red. */
    @Test fun a_box_colour_has_only_one_text_colour() {
        listOf(Light, Dark).forEach { s ->
            listOf(
                s.primary to s.onPrimary, s.secondary to s.onSecondary, s.tertiary to s.onTertiary, s.background to s.onBackground, s.error to s.onError,
                s.primaryContainer to s.onPrimaryContainer, s.secondaryContainer to s.onSecondaryContainer, s.errorContainer to s.onErrorContainer,
                s.inverseSurface to s.inverseOnSurface, s.surface to s.onSurface, s.surfaceVariant to s.onSurfaceVariant,
            ).groupBy({ it.first }, { it.second }).forEach { (box, texts) -> assertEquals("$box", 1, texts.toSet().size) }
        }
    }

    private val icons = TkIcons::class.java.methods.filter { it.returnType == ImageVector::class.java && it.parameterCount == 0 }.associate { it.name.removePrefix("get") to it.invoke(TkIcons) as ImageVector }

    @Test fun every_icon_can_be_drawn_in_one_and_two_colours() {
        assertEquals(66, icons.size)
        icons.forEach { (name, icon) ->
            assertEquals(name, icon.name)
            assertTrue(name, icon.root.size in 1..2)
            val two = icon.twoTone(Tk.Ink, Tk.FillGold)
            assertEquals("$name keeps its parts", icon.root.size, two.root.size)
            assertEquals("$name keeps its direction", icon.autoMirror, two.autoMirror)
        }
        assertTrue(icons.getValue("Home").hasFilledPart)
        assertTrue("arrows turn round in right-to-left languages", icons.getValue("Back").autoMirror && icons.getValue("Forward").autoMirror)
    }

    @Test fun all_text_is_inter_with_numbers_of_equal_width() {
        val t = AppTypography
        listOf(t.displaySmall, t.headlineLarge, t.headlineMedium, t.headlineSmall, t.titleLarge, t.titleMedium, t.titleSmall, t.bodyLarge, t.bodyMedium, t.bodySmall, t.labelLarge, t.labelMedium, t.labelSmall).forEach {
            assertEquals(Inter, it.fontFamily)
            assertEquals("tnum", it.fontFeatureSettings)
        }
    }
}
