package store.taleemerp.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.app.smooth.Frame
import store.taleemerp.app.smooth.Smoothness
import store.taleemerp.app.smooth.SmoothnessResult
import store.taleemerp.app.smooth.Tap
import store.taleemerp.app.smooth.smoothness
import store.taleemerp.app.smooth.smoothnessText
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode

/** The numbers of the check behind the version number, and how they are told. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class SmoothnessTest {
    @get:Rule
    val compose = createComposeRule()

    private val ms = 1_000_000L
    /** A picture every 16 ms from the first second on, each taking [took] ms of the 16 it may take. */
    private fun frames(n: Int, took: (Int) -> Long) = (0 until n).map { Frame(1_000 * ms + it * 16 * ms, took(it) * ms, 16 * ms) }

    @Test
    fun pictures_in_time_frozen_and_slow_ones_are_counted() {
        val r = smoothness(frames(100) { if (it == 50) 900 else if (it % 25 == 0) 20 else 8 }, emptyList(), 60, 2)!!
        assertEquals(96.0, r.inTime, 0.001)
        assertEquals(1, r.frozen)
        assertEquals(8.0, r.usual, 0.0)
        assertEquals(900.0, r.slowest, 0.0)
        assertTrue(r.smooth)
        assertFalse(r.neverFrozen)
    }

    @Test
    fun a_tap_counts_from_the_finger_to_the_first_picture_after_it() {
        val all = frames(100) { 8 }
        // Lifted at 1100 ms, handled at 1101: the next picture begins at 1112 and is there at 1120.
        val quick = Tap(1_100 * ms, 1_101 * ms)
        // Lifted at 1200 ms while the app was busy, handled at 1310: the next picture begins at 1320 and is there at 1328.
        val late = Tap(1_200 * ms, 1_310 * ms)
        // Nothing was drawn after it: a tap on an empty place says nothing about speed.
        val nothing = Tap(9_000 * ms, 9_001 * ms)
        val r = smoothness(all, listOf(quick, late, nothing), 60, 2)!!
        assertEquals(2, r.taps)
        assertEquals(1, r.tapsInTime)
        assertEquals(128.0, r.slowestTap, 0.001)
        assertFalse(r.quick)
    }

    @Test
    fun a_few_pictures_say_nothing() = assertNull(smoothness(frames(29) { 8 }, emptyList(), 60, 1))

    private val good = Smoothness(3240, 97.36, 6.4, 13.0, 48.0, 0, 30, 30, 62.0, 90, 64)
    private val bad = Smoothness(2110, 88.2, 11.2, 24.0, 910.0, 2, 24, 21, 240.0, 60, 58)

    @Test
    fun the_text_to_send_holds_numbers_and_the_phone_only() = assertEquals(
        "TaleemERP smoothness check\nInfinix X6831, Android 14, app 1.0.223 (223)\nPictures in time: 97.4% of 3240 (goal 95%)\nFrozen longer than 0.7 s: 0\nTaps answered within 100 ms: 30 of 30, slowest 62\u00A0ms\nUsual 6.4\u00A0ms, slow (95%) 13\u00A0ms, slowest 48\u00A0ms; 90 Hz, 64 s",
        smoothnessText(good, "Infinix X6831, Android 14", "1.0.223 (223)"),
    )

    private fun show(dark: Boolean, text: Float, r: Smoothness?, onSend: (String) -> Unit = {}) = compose.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, text)) {
            TaleemTheme(if (dark) ThemeMode.Dark else ThemeMode.Light) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { SmoothnessResult(r, onSend) {} } }
        }
    }

    @Test
    fun a_good_result_can_be_sent() {
        var sent = ""
        show(dark = false, text = 1f, good) { sent = it }
        compose.onRoot().captureRoboImage("screenshots/S01_smoothness_good.png")
        compose.onNodeWithText("Send result").performClick()
        assertTrue(sent.startsWith("TaleemERP smoothness check\n"))
    }

    @Test @Config(qualifiers = "w320dp-h900dp-xhdpi")
    fun a_bad_result_with_large_text() { show(dark = true, text = 2f, bad); compose.onRoot().captureRoboImage("screenshots/S02_smoothness_bad_dark_text_200.png") }

    @Test
    fun too_little_to_say() { show(dark = false, text = 1f, null); compose.onRoot().captureRoboImage("screenshots/S03_smoothness_too_little.png") }
}
