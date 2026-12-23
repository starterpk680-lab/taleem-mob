package store.taleemerp.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.core.designsystem.BarTab
import store.taleemerp.core.designsystem.FloatingTabBar
import store.taleemerp.core.designsystem.rememberBackdrop
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.ThemeMode

/** The bottom menu alone: light, dark, and the largest phone text on a small phone. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class TabBarScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val parentTabs = listOf(
        BarTab("home", "Home", TkIcons.Home, 0),
        BarTab("homework", "Homework", TkIcons.Book, 2),
        BarTab("attendance", "Attendance", TkIcons.Attendance, 0),
        BarTab("fees", "Fees", TkIcons.Wallet, 0),
        BarTab("__more", "More", TkIcons.Grid, 1),
    )

    private fun shot(name: String, selected: String, dark: Boolean = false, fontScale: Float = 1f) {
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, fontScale)) {
                TaleemTheme(if (dark) ThemeMode.Dark else ThemeMode.Light) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) { FloatingTabBar(parentTabs, selected, {}, rememberBackdrop()) }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("screenshots/00_$name.png")
    }

    @Test @Config(qualifiers = "w411dp-h200dp-xxhdpi")
    fun tabBar_light() = shot("tab_bar_light", "home")

    @Test @Config(qualifiers = "w411dp-h200dp-night-xxhdpi")
    fun tabBar_dark() = shot("tab_bar_dark", "attendance", dark = true)

    @Test @Config(qualifiers = "w320dp-h200dp-xhdpi")
    fun tabBar_largestText_smallPhone() = shot("tab_bar_largest_text_small_phone", "attendance", fontScale = 2f)
}
