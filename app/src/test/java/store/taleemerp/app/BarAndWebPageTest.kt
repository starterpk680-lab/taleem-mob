package store.taleemerp.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.app.navigation.RoleNav
import store.taleemerp.app.ui.home.ShellFrame
import store.taleemerp.app.ui.web.InAppWebScreen
import store.taleemerp.core.designsystem.LocalBlur
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode

/** Two things seen on a real phone: the bottom bar showed another part of the page, and boxes on a website page opened closed. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class BarAndWebPageTest {
    @get:Rule
    val compose = createComposeRule()

    private val mode = "robolectric.pixelCopyRenderMode"
    private var before: String? = null

    @Before fun hardware() { before = System.getProperty(mode); System.setProperty(mode, "hardware") }
    @After fun back() { if (before == null) System.clearProperty(mode) else System.setProperty(mode, before!!) }

    private fun picture(name: String): Bitmap {
        compose.waitForIdle()
        val file = "screenshots/$name.png"
        compose.onRoot().captureRoboImage(file)
        return BitmapFactory.decodeFile(file)
    }

    private fun different(a: Bitmap, b: Bitmap): Int {
        var n = 0
        for (y in 0 until a.height) for (x in 0 until a.width) {
            val p = a.getPixel(x, y)
            val q = b.getPixel(x, y)
            if (listOf(0, 8, 16).any { abs((p shr it and 0xFF) - (q shr it and 0xFF)) > 6 }) n++
        }
        return n
    }

    /** The bar slides away while a screen lies over the tabs. Back again it must blur what is under it now, not what was under it on its way. */
    @Test
    fun the_bar_looks_the_same_after_it_was_away() {
        val items = RoleNav.items("staff", true, emptyList(), listOf("fees", "exams", "communication"))
        var selected by mutableStateOf("home")
        compose.setContent {
            CompositionLocalProvider(LocalBlur provides true) {
                TaleemTheme(ThemeMode.Light) {
                    ShellFrame(items, selected, { selected = it }, online = true, schoolName = "Al-Noor", schoolLogo = null, actions = RoleNav.quickActions("staff", true, emptyList(), items)) { _, _ ->
                        // Stripes: a wrong place shows at once.
                        Column(Modifier.fillMaxSize()) { repeat(15) { i -> Box(Modifier.weight(1f).fillMaxWidth().background(listOf(Color.Red, Color.Blue, Color.Yellow)[i % 3])) } }
                    }
                }
            }
        }
        val first = picture("P24_bar_first")
        selected = "collect"
        val away = picture("P24b_bar_away")
        assertTrue("the bar has gone", different(first, away) > 5_000)
        // A phone draws the bar on its way too; a test only does when it is stopped there.
        compose.mainClock.autoAdvance = false
        selected = "home"
        repeat(6) { compose.mainClock.advanceTimeByFrame(); compose.waitForIdle() }
        val coming = picture("P24d_bar_coming")
        assertTrue("the bar is on its way", different(first, coming) > 1_000 && different(away, coming) > 1_000)
        compose.mainClock.autoAdvance = true
        assertEquals("pixels that differ", 0, different(first, picture("P24c_bar_back")))
    }

    /**
     * Android's web view takes "wrap content" to mean: the page's own height is not known, so 92% of the
     * screen is 92% of nothing, and every box on a website page opened as a thin strip.
     */
    @Test
    fun a_website_page_knows_how_high_the_screen_is() {
        lateinit var root: View
        compose.setContent {
            root = LocalView.current
            TaleemTheme(ThemeMode.Light) { InAppWebScreen("Subjects", "https://taleemerp.net/app/al-noor/from-app/x", "taleemerp.net", {}, {}) }
        }
        compose.waitForIdle()
        fun find(v: View): WebView? = v as? WebView ?: (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) } }
        val web = find(root)
        assertNotNull(web)
        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, web!!.layoutParams.height)
        assertEquals(ViewGroup.LayoutParams.MATCH_PARENT, web.layoutParams.width)
    }
}
