package store.taleemerp.app

import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class RefreshRateTest {
    private val hd60 = ScreenMode(1, 720, 1600, 60f)
    private val hd120 = ScreenMode(2, 720, 1600, 120f)
    private val full144 = ScreenMode(3, 1080, 2400, 144f)

    @Test
    fun the_fastest_mode_at_the_same_resolution_is_chosen() {
        assertEquals(hd120, fastestMode(hd60, listOf(hd60, hd120, full144)))
        assertEquals("already the fastest", hd120, fastestMode(hd120, listOf(hd60, hd120, full144)))
        assertEquals("a phone with one mode keeps it", hd60, fastestMode(hd60, listOf(hd60)))
        assertEquals("a phone that lists nothing keeps it", hd60, fastestMode(hd60, emptyList()))
    }

    @Test
    fun battery_saver_takes_the_request_back() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        @Suppress("DEPRECATION") val current = activity.windowManager.defaultDisplay.mode.modeId
        activity.preferHighRefreshRate()
        assertEquals(current, activity.window.attributes.preferredDisplayModeId)
        shadowOf(activity.getSystemService(PowerManager::class.java)).setIsPowerSaveMode(true)
        activity.preferHighRefreshRate()
        assertEquals(0, activity.window.attributes.preferredDisplayModeId)
    }
}
