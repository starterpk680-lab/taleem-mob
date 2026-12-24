package store.taleemerp.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.app.ui.intro.Intro
import store.taleemerp.app.ui.intro.IntroPicture
import store.taleemerp.core.designsystem.TaleemTheme

/** The opening of the app: how it looks on the way, that it ends by itself, and that a tap ends it. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xhdpi")
class IntroTest {
    @get:Rule
    val compose = createComposeRule()

    private fun pictures(name: String, times: List<Int>) {
        var clock by mutableFloatStateOf(0f)
        compose.setContent { TaleemTheme { IntroPicture { clock } } }
        times.forEach { t ->
            compose.runOnUiThread { clock = t.toFloat() }
            compose.waitForIdle()
            compose.onRoot().captureRoboImage("screenshots/${name}_${t.toString().padStart(4, '0')}.png")
        }
    }

    @Test fun phone() = pictures("I01_intro", listOf(0, 300, 600, 1500))
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi") fun small_phone() = pictures("I02_intro_small", listOf(1500))
    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi") fun tablet() = pictures("I03_intro_tablet", listOf(1500))

    @Test fun film() = pictures("Ifilm", (0..1900 step 33).toList())

    private var done by mutableStateOf(false)

    private fun open() {
        compose.mainClock.autoAdvance = false
        compose.setContent { TaleemTheme { if (!done) Intro { done = true } } }
    }

    @Test
    fun it_ends_by_itself() {
        open()
        compose.mainClock.advanceTimeBy(1_500)
        assertFalse(done)
        compose.mainClock.advanceTimeBy(700)
        assertTrue(done)
    }

    @Test
    fun a_tap_ends_it() {
        open()
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithContentDescription("TaleemERP is opening").performClick()
        compose.mainClock.advanceTimeBy(600)
        assertTrue(done)
    }
}
