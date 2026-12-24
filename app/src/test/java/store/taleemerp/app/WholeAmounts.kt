package store.taleemerp.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.text.TextLayoutResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

private val AMOUNT = Regex("Rs[ \u00A0][0-9](?:[0-9.,]*[0-9])?")

/** An amount on the screen: its text and how much smaller than normal it is drawn (1 = normal size). */
internal data class ShownAmount(val text: String, val scale: Float)

/** Fails when a word is broken in two ("Atten-dance", or "Reject" with a letter on each line) or an amount of money is split or cut. */
internal fun SemanticsNodeInteractionsProvider.assertAmountsWhole(screen: String): List<ShownAmount> =
    onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().flatMap { node ->
        val r = layoutOf(node) ?: return@flatMap emptyList<ShownAmount>()
        val text = r.layoutInput.text.text
        for (line in 0 until r.lineCount - 1) {
            val end = r.getLineEnd(line)
            if (end !in 1 until text.length || !text[end - 1].isLetter() || !text[end].isLetter()) continue
            // The test computer counts "Gulshan-e-Iqbal" as three words, so nothing can be said about those.
            val word = text.substring(0, end).takeLastWhile { !it.isWhitespace() } + text.substring(end).takeWhile { !it.isWhitespace() }
            assertTrue("$screen: \"$word\" of \"$text\" is broken", '-' in word)
        }
        AMOUNT.findAll(text).map { m ->
            val line = r.getLineForOffset(m.range.first)
            assertEquals("$screen: \"${m.value}\" is split over two lines", line, r.getLineForOffset(m.range.last))
            assertTrue("$screen: \"${m.value}\" is cut", m.range.last < r.getLineEnd(line, visibleEnd = true) && r.getLineRight(line) - r.getLineLeft(line) <= r.size.width + 1f)
            ShownAmount(m.value, if (r.size.width == 0) 1f else node.boundsInRoot.width / r.size.width)
        }.toList()
    }

private fun layoutOf(node: SemanticsNode): TextLayoutResult? {
    val out = mutableListOf<TextLayoutResult>()
    node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(out)
    return out.firstOrNull()
}
