package store.taleemerp.app

import store.taleemerp.core.network.FeesSummary
import store.taleemerp.core.network.AttendanceToday
import store.taleemerp.core.network.AdminStats
import store.taleemerp.core.network.AdminDashboard
import store.taleemerp.app.ui.admin.AdminHomeScreen
import androidx.compose.material3.Text
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onAllNodesWithText
import org.junit.Assert.assertEquals
import store.taleemerp.app.ui.parent.parts
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.motion.OpenOver
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsCompat.Type
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.app.navigation.NavItem
import store.taleemerp.app.ui.chat.ConversationScreen
import store.taleemerp.app.ui.chat.ConversationUi
import store.taleemerp.app.ui.home.ShellFrame
import store.taleemerp.app.ui.teacher.RegisterScreen
import store.taleemerp.app.ui.teacher.SaveState
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.network.ChatMessage
import store.taleemerp.core.network.ChatPerson
import store.taleemerp.core.network.ChatThread
import store.taleemerp.core.network.IdLabel
import store.taleemerp.core.network.RegisterSheet
import store.taleemerp.core.network.RosterStudent

/**
 * The app on different kinds of phones and tablets: with three buttons or a gesture line at the
 * bottom, a camera hole, turned sideways, and with the keyboard open. Space for these is left once,
 * never twice.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ScreenEdgesTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var view: View

    /** Pretends the phone covers these parts of the screen. */
    private fun phoneCovers(top: Dp = 0.dp, bottom: Dp = 0.dp, right: Dp = 0.dp, cameraLeft: Dp = 0.dp, keyboard: Dp = 0.dp) {
        compose.waitForIdle()
        compose.runOnUiThread {
            val px = { d: Dp -> (d.value * view.resources.displayMetrics.density).toInt() }
            ViewCompat.dispatchApplyWindowInsets(
                view,
                WindowInsetsCompat.Builder()
                    .setInsets(Type.statusBars(), Insets.of(0, px(top), 0, 0))
                    .setInsets(Type.navigationBars(), Insets.of(0, 0, px(right), px(bottom)))
                    .setInsets(Type.displayCutout(), Insets.of(px(cameraLeft), 0, 0, 0))
                    .setInsets(Type.ime(), Insets.of(0, 0, 0, px(keyboard)))
                    .setVisible(Type.ime(), keyboard > 0.dp)
                    .build(),
            )
        }
        compose.waitForIdle()
    }

    private fun show(content: @Composable () -> Unit) = compose.setContent {
        view = LocalView.current
        TaleemTheme(ThemeMode.Light) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } }
    }

    private val items = listOf(NavItem("home", "Home", 1, ""), NavItem("students", "Students", 1, ""), NavItem("attendance", "Attendance", 1, ""), NavItem("fees", "Fees", 1, ""), NavItem("reports", "Reports", 1, ""), NavItem("profile", "Profile", 1, ""))

    @Composable
    private fun Shell(selected: String, body: @Composable () -> Unit) =
        ShellFrame(items, selected, {}, schoolName = "Al-Noor Public School", schoolLogo = null) { _, _ -> body() }

    private val roster = RegisterSheet("2026-12-23", section = IdLabel(1, "Class 1 A"), students = (1..5).map { RosterStudent(it.toLong(), "Student $it", it, "Father $it") }, canMark = true)

    @Composable
    private fun Register() = Shell("attendance") {
        RegisterScreen(Resource(roster), (1L..5L).associateWith { "present" }, "", SaveState(), null, true, {}, {}, { _, _ -> }, {}, {}, {})
    }

    private val chat = ConversationUi(
        1, ChatThread(1, ChatPerson(11, "Ahmed Raza"), ChatPerson(1, "Muhammad Raza"), ChatPerson(5, "Sana Malik"), with = "Sana Malik", canSend = true),
        (1L..12L).map { ChatMessage(it, 1, mine = it % 2 == 0L, body = "Message $it") }, loading = false, draft = "Ji",
    )

    private fun button(text: String) = compose.onNodeWithText(text).getUnclippedBoundsInRoot()
    /** A tab at the bottom, or an item of the side menu. */
    private fun tab(text: String): DpRect = compose.onNode(hasText(text) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).getUnclippedBoundsInRoot()

    private fun saveIsRightAboveTheTabs(name: String, bottom: Dp) {
        show { Register() }
        phoneCovers(top = 30.dp, bottom = bottom)
        compose.onRoot().captureRoboImage("screenshots/$name.png")
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        val gap = tab("Home").top - button("Save attendance").bottom
        assertTrue("$gap between Save and the tabs", gap in 8.dp..24.dp)
        // The capsule floats 12 dp above them; a tab starts 5 dp inside it.
        assertTrue("the tabs float above the phone's buttons", screen.bottom - tab("Home").bottom - bottom in 16.dp..18.dp)
        assertTrue("the title is below the status bar", compose.onNodeWithText("Class 1 A").getUnclippedBoundsInRoot().top >= 30.dp)
    }

    /** Behind the clock the bar has its colour, and the page below keeps its own room for the clock only once. */
    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun without_internet_the_page_is_right_under_the_bar() {
        var net by mutableStateOf(store.taleemerp.app.net.NetState.Good)
        show { store.taleemerp.app.net.NetBar(net, Modifier.fillMaxSize()) { Register() } }
        phoneCovers(top = 30.dp, bottom = 48.dp)
        val title = { compose.onNodeWithText("Class 1 A").getUnclippedBoundsInRoot().top }
        val before = title()
        net = store.taleemerp.app.net.NetState.Offline
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("screenshots/E13_no_internet.png")
        val bar = compose.onNodeWithTag("netbar").getUnclippedBoundsInRoot()
        assertTrue("clock and one line: ${bar.bottom}", bar.top == 0.dp && bar.bottom in 54.dp..60.dp)
        assertEquals("the page is lower by that line only", (bar.bottom - 30.dp).value, (title() - before).value, 1f)
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        assertTrue("the tabs stay where they are", screen.bottom - tab("Home").bottom - 48.dp in 16.dp..18.dp)
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun save_is_right_above_the_tabs_with_three_buttons() = saveIsRightAboveTheTabs("E01_edges_three_buttons", 48.dp)

    @Test @Config(qualifiers = "w411dp-h891dp-xhdpi")
    fun save_is_right_above_the_tabs_with_gestures() = saveIsRightAboveTheTabs("E02_edges_gestures", 24.dp)

    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun save_is_right_above_the_tabs_on_a_small_phone() = saveIsRightAboveTheTabs("E03_edges_small_phone", 48.dp)

    /** A screen over the tabs: the bar is gone, its end stands above the phone's buttons, or the keyboard. */
    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun a_message_is_written_right_above_the_keyboard() {
        show { Shell("home") { OpenOver("chat", {}, Modifier.fillMaxSize(), under = {}) { ConversationScreen(chat, {}, {}, {}) } } }
        phoneCovers(top = 30.dp, bottom = 48.dp)
        fun send() = compose.onNodeWithContentDescription("Send").getUnclippedBoundsInRoot().bottom
        assertTrue("${752.dp - send()} between the message box and the phone's buttons", 752.dp - send() in 0.dp..18.dp)
        assertEquals("the tab bar has left", 0, compose.onAllNodesWithText("Attendance").fetchSemanticsNodes().size)

        phoneCovers(top = 30.dp, bottom = 48.dp, keyboard = 300.dp)
        compose.onRoot().captureRoboImage("screenshots/E04_edges_keyboard.png")
        assertTrue("${500.dp - send()} between the message box and the keyboard", 500.dp - send() in 0.dp..18.dp)
    }

    /** The last line of a list can be scrolled out from under the floating bar, on every kind of phone. */
    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun the_end_of_a_list_comes_out_from_under_the_bar() {
        show { Shell("home") { TitleFrame("Rows", Resource((1..60).toList()), {}) { l -> parts(l, "row", { it }) { Text("Row $it") } } } }
        phoneCovers(top = 30.dp, bottom = 48.dp)
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(59)
        compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp() }
        compose.waitForIdle()
        val last = button("Row 60").bottom
        assertTrue("it ends at $last, the bar starts at ${tab("Home").top}", last < tab("Home").top - 5.dp)
        compose.onRoot().captureRoboImage("screenshots/E07_end_of_a_list.png")
    }

    /** The dark header goes up behind the clock; what is in it starts below. Scrolled, the bar with the bell stays. */
    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun a_dark_header_goes_up_behind_the_clock() {
        val dash = AdminDashboard("2026-12-23", stats = AdminStats(412, 6, 24), attendance = AttendanceToday(14, 11, 318, 21, 4, 92.7), fees = FeesSummary(48500.0, 1235000.0, 386750.0, 37))
        show {
            ShellFrame(items, "home", {}, schoolName = "Al-Noor Public School", schoolLogo = null) { _, _ -> AdminHomeScreen(Resource(dash), "Ayesha Khan", null, {}, {}, "Al-Noor Public School", unread = true, role = "Owner") }
        }
        phoneCovers(top = 30.dp, bottom = 48.dp)
        compose.onRoot().captureRoboImage("screenshots/E08_owner_home_edges.png")
        val bell = { compose.onNodeWithContentDescription("Notifications, new").getUnclippedBoundsInRoot() }
        assertTrue("the bell is below the clock: ${bell().top}", bell().top in 30.dp..50.dp)
        val before = bell()
        compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp() }
        compose.waitForIdle()
        assertEquals("the bell stays", before, bell())
        compose.onRoot().captureRoboImage("screenshots/E09_owner_home_scrolled.png")
    }

    /** Sideways: camera hole on the left, the three buttons on the right. */
    @Test @Config(qualifiers = "w891dp-h411dp-land-xhdpi")
    fun a_phone_turned_sideways_leaves_each_side_free_once() {
        show { Register() }
        phoneCovers(top = 24.dp, right = 48.dp, cameraLeft = 32.dp)
        compose.onRoot().captureRoboImage("screenshots/E05_edges_sideways.png")
        val menu = tab("Home")
        assertTrue("the menu starts after the camera hole: ${menu.left}", menu.left in 32.dp..44.dp)
        val back = compose.onNodeWithContentDescription("Back").getUnclippedBoundsInRoot()
        assertTrue("the page starts right after the menu: ${back.left - menu.right}", back.left - menu.right in 8.dp..32.dp)
        val save = button("Save attendance")
        assertTrue("the page ends before the phone's buttons: ${save.right}", save.right <= 843.dp)
    }

    @Test @Config(qualifiers = "w800dp-h1280dp-hdpi")
    fun a_tablet_keeps_the_button_as_wide_as_the_list() {
        show { Register() }
        phoneCovers(top = 24.dp, bottom = 48.dp)
        compose.onRoot().captureRoboImage("screenshots/E06_edges_tablet.png")
        val save = button("Save attendance")
        assertTrue("Save is ${save.right - save.left} wide", save.right - save.left <= 728.dp)
        assertTrue("Save stands above the phone's buttons", save.bottom in (1280 - 48 - 18).dp..(1280 - 48).dp)
    }
}
