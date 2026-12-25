package store.taleemerp.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.core.designsystem.Nastaleeq
import store.taleemerp.core.designsystem.SchoolText
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.Urdu

/** What schools write in Urdu is shown in Nastaleeq and starts from the right. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xhdpi")
class UrduTest {
    @get:Rule val compose = createComposeRule()

    private fun parts(t: String) = Urdu.parts(t).map { t.substring(it) }

    @Test fun finds_the_urdu_parts_of_a_text() {
        assertEquals(emptyList<String>(), parts("Sports day is on Friday."))
        assertEquals(listOf("کل اسکول بند رہے گا۔"), parts("کل اسکول بند رہے گا۔"))
        assertEquals(listOf("اسکول", "دسمبر سے بند ہے۔"), parts("اسکول 22 دسمبر سے بند ہے۔"))
        assertEquals(listOf("اردو"), parts("Homework: اردو, page 4"))
    }

    @Test fun a_word_with_a_letter_the_font_does_not_have_stays_whole_in_the_phones_font() {
        assertEquals(listOf("یہ", "ہے"), parts("یہ ٻار ہے"))
    }

    @Test fun urdu_starts_from_the_right_with_room_for_its_letters_and_english_stays_as_it_was() {
        val seen = mutableMapOf<String, TextLayoutResult>()
        val urdu = "تمام والدین کو مطلع کیا جاتا ہے کہ اسکول 22 دسمبر سے 31 دسمبر تک بند رہے گا۔ کلاسیں یکم جنوری سے شروع ہوں گی۔"
        val texts = listOf(urdu, "The school is closed from 22 December until the end of the month.", "Homework: اردو", "0300 1234567")
        compose.setContent {
            TaleemTheme {
                Column(Modifier.width(260.dp)) { texts.forEach { t -> SchoolText(t, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, onTextLayout = { seen[t] = it }) } }
            }
        }
        compose.waitForIdle()
        val u = seen.getValue(urdu)
        assertEquals(ResolvedTextDirection.Rtl, u.getParagraphDirection(0))
        assertTrue("several lines", u.lineCount > 1)
        assertEquals("the last line ends at the right side", u.size.width.toFloat(), u.getLineRight(u.lineCount - 1), 2f)
        assertFalse(u.hasVisualOverflow)
        assertTrue(u.layoutInput.text.spanStyles.all { it.item.fontFamily == Nastaleeq })
        val line = { r: TextLayoutResult -> r.getLineBottom(0) - r.getLineTop(0) }
        assertTrue("higher lines", line(u) > 1.3f * line(seen.getValue(texts[1])))
        texts.drop(1).forEach { assertEquals(it, ResolvedTextDirection.Ltr, seen.getValue(it).getParagraphDirection(0)) }
        assertTrue(seen.getValue(texts[1]).layoutInput.text.spanStyles.isEmpty())
    }
}
