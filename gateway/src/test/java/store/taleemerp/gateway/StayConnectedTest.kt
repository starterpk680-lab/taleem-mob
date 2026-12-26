package store.taleemerp.gateway

import android.app.AlarmManager
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Part 2 of the SMS gateway brief: the phone stays connected and its SMS go out. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class StayConnectedTest {
    private class FakeKeystore : KeyCipher {
        var broken = false
        override fun encrypt(plain: String) = if (broken) null else "f:$plain"
        override fun decrypt(stored: String) = if (broken) null else stored.removePrefix("f:")
    }

    private class FakeFirebase(var address: String?) : PushAddress {
        var forgotten = 0
        override suspend fun current() = address
        override suspend fun forget() { forgotten++; address = "fresh-$forgotten" }
    }

    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private val keystore = FakeKeystore()
    private val firebase = FakeFirebase("address-1")
    private lateinit var server: MockWebServer
    private lateinit var store: GatewayStore

    private var clock = 1_800_000_000_000L
    private val minute = 60_000L

    /** What the website answers to a heartbeat. */
    private var answer = 200 to """{"school":"Al-Noor","waiting":0,"active":true,"can_wake":true}"""
    private var jobs = mutableListOf<String>()
    private val asked = mutableListOf<Pair<String, String>>()
    private val sent = mutableListOf<Long>()
    private var serviceMayStart = true
    private var signal = true

    @Before fun setUp() {
        GatewayStore.cipherFor = { keystore }
        listOf("gateway", "gateway_delivery", "gateway_pushed", SmsPace.PREFS).forEach { context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
        store = GatewayStore(context)
        store.save(GatewayStore.Pairing("gw_key", "al-noor", "Al-Noor", "School phone"))
        server = MockWebServer().apply {
            dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.path!!.substringAfterLast('/')
                    asked += path to request.body.readUtf8()
                    if (answer.first != 200) return MockResponse().setResponseCode(answer.first).setBody(answer.second)
                    return MockResponse().setBody(if (path == "jobs") """{"jobs":[${jobs.joinToString(",").also { jobs.clear() }}],"active":true}""" else answer.second)
                }
            }
            start()
        }
    }

    @After fun tearDown() {
        server.shutdown()
        GatewayStore.cipherFor = ::GatewayCipher
    }

    private fun checkIn() = runBlocking {
        CheckIn(
            store, GatewayApi(server.url("/").toString()), DeliveryLedger(context), HeldSms(PushedJobs(context), DeliveryLedger(context)), firebase, SmsPace(context.getSharedPreferences(SmsPace.PREFS, Context.MODE_PRIVATE)) { clock }, { 1 },
            heartbeat = { PhoneInfo(context).heartbeat(store) }, smsAllowed = { true }, running = { false }, startService = { serviceMayStart },
            gapMs = 0, settleMs = 0, now = { clock },
        ) { job -> if (signal) { sent += job.id; SmsResult(job.id, "sent") } else SmsOutcome.of(job.id, listOf(4)) }.run()
    }

    private fun heartbeats() = asked.filter { it.first == "heartbeat" }.map { it.second }

    private val removed = 401 to """{"code":"phone_removed","message":"This phone is not connected to a school."}"""
    private val fine = 200 to """{"school":"Al-Noor","waiting":0,"active":true,"can_wake":true}"""

    /* ------------------------------------------------------------ B1 */

    @Test fun b1_a_suspended_school_keeps_the_pairing_and_the_phone_says_why() {
        answer = 403 to """{"code":"school_paused","message":"The school's account is paused."}"""
        repeat(200) { checkIn(); clock += 15 * minute } // two days
        assertTrue(store.paired)
        assertTrue(store.hold.orEmpty(), store.hold.orEmpty().contains("paused"))
        answer = fine
        assertEquals(CheckIn.Outcome.Done, checkIn())
        assertNull("no complaint any more", store.hold)
        assertEquals("gw_key", store.pairing()?.token)
    }

    @Test fun b1_removed_is_believed_only_when_said_twice_ten_minutes_apart() {
        answer = removed
        checkIn()
        assertTrue("once", store.paired)
        clock += 9 * minute
        checkIn()
        assertTrue("twice within ten minutes", store.paired)
        clock += 1 * minute
        checkIn()
        assertFalse("still removed after ten minutes", store.paired)
    }

    @Test fun b1_a_good_answer_in_between_starts_again() {
        answer = removed
        checkIn()
        clock += 15 * minute
        answer = fine
        checkIn()
        clock += 15 * minute
        answer = removed
        checkIn()
        assertTrue(store.paired)
    }

    /** An old website, or the hosting itself: no code. */
    @Test fun b1_a_401_without_a_code_needs_a_whole_day() {
        answer = 401 to "<html>Unauthorized</html>"
        repeat(24 * 4) { checkIn(); clock += 15 * minute; assertTrue("after ${it * 15} minutes", store.paired) }
        checkIn()
        assertFalse("after 24 hours", store.paired)
    }

    @Test fun b1_a_lost_key_header_never_disconnects() {
        answer = 403 to """{"code":"key_missing","message":"The phone's key did not arrive."}"""
        repeat(200) { checkIn(); clock += 15 * minute }
        assertTrue(store.paired)
    }

    /** After a restart some phones start in 1970 and jump to today a minute later. */
    @Test fun b1_a_clock_that_jumps_does_not_make_two_bad_answers_a_whole_day() {
        answer = 401 to ""
        val today = clock
        clock = 100_000L
        checkIn()
        clock = today
        checkIn()
        assertTrue(store.paired)
    }

    /* ------------------------------------------------------------ B2 */

    @Test fun b2_a_key_that_cannot_be_read_now_is_tried_again() {
        keystore.broken = true
        assertEquals(CheckIn.Outcome.TryAgain, checkIn())
        assertTrue("still connected", store.paired)
        keystore.broken = false
        assertEquals(CheckIn.Outcome.Done, checkIn())
        assertEquals(1, heartbeats().size)
    }

    @Test fun b2_the_service_waits_for_the_key_instead_of_stopping() {
        keystore.broken = true
        val service = Robolectric.buildService(GatewayService::class.java).create().startCommand(0, 1)
        assertFalse(shadowOf(service.get()).isStoppedBySelf)
        service.destroy()
    }

    @Test fun b2_sending_starts_after_a_restart_even_when_the_key_is_not_ready() {
        keystore.broken = true
        BootReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(GatewayService::class.java.name, shadowOf(context).nextStartedService?.component?.className)
    }

    @Test fun b2_the_key_for_sms_inside_wake_ups_is_not_replaced_while_the_keystore_has_a_problem() {
        val key = store.pushKey
        assertNotNull(key)
        // Reading fails, writing works again a moment later.
        GatewayStore.cipherFor = { object : KeyCipher { override fun encrypt(plain: String) = "f:$plain"; override fun decrypt(stored: String): String? = null } }
        GatewayStore(context).pushKey
        GatewayStore.cipherFor = { keystore }
        assertEquals(key, GatewayStore(context).pushKey)
    }

    /* ------------------------------------------------------------ B3 */

    @Test fun b3_always_on_but_android_refuses_the_service_the_sms_still_go_out() {
        store.alwaysOn = true
        serviceMayStart = false
        answer = 200 to """{"school":"Al-Noor","waiting":2,"active":true,"can_wake":true}"""
        jobs += """{"id":7,"to":"+923001112233","body":"a"}"""
        jobs += """{"id":8,"to":"+923001112234","body":"b"}"""
        checkIn()
        assertEquals(listOf(7L, 8L), sent)
        assertTrue(asked.any { it.first == "report" && it.second.contains("\"id\":8") })
        assertEquals("the reason is kept for the screen", clock, store.startRefusedAt)
    }

    /* ------------------------------------------------------------ B4 */

    @Test fun b4_an_alarm_watches_after_every_restart() {
        BootReceiver().onReceive(context, Intent(Intent.ACTION_BOOT_COMPLETED))
        val alarms = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms
        assertEquals(1, alarms.size)
    }

    @Test fun b4_the_alarm_starts_only_what_is_missing() {
        fun start(saver: Boolean = true, running: Boolean = false, pushed: Boolean = false, since: Long = 5 * minute, net: Boolean = true) =
            Watchdog.mustStart(saver, running, pushed, since, net)
        assertFalse("asleep and checked a moment ago", start())
        assertTrue("the check-in stopped coming", start(since = 40 * minute))
        assertFalse("no internet anyway: save the battery", start(since = 40 * minute, net = false))
        assertTrue("SMS from a wake-up wait on the phone; they need no internet", start(pushed = true, net = false))
        assertTrue("always on must run", start(saver = false))
        assertFalse("always on runs", start(saver = false, running = true))
        assertTrue("runs, but asked nothing for long", start(saver = false, running = true, since = 40 * minute))
        assertTrue("the clock went back", start(since = -minute))
    }

    @Test fun b4_the_alarm_brings_always_on_back_and_sets_the_next_one() {
        store.alwaysOn = true
        WatchdogReceiver().onReceive(context, Intent())
        assertEquals(GatewayService::class.java.name, shadowOf(context).nextStartedService?.component?.className)
        assertEquals(1, shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.size)
        // Stopped by the person: the alarm stays quiet and does not come again.
        GatewayService.stop(context)
        WatchdogReceiver().onReceive(context, Intent())
        assertNull(shadowOf(context).nextStartedService)
        assertEquals(0, shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms.size)
    }

    /* ------------------------------------------------------------ B5 */

    @Test fun b5_a_dead_address_is_replaced_within_one_check_in() {
        store.pushToken = "dead"
        firebase.address = "dead" // Firebase itself still believes in it
        answer = 200 to """{"school":"Al-Noor","waiting":0,"active":true,"can_wake":false,"push_token_bad":true}"""
        checkIn()
        assertEquals(1, firebase.forgotten)
        assertEquals("fresh-1", store.pushToken)
        assertTrue("the website knows the new one", heartbeats().last().contains("\"push_token\":\"fresh-1\""))
        // The website may repeat itself; the new address is not thrown away again at once.
        clock += minute
        checkIn()
        assertEquals(1, firebase.forgotten)
    }

    @Test fun b5_a_new_address_is_noticed_within_a_day() {
        store.pushToken = "address-1"
        checkIn()
        firebase.address = "address-2"
        clock += 25 * 60 * minute
        checkIn()
        assertTrue(heartbeats().last().contains("\"push_token\":\"address-2\""))
    }

    /* ------------------------------------------------------------ reason, not_tried */

    @Test fun reports_say_why_and_which_were_never_tried() = runBlocking {
        val ledger = DeliveryLedger(context)
        val results = SmsBatch(ledger, SmsPace(context), { 1 }, 0) { SmsOutcome.of(it.id, listOf(4)) }.run((1L..3L).map { SmsJob(it, "+92", "x") })
        assertEquals(listOf("retry", "not_tried", "not_tried"), results.map { it.status })
        ledger.queue(results)
        ledger.flush(GatewayApi(server.url("/").toString()), "gw_key")
        val body = asked.last().second
        assertTrue(body, body.contains("\"reason\":\"no_signal\"") && body.contains("\"status\":\"not_tried\""))
        assertEquals(listOf("radio_off", "limit", "unconfirmed"), listOf(SmsOutcome.of(1, listOf(2)), SmsOutcome.of(1, listOf(5)), SmsOutcome.of(1, null)).map { it.reason })
    }

    @Test fun twenty_minutes_without_signal_then_every_sms_goes_out_once() {
        serviceMayStart = false
        answer = 200 to """{"school":"Al-Noor","waiting":3,"active":true,"can_wake":true}"""
        fun handOut() { (1..3).forEach { jobs += """{"id":$it,"to":"+92300111223$it","body":"x"}""" } }
        signal = false
        repeat(2) { handOut(); checkIn(); clock += 10 * minute }
        assertTrue("nothing left the phone", sent.isEmpty())
        signal = true
        repeat(2) { handOut(); checkIn(); clock += 10 * minute } // handed out again although sent: a report was late
        assertEquals(listOf(1L, 2L, 3L), sent)
    }

    /** No internet for a while: "no signal" waits in the outbox, then the SMS goes out. Only the last word counts. */
    @Test fun a_later_result_replaces_an_older_try_later() {
        val ledger = DeliveryLedger(context)
        ledger.queue(listOf(SmsResult(1, "retry", "No signal", "no_signal"), SmsResult(2, "not_tried")))
        ledger.queue(listOf(SmsResult(1, "sent"), SmsResult(2, "retry", "No signal", "no_signal")))
        assertEquals(listOf(1L to "sent", 2L to "retry"), ledger.pending().map { it.id to it.status })
        ledger.queue(listOf(SmsResult(1, "delivered")))
        assertEquals("sent and delivered are both kept", listOf("sent", "delivered"), ledger.pending().filter { it.id == 1L }.map { it.status })
    }
}
