package store.taleemerp.app

import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import store.taleemerp.app.navigation.NavItem
import store.taleemerp.app.navigation.QuickAction
import store.taleemerp.app.ui.admin.CollectFeeScreen
import store.taleemerp.app.ui.admin.CollectState
import store.taleemerp.app.ui.admin.FeeActions
import store.taleemerp.app.ui.admin.FeesBoardScreen
import store.taleemerp.app.ui.home.ShellFrame
import store.taleemerp.app.ui.motion.AppSheet
import store.taleemerp.app.ui.motion.FirstOpening
import store.taleemerp.app.ui.motion.LocalOpenedScreens
import store.taleemerp.app.ui.motion.LocalPlainSheets
import store.taleemerp.app.ui.motion.OpenOver
import store.taleemerp.app.ui.motion.OpenedScreens
import store.taleemerp.app.ui.motion.PageBehindSheets
import store.taleemerp.app.ui.motion.TabPages
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.parts
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.PageBar
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.network.CollectedReceipt
import store.taleemerp.core.network.FeesBoard
import store.taleemerp.core.network.FeesSummary
import store.taleemerp.core.network.TodayReceipt
import store.taleemerp.core.util.Formats

/** How screens, sheets and first openings move (docs/DESIGN.md, "Motion"). The clock is moved by hand. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class MotionTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var back: OnBackPressedDispatcher

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            back = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
            TaleemTheme(ThemeMode.Light) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } }
        }
        if (compose.mainClock.autoAdvance) compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    private fun change(what: () -> Unit) { compose.runOnUiThread { what(); Snapshot.sendApplyNotifications() }; step(2) }
    /** Draws [frames] pictures of 16 ms. */
    private fun step(frames: Int) = repeat(frames) { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle() }
    private fun finish() = step(95)
    private fun left(text: String): Dp = compose.onNodeWithText(text).getUnclippedBoundsInRoot().left
    private fun top(text: String): Dp = compose.onNodeWithText(text).getUnclippedBoundsInRoot().top
    private fun shown(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().size
    private fun near(a: Dp, b: Dp, by: Dp = 1.dp) = (a - b) in -by..by

    /* ------------------------------------------------------------ Screens */

    private var open by mutableStateOf<String?>(null)

    @Composable
    private fun ListAndPage() = OpenOver(open, onBack = { open = null }, Modifier.fillMaxSize(), under = { Text("List") }) { Text(it) }

    @Test
    fun a_screen_slides_in_from_the_right_over_the_old_one() {
        show { ListAndPage() }
        change { open = "Page" }
        assertTrue("starts at the right edge: ${left("Page")}", left("Page") > 250.dp)
        step(6)
        compose.onRoot().captureRoboImage("screenshots/M01_push_middle.png")
        val page = left("Page")
        assertTrue("on its way: $page", page in 1.dp..300.dp)
        assertTrue("the list moves 28% as far", near(left("List"), -(360.dp - page) * 0.28f, 2.dp))
        step(20) // 360 ms in all
        assertTrue("in place after 0.36 s: ${left("Page")}", near(left("Page"), 0.dp))
        assertEquals("the covered list is not built any more", 0, shown("List"))
    }

    @Test
    fun a_tap_in_the_middle_turns_the_movement_round_without_a_jump() {
        show { ListAndPage() }
        change { open = "Page" }
        step(6)
        val before = left("Page")
        change { open = null }
        assertTrue("no jump: $before, then ${left("Page")}", near(left("Page"), before, 60.dp))
        finish()
        assertEquals(0, shown("Page"))
        assertTrue(near(left("List"), 0.dp))
    }

    @Test
    fun the_back_gesture_moves_the_screen_with_the_finger() {
        show { ListAndPage() }
        change { open = "Page" }
        finish()
        change { back.dispatchOnBackStarted(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT)) }
        change { back.dispatchOnBackProgressed(BackEventCompat(100f, 300f, 0.4f, BackEventCompat.EDGE_LEFT)) }
        assertTrue("follows the finger: ${left("Page")}", near(left("Page"), 144.dp, 2.dp))
        assertTrue("the list shows behind it", shown("List") == 1)

        // The finger goes back: the screen returns.
        change { back.dispatchOnBackCancelled() }
        finish()
        assertTrue(near(left("Page"), 0.dp))
        assertEquals("Page", open)

        change { back.dispatchOnBackStarted(BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT)) }
        change { back.dispatchOnBackProgressed(BackEventCompat(150f, 300f, 0.5f, BackEventCompat.EDGE_LEFT)) }
        change { back.onBackPressed() }
        assertTrue("goes on from where the finger was: ${left("Page")}", left("Page") > 170.dp)
        finish()
        assertEquals(null, open)
        assertEquals(0, shown("Page"))
    }

    @Test
    fun each_tab_keeps_its_place() {
        var tab by mutableStateOf("a")
        show { TabPages(tab, Modifier.fillMaxSize()) { t -> LazyColumn(Modifier.fillMaxSize()) { items(200) { Text("$t $it", Modifier.height(40.dp)) } } } }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(90)
        step(2)
        change { tab = "b" }
        finish()
        compose.onNodeWithText("b 0").assertIsDisplayed()
        change { tab = "a" }
        finish()
        compose.onNodeWithText("a 90").assertIsDisplayed()
    }

    /* ------------------------------------------------------------ The shell: tabs, More, Back */

    private val items = listOf("home" to "Home", "students" to "Students", "attendance" to "Attendance", "fees" to "Fees", "receipts" to "Receipts", "library" to "Library", "reports" to "Reports")
        .map { (k, l) -> NavItem(k, l, 1, "") }
    private var selected by mutableStateOf("home")

    private fun shell() = show {
        ShellFrame(items, selected, { selected = it }, online = true, schoolName = "Al-Noor Public School", schoolLogo = null, userName = "Ayesha Khan") { key, _ -> Text("Page $key") }
    }

    /** Back while a sheet is open goes to the sheet's own window. */
    @Suppress("DEPRECATION")
    private fun pressInSheet() { change { ShadowDialog.getLatestDialog().onBackPressed() }; finish() }

    private fun press() { change { back.onBackPressed() }; finish() }

    @Test
    fun back_returns_to_where_a_screen_was_opened_from() {
        shell()
        // From inside a tab.
        change { selected = "fees" }; finish()
        change { selected = "receipts" }; finish()
        compose.onNodeWithText("Page receipts").assertIsDisplayed()
        press()
        assertEquals("fees", selected)
        compose.onNodeWithText("Page fees").assertIsDisplayed()

        // From the More menu.
        compose.onNodeWithText("More").performClick(); finish()
        compose.onNodeWithText("Library").performClick(); finish()
        compose.onNodeWithText("Page library").assertIsDisplayed()
        press()
        compose.onNodeWithText("Library").assertIsDisplayed()
        assertEquals("the More menu is open again", 0, shown("Page library"))
        press()
        assertEquals("then Home", "home", selected)
        compose.onNodeWithText("Page home").assertIsDisplayed()
        assertTrue("then Android takes over", !back.hasEnabledCallbacks())
    }

    @Test
    fun a_notification_opens_its_screen_over_the_more_menu() {
        shell()
        compose.onNodeWithText("More").performClick(); finish()
        change { selected = "reports" }; finish()
        compose.onNodeWithText("Page reports").assertIsDisplayed()
        press()
        compose.onNodeWithText("Page home").assertIsDisplayed()
    }

    /** With a +: the four tabs, and the whole menu behind the +. */
    @Test
    fun the_plus_opens_things_to_do_and_all_tools() {
        show {
            ShellFrame(items.map { it.copy(group = "School") }, selected, { selected = it }, online = true, schoolName = "Al-Noor Public School", schoolLogo = null, userName = "Ayesha Khan", actions = listOf(QuickAction("receipts", "See receipts"))) { key, _ -> PageBar("Page $key") }
        }
        assertEquals(0, shown("More"))
        assertEquals("a tab has no way back", 0, compose.onAllNodesWithContentDescription("Back").fetchSemanticsNodes().size)
        change { selected = "students" }; finish()

        compose.onNodeWithContentDescription("Quick actions").performClick(); finish()
        compose.onNodeWithText("See receipts").performClick(); finish()
        assertEquals("receipts", selected)
        compose.onNodeWithText("Page receipts").assertIsDisplayed()
        assertEquals("the bar has left", 0, compose.onAllNodesWithContentDescription("Quick actions").fetchSemanticsNodes().size)
        compose.onNodeWithContentDescription("Back").performClick(); finish()
        assertEquals("back to the tab it was opened from", "students", selected)
        compose.onNodeWithContentDescription("Quick actions").assertIsDisplayed()

        // The whole menu, a screen from it, and back step by step.
        compose.onNodeWithContentDescription("Quick actions").performClick(); finish()
        compose.onNodeWithText("Everything you can use").performClick(); finish()
        compose.onNodeWithText("Fees").assertIsDisplayed() // also what has a tab of its own
        compose.onNodeWithText("Reports").performClick(); finish()
        compose.onNodeWithText("Page reports").assertIsDisplayed()
        press()
        compose.onNodeWithText("Reports").assertIsDisplayed()
        assertEquals(0, shown("Page reports"))
        press()
        assertEquals("students", selected)
        compose.onNodeWithText("Page students").assertIsDisplayed()

        // A tab picked in the menu closes it.
        compose.onNodeWithContentDescription("Quick actions").performClick(); finish()
        compose.onNodeWithText("Everything you can use").performClick(); finish()
        compose.onNodeWithText("Fees").performClick(); finish()
        compose.onNodeWithText("Page fees").assertIsDisplayed()
        compose.onNodeWithContentDescription("Quick actions").assertIsDisplayed()
        press()
        assertEquals("home", selected)
    }

    /* ------------------------------------------------------------ First opening */

    private val board = FeesBoard(FeesSummary(48500.0, 1235000.0, 386750.0), (1..5).map { TodayReceipt("RCP-$it", "Student $it", 1000.0, "Cash") })
    private val seen = OpenedScreens()

    @Composable
    private fun Fees(res: Resource<FeesBoard>) = CompositionLocalProvider(LocalOpenedScreens provides seen) {
        FirstOpening("fees") { FeesBoardScreen(res, "Al-Noor Public School", {}) }
    }

    @Test
    fun parts_rise_and_money_counts_up_only_the_first_time() {
        var res by mutableStateOf(Resource<FeesBoard>(loading = true))
        var there by mutableStateOf(true)
        show { if (there) Fees(res) }
        change { res = Resource(board) }
        step(4)
        compose.onRoot().captureRoboImage("screenshots/M02_first_opening.png")
        val early = top("Received today")
        assertEquals("the month's total is still counting", 0, shown(Formats.money(1235000.0)))
        finish()
        val late = top("Received today")
        assertTrue("rose from $early to $late", early - late in 4.dp..16.dp)
        assertEquals(1, shown(Formats.money(1235000.0)))

        // A refresh: the new amount is simply there.
        change { res = Resource(board.copy(summary = FeesSummary(50000.0, 1300000.0, 386750.0))) }
        assertEquals(1, shown(Formats.money(1300000.0)))

        // Opened again: nothing moves, nothing counts.
        change { there = false }
        change { there = true }
        assertEquals(late, top("Received today"))
        assertEquals(1, shown(Formats.money(1300000.0)))
    }

    @Test
    fun rows_that_come_while_scrolling_do_not_rise() {
        show {
            CompositionLocalProvider(LocalOpenedScreens provides seen) {
                FirstOpening("list") { TitleFrame("Rows", Resource((1..100).toList()), {}) { l -> parts(l, "row", { it }) { Text("Row $it", Modifier.height(60.dp)) } } }
            }
        }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(50)
        step(1)
        val at = top("Row 52")
        finish()
        assertEquals(at, top("Row 52"))
    }

    @Test
    fun a_list_that_arrives_during_the_slide_waits_for_its_end() {
        var res by mutableStateOf(Resource<List<Int>>(loading = true))
        show {
            OpenOver(open, onBack = { open = null }, Modifier.fillMaxSize(), under = { Text("List") }) {
                TitleFrame("Rows", res, {}) { l -> parts(l, "row", { it }) { Text("Row $it") } }
            }
        }
        change { open = "x" }
        change { res = Resource((1..50).toList()) }
        step(3)
        assertEquals("still the grey blocks", 0, shown("Row 1"))
        finish()
        compose.onNodeWithText("Row 1").assertIsDisplayed()
    }

    /* ------------------------------------------------------------ Sheets */

    private var item by mutableStateOf<String?>(null)
    private var locked by mutableStateOf(false)

    private fun sheet(plain: Boolean = false) = show {
        PageBehindSheets {
            Column { Text("The page behind"); FeesBoardScreen(Resource(board), "Al-Noor Public School", {}) }
            CompositionLocalProvider(LocalPlainSheets provides plain) {
                AppSheet(item, onClose = { item = null }, locked = locked) { Box(Modifier.height(300.dp)) { Text(it) } }
            }
        }
    }

    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun a_sheet_rises_and_the_page_behind_steps_back() {
        sheet()
        val before = left("The page behind")
        change { item = "In the sheet" }
        step(3)
        val low = top("In the sheet")
        finish()
        assertTrue("it rose from $low to ${top("In the sheet")}", low - top("In the sheet") > 40.dp)
        val small = compose.onNodeWithText("The page behind").getUnclippedBoundsInRoot()
        assertTrue("the page is 0.92 as large: ${small.left}", near(small.left, before + 360.dp * 0.04f, 1.dp))
        captureScreenRoboImage("screenshots/M03_page_behind_sheet.png")

        // Closed by the app (saved): it goes down with its text still on it.
        change { item = null }
        step(3)
        assertEquals(1, shown("In the sheet"))
        finish()
        assertEquals(0, shown("In the sheet"))
        assertTrue("the page is back", near(left("The page behind"), before))
    }

    @Test
    fun a_sheet_can_be_opened_again_after_closing() {
        sheet()
        repeat(2) { n ->
            change { item = "Round $n" }; finish()
            compose.onNodeWithText("Round $n").assertIsDisplayed()
            change { item = null }; finish()
            assertEquals(0, shown("Round $n"))
        }
    }

    /** What phones before Android 8 get, where the library's sheet stops the app. */
    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun the_plain_sheet_rises_and_closes_like_the_other() {
        sheet(plain = true)
        change { item = "In the sheet" }
        step(3)
        val low = top("In the sheet")
        finish()
        assertTrue("it rose from $low to ${top("In the sheet")}", low - top("In the sheet") > 40.dp)
        captureScreenRoboImage("screenshots/M06_plain_sheet.png")
        change { item = null }
        step(3)
        assertEquals("it goes down with its text still on it", 1, shown("In the sheet"))
        finish()
        assertEquals(0, shown("In the sheet"))

        change { item = "Again" }; finish()
        change { locked = true }
        pressInSheet()
        assertEquals("nothing closes it while something is sent", 1, shown("Again"))
        change { locked = false }
        pressInSheet()
        assertEquals(0, shown("Again"))

        change { item = "Beside" }; finish()
        compose.onNode(isDialog()).performTouchInput { click(Offset(40f, 40f)) }
        finish()
        assertEquals("a tap beside it closes it", 0, shown("Beside"))

        // Pulled down far enough it closes; a little way, and it comes up again.
        change { item = "Pulled" }; finish()
        val high = top("Pulled")
        compose.onNodeWithText("Pulled").performTouchInput { down(center); repeat(8) { moveBy(Offset(0f, 12f)); advanceEventTime(100) }; up() }
        finish()
        assertTrue("it came back to $high: ${top("Pulled")}", near(top("Pulled"), high))
        compose.onNodeWithText("Pulled").performTouchInput { down(center); repeat(10) { moveBy(Offset(0f, 60f)); advanceEventTime(100) }; up() }
        finish()
        assertEquals(0, shown("Pulled"))
    }

    /* ------------------------------------------------------------ Payment */

    @Test
    fun the_page_turns_green_from_the_slide_control_and_nobody_waits_for_it() {
        var left = 0
        compose.mainClock.autoAdvance = false
        show {
            CollectFeeScreen(CollectState(done = CollectedReceipt("RCP-000412", 4700.0, 0.0, 1, "Ahmed Raza", "2026-12-12", 0.0, "https://x/receipt.pdf"), doneStudentId = 1, doneMethod = "Cash"), object : FeeActions {}, {}, { left++ })
        }
        step(4)
        compose.onNodeWithText("Done").performClick()
        assertEquals("the buttons work from the first moment", 1, left)
        step(7)
        compose.onRoot().captureRoboImage("screenshots/M04_payment_received.png") // the green is on its way
        step(22)
        compose.onRoot().captureRoboImage("screenshots/M05_payment_tick.png")
        finish()
        compose.onNodeWithText("Fee received").assertIsDisplayed()
        compose.onNodeWithText(Formats.money(4700.0)).assertIsDisplayed()
        compose.onNodeWithText("See receipt").assertIsDisplayed()
    }
}

/** With animations turned off on the phone, screens change without movement. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class MotionOffTest {
    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @get:Rule
    val compose = createComposeRule(object : androidx.compose.ui.MotionDurationScale { override val scaleFactor = 0f })

    @Test
    fun nothing_moves() {
        var open by mutableStateOf<String?>(null)
        compose.setContent { TaleemTheme(ThemeMode.Light) { OpenOver(open, onBack = { open = null }, Modifier.fillMaxSize(), under = { Text("List") }) { Text(it) } } }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { open = "Page"; Snapshot.sendApplyNotifications() }
        repeat(4) { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle() }
        assertEquals(0.dp, compose.onNodeWithText("Page").getUnclippedBoundsInRoot().left)
        compose.runOnUiThread { open = null; Snapshot.sendApplyNotifications() }
        repeat(4) { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle() }
        assertEquals(0, compose.onAllNodesWithText("Page").fetchSemanticsNodes().size)
        assertEquals(0.dp, compose.onNodeWithText("List").getUnclippedBoundsInRoot().left)
    }
}
