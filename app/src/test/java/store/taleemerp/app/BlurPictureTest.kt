package store.taleemerp.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.core.designsystem.*

/** The frosted bars with real blur, drawn the way a phone's graphics chip does it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class BlurPictureTest {
    @get:Rule
    val compose = createComposeRule()

    private val mode = "robolectric.pixelCopyRenderMode"
    private var before: String? = null

    @Before fun hardware() { before = System.getProperty(mode); System.setProperty(mode, "hardware") }
    @After fun back() { if (before == null) System.clearProperty(mode) else System.setProperty(mode, before!!) }

    @Composable
    private fun Page() {
        val backdrop = rememberBackdrop()
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().under(backdrop)) {
                LargeTitlePage("Students", onBack = {}, state = rememberLazyListState(3, 40), bottom = FloatingBarSpace) {
                    items(30) { i -> Column(Modifier.padding(vertical = 5.dp)) { TCard(padding = RowsPadding) { ListRow("Student ${i + 1}", text = "Class 5", picture = { IconTile(TkIcons.Students) }) { Pill("Paid", PillTone.Good) } } } }
                }
            }
            FloatingTabBar(listOf(BarTab("home", "Home", TkIcons.Home), BarTab("students", "Students", TkIcons.Students), BarTab("fees", "Fees", TkIcons.Wallet), BarTab("more", "More", TkIcons.Grid)), "students", {}, backdrop, Modifier.align(Alignment.BottomCenter), onPlus = {})
        }
    }

    private fun shot(name: String, dark: Boolean) {
        compose.setContent { CompositionLocalProvider(LocalBlur provides true) { TaleemTheme(if (dark) ThemeMode.Dark else ThemeMode.Light) { Page() } } }
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test fun blur() = shot("P22_real_blur", false)
    @Test fun blurDark() = shot("P23_real_blur_dark", true)
}
