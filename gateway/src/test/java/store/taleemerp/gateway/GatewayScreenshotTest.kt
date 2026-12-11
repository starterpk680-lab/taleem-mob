package store.taleemerp.gateway

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode

/** The SMS phone app on a small phone with large text, a normal phone (dark) and a tablet. Images join the app's screenshots. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class GatewayScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun shot(name: String, dark: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, fontScale)) {
                TaleemTheme(if (dark) ThemeMode.Dark else ThemeMode.Light) { content() }
            }
        }
        compose.onRoot().captureRoboImage("../app/screenshots/$name.png")
    }

    private val sims = listOf(Sim(0, "Jazz", null, 1), Sim(1, "Zong", "03111234567", 2))
    private val device = DeviceInfo("Samsung", "Galaxy A12", "11", "1.0.0")
    private val pairing = GatewayStore.Pairing("x", "al-noor", "Al-Noor Public School", "Samsung Galaxy A12")
    private val live = LiveStatus(running = true, state = GatewayState("Al-Noor Public School", "Samsung Galaxy A12", waiting = 14, sentToday = 86, simSlot = 1), sentHere = 86, lastContact = 1)

    @Test @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun pair_small_large_text() = shot("90_sms_pair_small", fontScale = 1.5f) {
        PairScreen(PairForm("al-noor", "2065"), device, sims, Perms(sms = false, phone = true, notifications = true), {}, {}, {}, {})
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun pair_error() = shot("91_sms_pair_error") {
        PairScreen(PairForm("al-noor", "206508", error = "This code is wrong or has expired. Get a new code from SMS settings on the website."), device, sims, Perms(true, true, true), {}, {}, {}, {})
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun status_sending() = shot("92_sms_status") {
        StatusScreen(pairing, live, sims, Perms(true, true, true), batteryFree = false, stopped = false, {}, {}, {}, {}, false, {}, {}, {})
    }

    @Test @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun status_paused_dark_large_text() = shot("93_sms_status_paused_dark", dark = true, fontScale = 1.3f) {
        StatusScreen(pairing, live.copy(state = live.state!!.copy(paused = true, waiting = 0)), sims, Perms(true, true, false), batteryFree = true, stopped = false, {}, {}, {}, {}, false, {}, {}, {})
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun status_tablet() = shot("94_sms_status_tablet") {
        StatusScreen(pairing, live, sims, Perms(true, true, true), batteryFree = true, stopped = false, {}, {}, {}, {}, false, {}, {}, {})
    }
}
