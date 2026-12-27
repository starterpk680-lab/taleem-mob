package store.taleemerp.gateway

import android.app.Application
import android.app.Notification
import android.content.Context
import android.os.Bundle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.io.File
import java.util.TimeZone

/** Part 4 of the SMS gateway brief: delayed wake-ups, the restart line, and telling people the truth. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SmsTruthTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private lateinit var store: GatewayStore
    private var clock = 1_800_000_000_000L
    private val minute = 60_000L

    @Before fun setUp() {
        listOf("gateway", "gateway_wakes", "gateway_delivery", SmsPace.PREFS).forEach { context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
        File(context.filesDir, "events.log").delete()
        GatewayStore.cipherFor = { object : KeyCipher { override fun encrypt(plain: String) = "f:$plain"; override fun decrypt(stored: String) = stored.removePrefix("f:") } }
        store = GatewayStore(context)
        store.save(GatewayStore.Pairing("gw_key", "al-noor", "Al-Noor", "School phone"))
    }

    @After fun tearDown() { GatewayStore.cipherFor = ::GatewayCipher }

    /* ------------------------------------------------------------ B6 */

    private fun wakeUp(delivered: String, original: String = "high") = RemoteMessage(
        Bundle().apply { putString("google.delivered_priority", delivered); putString("google.original_priority", original); putString("type", "sms_wake") },
    )

    @Test fun a_wake_up_that_google_lowered_is_recognised_and_counted_for_7_days() {
        assertTrue(WakeCounts.lowered(wakeUp("normal")))
        assertFalse(WakeCounts.lowered(wakeUp("high")))
        assertFalse("never asked to be fast", WakeCounts.lowered(wakeUp("normal", "normal")))
        fun counts() = WakeCounts(context.getSharedPreferences("gateway_wakes", Context.MODE_PRIVATE)) { clock }
        counts().add(true)
        clock += 24 * 60 * minute
        repeat(3) { counts().add(false) }
        assertEquals(Wakes(4, 1), counts().week())
        clock += 6 * 24 * 60 * minute
        assertEquals("the first day is over a week old", Wakes(3, 0), counts().week())
    }

    @Test fun the_website_hears_the_counts() {
        WakeCounts(context).add(true)
        assertEquals(Wakes(1, 1), PhoneInfo(context).heartbeat(store).wakes)
    }

    /** Android 12+ hides it for 10 seconds; a wake-up is often finished by then. */
    @Test fun the_sending_notification_shows_at_once() {
        val service = Robolectric.buildService(GatewayService::class.java).create().startCommand(0, 1)
        val note: Notification = shadowOf(service.get()).lastForegroundNotification
        assertEquals(Notification.FOREGROUND_SERVICE_IMMEDIATE, ReflectionHelpers.getField<Int>(note, "mFgsDeferBehavior"))
        service.destroy()
    }

    /* ------------------------------------------------------------ B7 */

    @Test fun the_restart_line_shows_only_with_a_screen_lock() {
        fun titles(lock: Boolean) = readySteps("Google", true, true, true, null, true, true, screenLock = lock).map { it.title }
        assertEquals(5, titles(false).size)
        assertTrue(titles(true).any { it.contains("restart") })
        val keyguard = shadowOf(context.getSystemService(android.app.KeyguardManager::class.java))
        assertFalse(PhoneInfo(context).screenLock())
        keyguard.setIsDeviceSecure(true)
        assertTrue(PhoneInfo(context).screenLock())
    }

    /* ------------------------------------------------------------ C2, C3 */

    @Test fun ready_is_said_only_after_an_answered_wake_up() {
        assertEquals(PhoneStatus.Ready, PhoneStatus.of(saver = true, wakeOk = true))
        assertEquals(PhoneStatus.Unconfirmed, PhoneStatus.of(saver = true, wakeOk = false))
        assertEquals("never woken yet", PhoneStatus.Unconfirmed, PhoneStatus.of(saver = true, wakeOk = null))
    }

    @Test fun the_other_statuses() {
        assertEquals(PhoneStatus.Connected, PhoneStatus.of(running = true))
        assertEquals(PhoneStatus.SchoolPaused, PhoneStatus.of(running = true, schoolPaused = true, problem = "The school's account is paused."))
        assertEquals(PhoneStatus.Blocked, PhoneStatus.of(saver = true, blocked = true, wakeOk = true))
        assertEquals(PhoneStatus.Attention, PhoneStatus.of(running = true, problem = "No internet."))
        assertEquals(PhoneStatus.Stopped, PhoneStatus.of(stopped = true, schoolPaused = true))
        store.refused(GatewayError.NotLetIn("school_paused", "The school's account is paused."), clock)
        assertEquals("school_paused", store.holdCode)
        store.letIn()
        assertNull(store.holdCode)
    }

    private fun server(vararg bodies: String) = MockWebServer().apply { start(); bodies.forEach { enqueue(MockResponse().setBody(it)) } }

    private fun checkIn(server: MockWebServer) = runBlocking {
        val address = object : PushAddress { override suspend fun current(): String? = "tok"; override suspend fun forget() {} }
        CheckIn(
            store, GatewayApi(server.url("/").toString()), DeliveryLedger(context), HeldSms(PushedJobs(context), DeliveryLedger(context)), address, SmsPace(context), { 1 },
            heartbeat = { PhoneInfo(context).heartbeat(store) }, smsAllowed = { true }, running = { false }, startService = { true }, gapMs = 0, settleMs = 0, now = { clock },
        ) { SmsResult(it.id, "sent") }.run()
    }

    @Test fun the_websites_answer_about_the_last_wake_up_is_kept_with_the_last_contact() {
        val s = server("""{"school":"Al-Noor","can_wake":true,"wake_ok":true,"wake_ok_label":"28 Dec, 3:00 PM"}""", """{"school":"Al-Noor","can_wake":true,"wake_ok":false}""")
        checkIn(s)
        assertEquals(true, store.wakeOk)
        assertEquals("28 Dec, 3:00 PM", store.wakeOkAt)
        assertEquals(clock, store.lastContactAt)
        checkIn(s)
        assertEquals(false, store.wakeOk)
        s.shutdown()
    }

    /* ------------------------------------------------------------ C4 */

    @Test fun the_self_test_is_named_once() {
        val s = server("""{"school":"Al-Noor","can_wake":true}""", """{"school":"Al-Noor","can_wake":true}""")
        store.wakeCheck = 41L
        checkIn(s)
        checkIn(s)
        assertTrue(s.takeRequest().body.readUtf8().contains("\"wake_check\":41"))
        assertFalse(s.takeRequest().body.readUtf8().contains("wake_check"))
        s.shutdown()
    }

    /** 26 Dec: the check-in answered after 51 s; the sending service looked 44 minutes later and said "2638 s". */
    @Test fun the_first_contact_after_a_wake_up_is_the_answer() {
        val s = server(*Array(3) { """{"school":"Al-Noor","can_wake":true}""" })
        store.lastWakeAt = clock
        clock += 51_000L
        checkIn(s)
        clock += 2_587_000L
        assertEquals(51L, store.answeredIn(clock))
        checkIn(s)
        assertEquals("a later contact changes nothing", 51L, store.answeredIn(clock))

        store.lastWakeAt = clock // the next wake-up
        assertEquals("not answered yet: until now", 3L, store.answeredIn(clock + 3_000L))
        clock += 7_000L
        checkIn(s)
        assertEquals(7L, store.answeredIn(clock + 60_000L))
        s.shutdown()
    }

    /* ------------------------------------------------------------ C5 */

    @Test fun always_on_is_recommended_once_while_charging() {
        assertTrue(PhoneStatus.recommendAlwaysOn(charging = true, alwaysOn = false, asked = false))
        assertFalse(PhoneStatus.recommendAlwaysOn(charging = false, alwaysOn = false, asked = false))
        assertFalse(PhoneStatus.recommendAlwaysOn(charging = true, alwaysOn = true, asked = false))
        assertFalse(PhoneStatus.recommendAlwaysOn(charging = true, alwaysOn = false, asked = true))
    }

    /* ------------------------------------------------------------ C6 */

    @Test fun the_log_keeps_100_events_and_shortens_numbers() {
        val log = EventLog(File(context.filesDir, "events.log")) { clock }
        repeat(130) { clock += minute; log.add("Sent", "SMS $it to +92 300 1234567") }
        assertEquals(100, log.all().size)
        assertEquals("SMS 129 to …567", log.all().last().detail)
        val text = log.share(DeviceInfo("Infinix", "Hot 40", "14", "1.5"), TimeZone.getTimeZone("Asia/Karachi"))
        assertTrue(text, text.contains("Infinix Hot 40") && text.contains("Sent: SMS 129 to …567"))
        assertFalse(text.contains("1234567"))
    }

    @Test fun the_log_never_holds_a_message() {
        val job = SmsJob(7, "+923001234567", "Ali was absent today")
        val line = SmsOutcome.detail(job, SmsResult(7, "failed", "Could not send: Ali was absent today to 03001234567"))
        EventLog(context).add(SmsOutcome.event("failed"), line)
        val e = EventLog(context).all().last()
        assertEquals("Not sent", e.what)
        assertFalse(e.detail, e.detail.contains("absent") || e.detail.contains("300123"))
        assertTrue(e.detail, e.detail.contains("…567"))
    }

    /* ------------------------------------------------------------ stopped completely */

    @Test fun force_stop_is_told_apart_from_swiping_away_and_updates() {
        assertTrue(ForceStop.byForce(10, "stop store.taleemerp.sms due to from pid 1234"))
        assertFalse(ForceStop.byForce(10, "remove task"))
        assertFalse(ForceStop.byForce(10, "stop store.taleemerp.sms due to installPackageLI"))
        assertFalse("low memory", ForceStop.byForce(3, null))
    }

    @Test fun the_schools_own_speed_is_named() {
        val s = GatewayState(waiting = 5, paced = true, pacedBy = "school")
        assertTrue(GatewayText.slowWhy(s).contains("SMS settings"))
        assertTrue(GatewayText.slowWhy(s.copy(pacedBy = "android")).contains("Android"))
    }
}
