package store.taleemerp.app

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules of docs/DESIGN.md, "Motion", read from the code itself: all timings are in Motion.kt. */
class MotionRulesTest {
    private val code: List<Pair<String, String>> = listOf(File("src/main/java"), File("../core/src/main/java"))
        .flatMap { it.walkTopDown().filter { f -> f.extension == "kt" && f.name != "Motion.kt" } }
        .map { it.name to it.readLines().filterNot { l -> l.trimStart().startsWith("import ") || l.trimStart().startsWith("*") || l.trimStart().startsWith("//") }.joinToString("\n") }

    private fun found(pattern: String, unless: (String) -> Boolean = { false }) = code.flatMap { (file, text) ->
        Regex(pattern).findAll(text).filterNot { unless(text.substring(it.range.first, minOf(text.length, it.range.first + 420))) }.map { "$file: ${text.substring(it.range.first, minOf(text.length, it.range.first + 90)).trim()}" }
    }

    @Test
    fun the_code_was_read() = assertTrue("${code.size} files", code.size > 40)

    @Test
    fun no_screen_has_timings_of_its_own() {
        assertEquals(emptyList<String>(), found("""\b(tween|spring|keyframes|repeatable)\s*(<[^>]*>)?\("""))
        assertEquals("animations without a timing from Motion", emptyList<String>(), found("""\banimate(Color|Dp|Float|Int|IntOffset|Offset|Size)AsState\(""") { "Motion." in it })
        assertEquals("fades and slides without a timing from Motion", emptyList<String>(), found("""\b(fadeIn|fadeOut|scaleIn|scaleOut|slide(In|Out)(Horizontally|Vertically))\s*(\{|\((?!Motion\.))"""))
    }

    @Test
    fun nothing_moves_without_an_end_and_no_height_is_animated() {
        assertEquals(emptyList<String>(), found("""rememberInfiniteTransition|infiniteRepeatable"""))
        assertEquals(emptyList<String>(), found("""animateContentSize|expandVertically|shrinkVertically|expandHorizontally|shrinkHorizontally|expandIn|shrinkOut"""))
    }

    @Test
    fun every_sheet_moves_the_same_way() = assertEquals(emptyList<String>(), found("""\bModalBottomSheet\(""").filterNot { it.startsWith("Sheet.kt") })
}
