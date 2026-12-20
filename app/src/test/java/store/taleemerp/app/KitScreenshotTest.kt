package store.taleemerp.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.core.designsystem.AdaptiveRow
import store.taleemerp.core.designsystem.ChipRow
import store.taleemerp.core.designsystem.Hero
import store.taleemerp.core.designsystem.HeroHeadline
import store.taleemerp.core.designsystem.ListCard
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.NoticeBanner
import store.taleemerp.core.designsystem.OverviewTile
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.QuickTile
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode

/**
 * The shared building blocks of the 2026 look on one page (light, dark, largest text),
 * so a change to the design kit can be checked at a glance. Images go to app/screenshots/.
 * Sample words only; real screens show real data.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class KitScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun shot(name: String, dark: Boolean = false, fontScale: Float = 1f) {
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, fontScale)) {
                TaleemTheme(if (dark) ThemeMode.Dark else ThemeMode.Light) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Gallery() }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/00_$name.png")
    }

    @Composable
    private fun Gallery() {
        val c = LocalTaleemColors.current
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Hero(Modifier.fillMaxWidth(), lamp = true, padding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
                Text("Good evening, Ayesha", style = MaterialTheme.typography.titleLarge)
                HeroHeadline("Light a lamp of learning; ", "it lights others.")
            }
            AdaptiveRow(4) { i, m ->
                when (i) {
                    0 -> QuickTile(Icons.Outlined.Payments, "Fees", {}, m)
                    1 -> QuickTile(Icons.Outlined.CalendarMonth, "Attendance", {}, m, badge = 2)
                    2 -> QuickTile(Icons.AutoMirrored.Outlined.MenuBook, "Homework", {}, m)
                    else -> QuickTile(Icons.Outlined.School, "Results", {}, m)
                }
            }
            SectionHeader("Overview", link = "View all", onLink = {})
            AdaptiveRow(3, minCellWidth = 96.dp) { i, m ->
                when (i) {
                    0 -> OverviewTile("92%", "Attendance this month", Icons.Outlined.CheckCircle, m)
                    1 -> OverviewTile("Rs 4,500", "Fee due", Icons.Outlined.Receipt, m, tint = c.warning, tintBg = c.warningBg)
                    else -> OverviewTile("3", "New homework", Icons.AutoMirrored.Outlined.MenuBook, m, tint = c.blue, tintBg = c.blueBg)
                }
            }
            ChipRow(listOf("All", "Due", "Paid", "Overdue"), "All", { it }, {}, count = { mapOf("All" to 6, "Due" to 2, "Paid" to 3, "Overdue" to 1)[it] })
            NoticeBanner("1 fee voucher is due this week.", action = "View", onAction = {})
            ListCard("March fee", lines = listOf("Voucher #1024", "Due 10 Mar"), icon = Icons.Outlined.Receipt, pill = "Due" to PillTone.Warn, onClick = {})
            ListCard("February fee", lines = listOf("Paid 6 Feb · Bank transfer"), icon = Icons.Outlined.Receipt, pill = "Paid" to PillTone.Good, onClick = {})
            NoticeBanner("Overdue: please pay by Friday.", tone = PillTone.Bad, icon = Icons.Outlined.WarningAmber)
        }
    }

    @Test @Config(qualifiers = "w411dp-h1300dp-xxhdpi")
    fun kit_light() = shot("kit_light")

    @Test @Config(qualifiers = "w411dp-h1300dp-night-xxhdpi")
    fun kit_dark() = shot("kit_dark", dark = true)

    @Test @Config(qualifiers = "w360dp-h1700dp-xhdpi")
    fun kit_largestText_smallPhone() = shot("kit_largest_text_small_phone", fontScale = 2f)
}
