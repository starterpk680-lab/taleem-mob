package store.taleemerp.app

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.core.designsystem.*

/** What the shared parts do (how they look is in PartsPictureTest). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class PartsTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var view: View

    private fun show(text: Float = 1f, content: @Composable () -> Unit) = compose.setContent {
        view = LocalView.current
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, text)) { TaleemTheme(ThemeMode.Light) { Surface(Modifier.fillMaxSize()) { content() } } }
    }

    private fun shown(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size
    private fun bounds(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).getUnclippedBoundsInRoot()

    /* ------------------------------------------------------------ Rows */

    @Test
    fun a_status_moves_under_the_name_before_the_name_is_squeezed() {
        var width by mutableStateOf(340.dp)
        var text by mutableStateOf(1f)
        show { CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, text)) { ListRow("Bilal Hussain", Modifier.width(width), text = "Class 5", picture = { Avatar("Bilal Hussain") }) { Pill("Rs\u00A05,000", PillTone.Bad) } } }
        compose.waitForIdle()
        assertTrue("beside each other", bounds("Rs\u00A05,000").left > bounds("Bilal Hussain").right)
        width = 288.dp; text = 2f
        compose.waitForIdle()
        assertTrue("below each other", bounds("Rs\u00A05,000").top >= bounds("Class 5").bottom)
    }

    @Test
    fun a_swiped_row_offers_its_actions_once_and_only_one_row_is_open() {
        var collected = 0
        var opened = 0
        val swiped = SwipedRow()
        show {
            Column {
                listOf("Ahmed", "Bilal").forEach { n ->
                    SwipeRow(n, listOf(SwipeAction("Collect $n", TkIcons.Wallet, SwipeColors.First) { collected++ }), swiped) { ListRow(n, onClick = { opened++ }) }
                }
            }
        }
        assertEquals("nothing to see before the swipe", 0, shown("Collect Ahmed"))
        compose.onNodeWithText("Ahmed").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals("Ahmed", swiped.key)
        compose.onNodeWithText("Bilal").performTouchInput { swipeLeft() }
        compose.waitForIdle()
        assertEquals("Bilal", swiped.key)
        assertEquals("the first one has closed", 0, shown("Collect Ahmed"))
        compose.onNodeWithText("Collect Bilal").performClick()
        compose.waitForIdle()
        assertEquals(1, collected)
        assertEquals("a swipe does not open the row", 0, opened)
        assertEquals("closed again", 0, shown("Collect Bilal"))
        // The screen reader has the same action without a swipe.
        val actions = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions) and SemanticsMatcher("Ahmed") { n -> n.config.getOrNull(SemanticsActions.CustomActions)?.any { it.label == "Collect Ahmed" } == true }).fetchSemanticsNode()
        compose.runOnUiThread { actions.config[SemanticsActions.CustomActions].first().action() }
        assertEquals(2, collected)
    }

    /* ------------------------------------------------------------ Pages */

    @Test
    fun the_back_button_stays_while_a_dark_header_is_covered() {
        var back = 0
        show { HeroPage("Fees", onBack = { back++ }, hero = { Text("In the header") }) { items(30) { Text("Row $it") } } }
        compose.onNodeWithText("In the header").assertIsDisplayed()
        val first = bounds("Row 0").top
        assertTrue("the content starts below the header", first > bounds("In the header").bottom)
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(20)
        compose.onNodeWithContentDescription("Back").assertIsDisplayed().performClick()
        assertEquals(1, back)
    }

    @Test
    fun the_header_keeps_its_place_while_the_sheet_moves_over_it() {
        val state = LazyListState()
        show { HeroPage("Fees", state = state, hero = { Text("In the header") }) { items(60) { Text("Row $it") } } }
        val header = bounds("In the header").top
        val row = bounds("Row 0").top
        compose.runOnIdle { kotlinx.coroutines.runBlocking { state.scrollToItem(0, 60) } }
        compose.waitForIdle()
        assertEquals(header.value, bounds("In the header").top.value, 0.6f)
        assertEquals(row.value - 30f, bounds("Row 0").top.value, 0.6f) // 60 px are 30 dp here
    }

    /* ------------------------------------------------------------ Messages, confirm box */

    @Test
    fun a_message_comes_once_and_goes_by_itself() {
        val messages = Messages()
        var told by mutableStateOf<Told?>(null)
        // Two screens tell the same thing (one of them lies under the other).
        show { MessageHost(messages) { Column { Tell(told); Tell(told); Text("App") } } }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        fun step(frames: Int) = repeat(frames) { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle() }
        fun tell(new: Told) { compose.runOnUiThread { told = new; Snapshot.sendApplyNotifications() }; step(45) }
        val saved = Told("Saved")
        tell(saved)
        compose.onNodeWithText("Saved").assertIsDisplayed()
        step(250)
        assertEquals(0, shown("Saved"))
        // A third screen opens while it is still true: not again.
        compose.runOnUiThread { messages.show(saved) }
        step(45)
        assertEquals(0, shown("Saved"))
        // But a second save is told, with the same words.
        tell(Told("Saved"))
        compose.onNodeWithText("Saved").assertIsDisplayed()
        tell(Told("Sent"))
        compose.onNodeWithText("Sent").assertIsDisplayed()
    }

    @Test
    fun a_message_gets_its_own_window_while_a_sheet_lies_over_the_app() {
        val messages = Messages()
        val covered = object : androidx.compose.ui.platform.WindowInfo { override val isWindowFocused = false }
        show { CompositionLocalProvider(androidx.compose.ui.platform.LocalWindowInfo provides covered) { MessageHost(messages, above = { text, capsule -> store.taleemerp.app.ui.motion.MessageWindow(text, capsule) }) { Text("App") } } }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        fun step(frames: Int) = repeat(frames) { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle() }
        compose.runOnUiThread { messages.show(Told("No internet connection.", ok = false)); Snapshot.sendApplyNotifications() }
        step(45)
        compose.onNodeWithText("No internet connection.").assertIsDisplayed()
        val app = compose.onNodeWithText("App").fetchSemanticsNode().root
        assertTrue("in a window of its own", compose.onNodeWithText("No internet connection.").fetchSemanticsNode().root !== app)
        step(300)
        assertEquals(0, shown("No internet connection."))
        assertEquals(1, compose.onAllNodes(androidx.compose.ui.test.isRoot()).fetchSemanticsNodes().size)
    }

    @Test
    fun the_confirm_box_does_it_only_after_the_second_tap_and_not_twice() {
        var done = 0
        var closed = 0
        var busy by mutableStateOf(false)
        show { ConfirmBox("Reverse receipt?", "This can't be undone.", "Reverse", onConfirm = { done++; busy = true }, onDismiss = { closed++ }, busy = busy) }
        compose.onNodeWithText("Reverse receipt?").assertIsDisplayed()
        assertEquals(0, done)
        val reverse = compose.onNodeWithText("Reverse")
        reverse.performClick()
        compose.waitForIdle()
        assertEquals(1, done)
        assertEquals("while it is sent the word is gone and nothing can be tapped", 0, shown("Reverse"))
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(0, closed)
        busy = false
        compose.waitForIdle()
        compose.onNodeWithText("Cancel").performClick()
        assertEquals(1, closed)
    }

    /* ------------------------------------------------------------ Slide to receive */

    private fun slide(far: Float) = compose.onNodeWithContentDescription("Slide to receive").performTouchInput { down(Offset(30f, centerY)); repeat(10) { moveBy(Offset(width * far / 10, 0f)) }; up() }

    @Test
    fun one_slide_asks_once_and_the_control_stays_locked_until_the_answer() {
        var asked = 0
        var sending by mutableStateOf(false)
        show { Column { SlideToConfirm("Slide to receive", { asked++; sending = true }, sending, reader = false) } }
        compose.onNodeWithContentDescription("Slide to receive").performClick()
        compose.waitForIdle()
        assertEquals("a tap only shows what to do", 0, asked)
        slide(0.5f)
        compose.waitForIdle()
        assertEquals("half way was not meant", 0, asked)
        slide(1f)
        repeat(4) { slide(1f) }
        compose.waitForIdle()
        assertEquals("while it is sent nothing can be sent again", 1, asked)
        sending = false // it was refused
        compose.waitForIdle()
        slide(1f)
        compose.waitForIdle()
        assertEquals("back at the start: it can be tried again", 2, asked)
    }

    @Test
    fun a_slide_that_sends_nothing_comes_back() {
        var asked = 0
        show { Column { SlideToConfirm("Slide to receive", { asked++ }, sending = false, reader = false) } } // the transaction ID is missing
        repeat(2) { slide(1f); compose.waitForIdle() }
        assertEquals(2, asked)
    }

    @Test
    fun a_disabled_slide_does_nothing() {
        var asked = 0
        show { Column { SlideToConfirm("Slide to receive", { asked++ }, sending = false, enabled = false, reader = false) } }
        slide(1f)
        compose.waitForIdle()
        assertEquals(0, asked)
    }

    @Test
    fun with_a_screen_reader_it_is_an_ordinary_button() {
        var asked = 0
        var sending by mutableStateOf(false)
        show { Column { SlideToConfirm("Slide to receive", { asked++; sending = true }, sending, button = "Receive", reader = true) } }
        compose.onNodeWithText("Receive").performClick()
        compose.waitForIdle()
        assertEquals(1, asked)
        assertEquals("locked while it is sent", 0, compose.onAllNodesWithText("Receive").fetchSemanticsNodes().size)
    }

    @Test
    fun the_app_notices_when_talkback_is_turned_on() {
        val manager = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getSystemService(android.view.accessibility.AccessibilityManager::class.java)
        shadowOf(manager).setTouchExplorationEnabled(true)
        try {
            show { Column { SlideToConfirm("Slide to receive", {}, sending = false, button = "Receive") } }
            compose.onNodeWithText("Receive").assertIsDisplayed()
        } finally { shadowOf(manager).setTouchExplorationEnabled(false) }
    }

    /* ------------------------------------------------------------ Selector, vibration */

    @Test
    fun a_selector_with_many_or_long_choices_becomes_chips() {
        var options by mutableStateOf(listOf("Cash", "Bank"))
        var chosen = -1
        show { Selector(options, 0, { chosen = it }) }
        fun chips() = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy)).fetchSemanticsNodes().isNotEmpty()
        assertFalse(chips())
        compose.onNodeWithText("Bank").performClick()
        assertEquals(1, chosen)
        options = (1..7).map { "Class $it" }
        compose.waitForIdle()
        assertTrue("seven options", chips())
        options = listOf("Father or guardian", "Mother of the student", "Emergency contact")
        compose.waitForIdle()
        assertTrue("long names", chips())
    }

    @Test
    fun choices_and_marks_can_be_felt() {
        show {
            Column {
                Selector(listOf("Cash", "Bank"), 0, {})
                MarkTrack(listOf(Mark("present", "P", "Present", MarkKind.Good)), null, "Ahmed", {})
            }
        }
        fun last() = shadowOf(view).lastHapticFeedbackPerformed()
        compose.onNodeWithText("Cash").performClick()
        assertEquals("the chosen one again: nothing changes, nothing to feel", -1, last())
        compose.onNodeWithText("Bank").performClick()
        assertEquals(HapticFeedbackConstants.SEGMENT_TICK, last())
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        compose.onNodeWithContentDescription("Ahmed: Present").performClick()
        assertEquals(HapticFeedbackConstants.SEGMENT_TICK, last())
    }

    /* ------------------------------------------------------------ Tab bar */

    @Test
    fun the_tab_bar_chooses_and_the_plus_opens() {
        var chosen = ""
        var plus = 0
        show { FloatingTabBar(listOf(BarTab("home", "Home", TkIcons.Home), BarTab("more", "More", TkIcons.Grid, badge = 3)), "home", { chosen = it }, rememberBackdrop(), onPlus = { plus++ }) }
        compose.onNodeWithContentDescription("More, 3 new").performClick()
        assertEquals("more", chosen)
        compose.onNodeWithContentDescription("Quick actions").performClick()
        assertEquals(1, plus)
        assertEquals(true, compose.onNodeWithContentDescription("Home").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))
    }
}
