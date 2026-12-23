package store.taleemerp.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.core.designsystem.*

/** The shared parts of docs/DESIGN.md (P01…) in light, dark and with the largest text on a small phone. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class PartsPictureTest {
    @get:Rule
    val compose = createComposeRule()

    private fun shot(name: String, dark: Boolean = false, text: Float = 1f, content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, text)) {
                TaleemTheme(if (dark) ThemeMode.Dark else ThemeMode.Light) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } }
            }
        }
        compose.assertAmountsWhole(name)
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    /* ------------------------------------------------------------ Rows, status, selector, swipe */

    @Composable
    private fun Rows() = Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TCard(padding = RowsPadding, spacing = 0.dp) {
            ListRow("Ahmed Raza", text = "Class 5 – A, Roll 1", picture = { Avatar("Ahmed Raza") }, onClick = {}) { Pill("Paid", PillTone.Good) }
            ListDivider()
            ListRow("Muhammad Abdullah Siddiqui", text = "Class 5 – A, Roll 2", picture = { Avatar("Muhammad Abdullah") }, onClick = {}) { Pill("Rs\u00A05,000", PillTone.Bad) }
            ListDivider()
            ListRow("Hamza Ali", text = "Class 5 – A, Roll 5", picture = { Avatar("Hamza Ali") }, onClick = {}) { Pill("ADM-0005", PillTone.Muted) }
            ListDivider()
            ListRow("Class 1 A", text = "34 students", picture = { IconTile(TkIcons.Attendance, accent = Accent.Gold) }) { SmallAction("Take", {}) }
            ListDivider()
            val swiped = rememberSwipedRow().also { it.key = "open" }
            SwipeRow("open", listOf(SwipeAction("Collect", TkIcons.Wallet, SwipeColors.First) {}, SwipeAction("Message", TkIcons.Chat, SwipeColors.Second) {}), swiped) {
                ListRow("Bilal Hussain", text = "Class 5 – A, Roll 3", picture = { Avatar("Bilal Hussain") }, onClick = {}) { Pill("Waiting", PillTone.Warn) }
            }
        }
        Selector(listOf("Cash", "Bank", "JazzCash"), 1, {})
        Selector(listOf("All", "Paid", "Not paid", "Part paid"), 0, {})
        Selector((1..8).map { "Class $it" }, 1, {})
    }

    @Test fun rows() = shot("P01_rows") { Rows() }
    @Test fun rowsDark() = shot("P02_rows_dark", dark = true) { Rows() }
    @Test @Config(qualifiers = "w320dp-h1100dp-xhdpi") fun rowsLargeText() = shot("P03_rows_text_200", text = 2f) { Rows() }

    /* ------------------------------------------------------------ Timeline */

    private val day = listOf(
        Lesson("08:00", "08:40", "English", "Sana Tariq"), Lesson("08:40", "09:20", "Maths", "Imran Shah"), Lesson("09:20", "10:00", "Urdu", "Sana Tariq"),
        Lesson("10:00", "10:30", "Break", isBreak = true), Lesson("10:30", "11:10", "Science", "Nadia Malik"), Lesson("11:10", "11:50", "Islamiat", "Sana Tariq"),
    )

    @Test fun timeline() = shot("P04_timeline") { Column(Modifier.padding(16.dp)) { Timeline(day, now = 9 * 60 + 41) } }
    @Test fun timelineDark() = shot("P05_timeline_dark", dark = true) { Column(Modifier.padding(16.dp)) { Timeline(day, now = 9 * 60 + 41) } }
    @Test @Config(qualifiers = "w320dp-h1000dp-xhdpi") fun timelineLargeText() = shot("P06_timeline_text_200", text = 2f) { Column(Modifier.padding(16.dp)) { Timeline(day, now = 9 * 60 + 41) } }

    /* ------------------------------------------------------------ Pages */

    private fun LazyListScope.students(side: Boolean) = items(20) { i ->
        val name = listOf("Ahmed Raza", "Ayesha Khan", "Bilal Hussain", "Fatima Noor")[i % 4]
        Column(Modifier.padding(horizontal = if (side) 16.dp else 0.dp, vertical = 5.dp)) { TCard(padding = RowsPadding) { ListRow(name, text = "Class 5 – A, Roll ${i + 1}", picture = { Avatar(name) }) { Pill("Paid", PillTone.Good) } } }
    }

    /** How far the list has been scrolled: which item is at the top, and by how much of it. */
    @Composable private fun at(item: Int, by: Int = 0): LazyListState = rememberLazyListState(item, by)

    @Composable private fun Students(state: LazyListState) = LargeTitlePage("Students", subtitle = "412 students", onBack = {}, action = { RoundIconButton(TkIcons.AddPerson, "Admit", {}, primary = true) }, state = state) { students(false) }

    @Test fun largeTitle() = shot("P07_large_title") { Students(at(0)) }
    @Test fun largeTitleScrolled() = shot("P08_large_title_scrolled") { Students(at(2, 60)) }
    @Test fun largeTitleScrolledDark() = shot("P09_large_title_scrolled_dark", dark = true) { Students(at(2, 60)) }
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi") fun largeTitleLargeText() = shot("P10_large_title_text_200", text = 2f) { Students(at(0)) }

    @Composable private fun Collected(state: LazyListState) = HeroPage(
        "Fees", onBack = {}, action = { BarButton(TkIcons.Share, "Share", {}, dark = true) }, state = state,
        hero = {
            Text("Received in December", color = LocalTaleemColors.current.heroMuted, style = MaterialTheme.typography.bodySmall)
            MoneyText("Rs\u00A01,235,000", style = MaterialTheme.typography.headlineLarge, color = Color.White)
            HeroInset(Modifier.padding(top = 16.dp).fillMaxWidth()) { Text("37 families are overdue", color = Color.White, style = MaterialTheme.typography.bodyMedium) }
        },
    ) { students(true) }

    @Test fun hero() = shot("P11_hero") { Collected(at(0)) }
    @Test fun heroHalfway() = shot("P12_hero_halfway") { Collected(at(0, 160)) }
    @Test fun heroCoveredDark() = shot("P13_hero_covered_dark", dark = true) { Collected(at(3, 40)) }
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi") fun heroLargeText() = shot("P14_hero_text_200", text = 2f) { Collected(at(0)) }

    /* ------------------------------------------------------------ Tab bar */

    private val tabs = listOf(BarTab("home", "Home", TkIcons.Home), BarTab("students", "Students", TkIcons.Students), BarTab("fees", "Fees", TkIcons.Wallet), BarTab("more", "More", TkIcons.Grid, badge = 2))

    @Composable
    private fun WithBar(plus: Boolean, open: Boolean = false) {
        val backdrop = rememberBackdrop()
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().under(backdrop)) { LargeTitlePage("Students", bottom = FloatingBarSpace) { students(false) } }
            FloatingTabBar(tabs, "students", {}, backdrop, Modifier.align(Alignment.BottomCenter), plusOpen = open, onPlus = if (plus) ({}) else null)
        }
    }

    @Test fun tabBar() = shot("P15_tab_bar") { WithBar(true) }
    @Test fun tabBarDark() = shot("P16_tab_bar_dark", dark = true) { WithBar(true, open = true) }
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi") fun tabBarLargeText() = shot("P17_tab_bar_text_200", text = 2f) { WithBar(true) }
    @Test @Config(qualifiers = "w800dp-h1000dp-hdpi") fun tabBarWide() = shot("P18_tab_bar_wide") { WithBar(false) }

    /* ------------------------------------------------------------ Confirm box and message capsule */

    @Composable
    private fun Asking() = Column(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        MessageCapsule(Told("Saved"))
        MessageCapsule(Told("Attendance saved: 25 present, 2 absent, 1 late."))
        MessageCapsule(Told("No internet connection. Please try again.", ok = false))
        ConfirmContent("Sign out?", "You will need your password to sign in again on this phone.", "Sign out", {}, {})
        ConfirmContent("Reverse receipt RCP-000412?", "The money is taken off and the invoices open again. This can't be undone.", "Reverse", {}, {}) { TextInput("", {}, "Reason *") }
    }

    @Test fun asking() = shot("P19_confirm_and_messages") { Asking() }
    @Test fun askingDark() = shot("P20_confirm_and_messages_dark", dark = true) { Asking() }
    @Test @Config(qualifiers = "w320dp-h1300dp-xhdpi") fun askingLargeText() = shot("P21_confirm_and_messages_text_200", text = 2f) { Asking() }
}
