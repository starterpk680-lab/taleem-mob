package store.taleemerp.gateway

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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

/** The SMS phone app on a small phone with large text, a normal phone, dark mode and a tablet. Images join the app's screenshots. */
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
    private val allowed = Perms(sms = true, phone = true, notifications = true)
    private val noSms = Perms(sms = false, phone = true, notifications = true)

    private fun status(perms: Perms = allowed, l: LiveStatus = live, help: Boolean = false, blocked: Boolean = false, battery: Boolean = true): @Composable () -> Unit = {
        StatusScreen(pairing, l, sims, perms, help, blocked, battery, stopped = false, {}, {}, {}, {}, {}, false, {}, {}, {})
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun pair_scan() = shot("90_sms_pair") { PairScreen(PairForm(), device, sims, {}, {}, {}, {}) }

    @Test @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun pair_typed_small_large_text() = shot("91_sms_pair_typed_small", fontScale = 1.5f) {
        PairScreen(PairForm("9014817", typing = true, error = "This code is wrong or has expired. Get a new code from SMS settings on the website."), device, sims, {}, {}, {}, {})
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun status_sending() = shot("92_sms_status") { status(battery = false)() }

    @Test @Config(qualifiers = "w360dp-h1600dp-xhdpi")
    fun status_no_sms_permission_steps() = shot("93_sms_permission_steps") { status(perms = noSms, help = true)() }

    @Test @Config(qualifiers = "w320dp-h900dp-mdpi")
    fun status_start_without_permission_dark_large_text() = shot("94_sms_permission_start_dark", dark = true, fontScale = 1.3f) {
        status(perms = noSms, l = live.copy(running = false), blocked = true)()
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun status_tablet() = shot("95_sms_status_tablet") { status()() }

    /** Battery saver: asleep between wake-ups from the website, with the choice of how it runs. */
    @Test @Config(qualifiers = "w360dp-h1400dp-xhdpi")
    fun status_asleep_battery_saver() = shot("96_sms_asleep_battery_saver") {
        StatusScreen(pairing, live.copy(running = false), sims, allowed, false, false, true, stopped = false, {}, {}, {}, {}, {}, false, {}, {}, {}, saver = true, wakeOk = true, wakeOkAt = "25 Dec, 3:00 PM", lastContact = "25 Dec, 3:00 PM")
    }

    /** Battery saver chosen, but the website cannot wake phones yet: it stays on and says why. */
    @Test @Config(qualifiers = "w360dp-h1400dp-xhdpi")
    fun status_saver_not_ready() = shot("97_sms_saver_not_ready") {
        StatusScreen(pairing, live, sims, allowed, false, false, true, stopped = false, {}, {}, {}, {}, {}, false, {}, {}, {}, saverBlocked = "The website cannot wake phones yet (phone notifications are not set up there), so it stays on.")
    }

    /** The school's account is paused: still connected, and it says why nothing goes out. */
    @Test @Config(qualifiers = "w360dp-h1400dp-xhdpi")
    fun status_school_paused() = shot("98_sms_school_paused") {
        StatusScreen(
            pairing, LiveStatus(), sims, allowed, false, false, true, stopped = false, {}, {}, {}, {}, {}, false, {}, {}, {}, saver = true,
            trouble = "The school's account is paused. SMS are sent again when it is active; the phone stays connected. It asks again every 15 minutes.", schoolPaused = true,
        )
    }

    /** Android's SMS limit: goes on by itself, and says when it is done. */
    @Test @Config(qualifiers = "w360dp-h1700dp-xhdpi")
    fun status_sending_slowly() = shot("99_sms_sending_slowly") {
        val slow = live.copy(state = live.state!!.copy(waiting = 142, paced = true, doneAbout = "11:40 AM"))
        StatusScreen(pairing, slow, sims, allowed, false, false, true, stopped = false, {}, {}, {}, {}, {}, false, {}, {}, {}, saver = true)
    }

    @Test @Config(qualifiers = "w320dp-h2400dp-mdpi")
    fun status_sending_slowly_large_text() = shot("99b_sms_sending_slowly_large", dark = true, fontScale = 1.5f) {
        val slow = live.copy(state = live.state!!.copy(waiting = 142, paced = true, doneAbout = "9:05 AM tomorrow"))
        StatusScreen(pairing, slow, sims, allowed, false, false, true, stopped = false, {}, {}, {}, {}, {}, false, {}, {}, {}, saver = true)
    }

    /** Going faster than Android's limit can send an SMS twice, so there is nothing to choose. */
    @Test @Config(qualifiers = "w360dp-h1700dp-xhdpi")
    fun no_speed_to_choose() {
        compose.setContent { TaleemTheme(ThemeMode.Light) { status()() } }
        compose.onAllNodesWithText("Sending speed", ignoreCase = true).assertCountEquals(0)
        compose.onAllNodesWithText("Up to ", substring = true).assertCountEquals(0)
    }

    private val events = listOf(
        EventLog.Event(1_798_000_000_000L, "Wake-up", "with SMS inside, delayed by Android"),
        EventLog.Event(1_798_000_004_000L, "Sent", "SMS 812 to …567"),
        EventLog.Event(1_798_000_030_000L, "Stopped", "asleep"),
        EventLog.Event(1_798_000_900_000L, "Refused", "Android did not let sending start (ForegroundServiceStartNotAllowedException)"),
    )

    /** Asleep, but the last wake-up was not answered; on the charger; with a screen lock and a log. */
    @Test @Config(qualifiers = "w360dp-h2400dp-xhdpi")
    fun status_not_confirmed() = shot("99c_sms_not_confirmed") {
        StatusScreen(
            pairing, live.copy(running = false), sims, allowed, false, false, true, stopped = false, {}, {}, {}, {}, {}, false, {}, {}, {}, saver = true,
            wakeOk = false, wakeOkAt = "24 Dec, 3:00 PM", lastContact = "25 Dec, 9:12 AM", charging = true, modeAsked = false, screenLock = true, events = events,
        )
    }

    @Test @Config(qualifiers = "w320dp-h3200dp-mdpi")
    fun status_force_stopped_dark_large_text() = shot("99d_sms_force_stopped_large", dark = true, fontScale = 1.5f) {
        StatusScreen(
            pairing, live, sims, allowed, false, false, true, stopped = false, {}, {}, {}, {}, {}, false, {}, {}, {}, alwaysOn = true, charging = true,
            forceStopped = "25 Dec, 2:10 AM", lastContact = "25 Dec, 9:12 AM", events = events,
        )
    }
}
