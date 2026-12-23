package store.taleemerp.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.app.ui.admin.StudentScreen
import store.taleemerp.app.ui.admin.StudentsScreen
import store.taleemerp.app.ui.admin.place
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.network.FeeTotals
import store.taleemerp.core.network.GuardianContact
import store.taleemerp.core.network.StudentProfile
import store.taleemerp.core.network.StudentRow

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h900dp-xhdpi")
class StudentsTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(content: @Composable () -> Unit) = compose.setContent { TaleemTheme(ThemeMode.Light) { Surface(Modifier.fillMaxSize()) { content() } } }
    private fun shown(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().size

    private val rows = listOf(StudentRow(7, "Bilal Hussain", "ADM-0007", "Tariq Hussain", "Class 5 A", 3), StudentRow(8, "Fatima Noor", "ADM-0008", null, "Class 5 A", 4))

    @Test
    fun a_row_opens_and_is_swiped_to_collect() {
        var opened = 0L
        var collected = 0L
        show { StudentsScreen(Resource(rows), "", null, emptyList(), 2, false, {}, {}, {}, {}, { opened = it }, onCollect = { collected = it }) }
        compose.onNodeWithText("Bilal Hussain").performClick()
        assertEquals(7L, opened)
        compose.onNodeWithText("Fatima Noor").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        compose.onNodeWithText("Collect").performClick()
        assertEquals(8L, collected)
        assertEquals("a swipe does not open", 7L, opened)
    }

    @Test
    fun who_may_not_receive_fees_cannot_swipe() {
        show { StudentsScreen(Resource(rows), "", null, emptyList(), 2, false, {}, {}, {}, {}, {}) }
        compose.onNodeWithText("Fatima Noor").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals(0, shown("Collect"))
    }

    /** The same action as the swipe, on the opened screen; only while something is owed. */
    @Test
    fun the_student_page_offers_collect_and_shows_only_what_was_sent() {
        var collected = 0
        val res = Resource(StudentProfile(7, "Bilal Hussain", "ADM-0007", fees = FeeTotals(balance = 5000.0), guardians = listOf(GuardianContact("Tariq Hussain", "father", "0300-5550142"))))
        show { StudentScreen(res, "Al-Noor", {}) { collected++ } }
        compose.onNodeWithText("Collect").performClick()
        assertEquals(1, collected)
        compose.onNodeWithContentDescription("Call Tariq Hussain").assertExists()
        listOf("Attendance", "Last result", "In class", "Unpaid fees", "%").forEach { assertEquals("not sent, so not there: $it", 0, shown(it)) }
    }

    @Test
    fun places_are_written_as_people_say_them() =
        assertEquals(listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "102nd", "111th"), listOf(1, 2, 3, 4, 11, 12, 13, 21, 102, 111).map(::place))
}
