package store.taleemerp.core.designsystem

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import store.taleemerp.core.R

/** Noto Nastaliq Urdu (bundled, Urdu letters only): the handwriting style of Urdu books and newspapers. */
val Nastaleeq = FontFamily(Font(R.font.noto_nastaliq_400, FontWeight.Normal), Font(R.font.noto_nastaliq_600, FontWeight.SemiBold))

/** Which parts of a text are Urdu. */
object Urdu {
    /** What the font has. A word with any other letter (Sindhi, Pashto) stays in the phone's own font, whole. */
    private const val HAS = "ءآأؤئابپتٹثجچحخدڈذرڑزژسشصضطظعغفقکكگلمنںوہهھۂۃةیيىےۓۀ" +
        "\u064B\u064C\u064D\u064E\u064F\u0650\u0651\u0652\u0654\u0670\u0610\u0611\u0612\u0613" +
        "۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩۔،؟؛٪٫٬\u200C\u200D\uFDF2\uFDFA"

    private fun arabic(c: Char) = c in '\u0600'..'\u06FF' || c in '\u0750'..'\u077F' || c in '\u08A0'..'\u08FF' || c in '\uFB50'..'\uFDFF' || c in '\uFE70'..'\uFEFC' || c == '\u200C' || c == '\u200D'

    /** Each run of Arabic letters without a space that the font has completely. */
    fun parts(text: String): List<IntRange> {
        val found = mutableListOf<IntRange>()
        var i = 0
        while (i < text.length) {
            if (!arabic(text[i])) { i++; continue }
            val from = i
            while (i < text.length && arabic(text[i])) i++
            if ((from until i).all { text[it] in HAS }) {
                val last = found.lastOrNull()
                // Words of one sentence are one part: the spaces between them belong to it.
                if (last != null && (last.last + 1 until from).all { text[it] == ' ' }) found[found.lastIndex] = last.first until i else found += from until i
            }
        }
        return found
    }
}

/**
 * Text that people write themselves: notices, diary, homework, messages, names. Urdu in it is shown
 * in Nastaleeq, with the higher lines it needs, and a text that begins in Urdu starts from the right.
 * English text looks as it does with [Text].
 *
 * Give a paragraph `Modifier.fillMaxWidth()`, or a short Urdu line stays at the left side.
 */
@Composable
fun SchoolText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    onTextLayout: (TextLayoutResult) -> Unit = {},
) {
    val parts = remember(text) { Urdu.parts(text) }
    if (parts.isEmpty()) {
        Text(text, modifier, color = color, style = style.copy(textDirection = TextDirection.Content), maxLines = maxLines, overflow = overflow, onTextLayout = onTextLayout)
        return
    }
    val shown = remember(text) {
        buildAnnotatedString {
            append(text)
            // No letter spacing: it would pull the joined letters apart.
            parts.forEach { addStyle(SpanStyle(fontFamily = Nastaleeq, letterSpacing = 0.sp), it.first, it.last + 1) }
        }
    }
    val tall = style.copy(
        lineHeight = style.fontSize * LINE, textDirection = TextDirection.Content,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )
    Text(shown, modifier, color = color, style = tall, maxLines = maxLines, overflow = overflow, onTextLayout = onTextLayout)
}

/** Height of an Urdu line, in letter sizes: the letters of a word climb from left to right. */
private const val LINE = 2.1f
