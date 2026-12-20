package store.taleemerp.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Payments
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
import store.taleemerp.app.ui.home.TabSpec
import store.taleemerp.app.ui.home.TaleemTabBar
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode

/** The bottom menu alone: light, dark, and the largest phone text on a small phone. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class TabBarScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val parentTabs = listOf(
        TabSpec("home", "Home", Icons.Outlined.Home, 0),
        TabSpec("homework", "Homework", Icons.AutoMirrored.Outlined.MenuBook, 2),
        TabSpec("attendance", "Attendance", Icons.Outlined.CalendarMonth, 0),
        TabSpec("fees", "Fees", Icons.Outlined.Payments, 0),
        TabSpec("__more", "More", Icons.Outlined.GridView, 1),
    )

    private fun shot(name: String, selected: String, dark: Boolean = false, fontScale: Float = 1f) {
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, fontScale)) {
                TaleemTheme(if (dark) ThemeMode.Dark else ThemeMode.Light) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) { TaleemTabBar(parentTabs, selected) {} }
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
