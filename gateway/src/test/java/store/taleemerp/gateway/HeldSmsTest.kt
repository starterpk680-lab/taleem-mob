package store.taleemerp.gateway

import android.app.Application
import android.content.Context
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/**
 * SMS that come inside a wake-up: the phone tells the website which ones it still has, never sends one
 * twice, and writes down why it could not send one.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class HeldSmsTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private var keystoreWorks = true
    private lateinit var server: MockWebServer
    private lateinit var store: GatewayStore
    private lateinit var pushed: PushedJobs
    private lateinit var ledger: DeliveryLedger
    private lateinit var held: HeldSms

    private var clock = 1_800_000_000_000L
    private val minute = 60_000L
    private val asked = mutableListOf<String>()
    private var answer = listOf<Long>()
    private var whileAsking: () -> Unit = {}

    @Before fun setUp() {
        listOf("gateway", "gateway_delivery", "gateway_pushed").forEach { context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
        File(context.filesDir, "events.log").delete()
        GatewayStore.cipherFor = {
            object : KeyCipher {
                override fun encrypt(plain: String) = if (keystoreWorks) "f:$plain" else null
                override fun decrypt(stored: String) = if (keystoreWorks) stored.removePrefix("f:") else null
            }
        }
        store = GatewayStore(context)
        store.save(GatewayStore.Pairing("gw_key", "al-noor", "Al-Noor", "School phone"))
        pushed = PushedJobs(context, { clock }) { store.pushKey }
        ledger = DeliveryLedger(context)
        held = HeldSms(pushed, ledger) { clock }
        server = MockWebServer().apply {
            dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    asked += request.body.readUtf8()
                    whileAsking()
                    return MockResponse().setBody("""{"jobs":[${answer.joinToString(",") { """{"id":$it,"to":"+923001112233","body":"Holiday tomorrow"}""" }}]}""")
                }
            }
            start()
        }
    }

    @After fun tearDown() {
        held.finished(taken) // the list of SMS being sent is one for the whole app
        server.shutdown()
        GatewayStore.cipherFor = ::GatewayCipher
    }

    private fun sms(vararg ids: Long) = ids.map { SmsJob(it, "+923001112233", "Holiday tomorrow") }

    private val taken = mutableListOf<SmsJob>()

    private fun collect(): List<SmsJob> = runBlocking { held.collect(GatewayApi(server.url("/").toString()), "gw_key", 10, 28).jobs }.also { taken += it }

    /** The list in the last question, or null when it had none. */
    private fun heldSaid(): List<Long>? = Regex("\"held\":\\[([^]]*)]").find(asked.last())?.groupValues?.get(1)?.split(',')?.mapNotNull(String::toLongOrNull)

    /* ------------------------------------------------------------ held */

    @Test fun every_question_names_the_sms_this_phone_still_has() {
        pushed.add(sms(1, 2))
        ledger.queue(listOf(SmsResult(3, "sent"))) // sent, but the website does not know it yet
        collect()
        assertEquals(listOf(1L, 2L, 3L), heldSaid())
    }

    @Test fun nothing_here_is_said_too() {
        collect()
        assertEquals("an empty list, not a missing one", emptyList<Long>(), heldSaid())
    }

    @Test fun an_sms_that_is_being_sent_is_named_until_its_result_is_kept() {
        answer = listOf(7)
        val jobs = collect()
        answer = emptyList()
        collect() // e.g. the check-in, while the service sends
        assertEquals(listOf(7L), heldSaid())
        ledger.queue(listOf(SmsResult(7, "sent")))
        held.finished(jobs)
        collect()
        assertEquals("not reported yet", listOf(7L), heldSaid())
        ledger.confirmed(listOf(SmsResult(7, "sent")))
        collect()
        assertEquals(emptyList<Long>(), heldSaid())
    }

    @Test fun a_batch_that_broke_off_does_not_keep_its_sms_for_ever() {
        answer = listOf(7)
        collect()
        answer = emptyList()
        clock += 14 * minute
        collect()
        assertEquals(listOf(7L), heldSaid())
        clock += 2 * minute
        collect()
        assertEquals("the website may hand it out again", emptyList<Long>(), heldSaid())
    }

    @Test fun a_phone_that_cannot_read_what_it_keeps_says_nothing() {
        pushed.add(sms(1))
        keystoreWorks = false
        collect()
        assertEquals("the website then waits its two minutes", null, heldSaid())
    }

    /* ------------------------------------------------------------ never twice */

    @Test fun a_wake_up_that_comes_late_does_not_send_a_collected_sms_again() {
        answer = listOf(7)
        val jobs = collect()
        ledger.queue(jobs.map { SmsResult(it.id, "retry", reason = "unconfirmed") }) // it may have left
        held.finished(jobs)
        assertEquals("only the new one", 1, pushed.keep(sms(7, 8)))
        assertEquals(listOf(8L), pushed.all().map { it.id })
        pushed.remove(listOf(8L))
        assertEquals("still known when nothing is kept", 0, pushed.keep(sms(7)))
        clock += 31 * minute
        assertEquals("no wake-up is on its way for that long", 1, pushed.keep(sms(7)))
    }

    @Test fun an_sms_that_comes_both_ways_at_the_same_moment_is_sent_once() {
        answer = listOf(7, 8)
        whileAsking = { pushed.add(sms(7)) }
        assertEquals("7 is sent from the wake-up", listOf(8L), collect().map { it.id })
        assertEquals(listOf(7L), pushed.all().map { it.id })
    }

    /* ------------------------------------------------------------ the log says why */

    private var androidStarts = true
    private val did = mutableListOf<String>()

    private fun wakeUp(key: String, exp: Long = clock / 1000 + 1200, type: String = "sms_jobs", vararg ids: Long = longArrayOf(7)) {
        val (n, c) = PushCrypto.encrypt(key, """{"jobs":[${ids.joinToString(",") { """{"id":$it,"to":"+923001112233","body":"Holiday tomorrow"}""" }}],"exp":$exp}""")
        WakeUp(store, pushed, { clock }, start = { did += "start"; androidStarts }, sendKept = { did += "send kept" }, checkIn = { did += "check in" }).received(type, n, c, high = true)
    }

    private fun notSent() = store.log.all().filter { it.what == WakeUp.NOT_SENT }.map { it.detail }

    @Test fun sms_that_can_be_opened_are_kept_and_nothing_is_logged_as_not_sent() {
        wakeUp(store.pushKey!!)
        assertEquals(listOf(7L), pushed.all().map { it.id })
        assertEquals(listOf("start"), did)
        assertEquals(emptyList<String>(), notSent())
    }

    @Test fun a_key_that_cannot_be_read_is_logged() {
        val key = store.pushKey!!
        keystoreWorks = false
        wakeUp(key)
        assertEquals(listOf("from a wake-up: this phone cannot read its key right now"), notSent())
        assertEquals("it asks the school instead", listOf("start"), did)
    }

    @Test fun a_wrong_key_is_logged() {
        store.pushKey
        wakeUp(PushCrypto.newKey())
        assertEquals(listOf("from a wake-up: locked with another key than this phone has, or damaged on the way"), notSent())
    }

    @Test fun too_late_is_logged_with_this_phones_clock() {
        wakeUp(store.pushKey!!, exp = clock / 1000 - 600)
        val line = notSent().single()
        assertTrue(line, line.startsWith("from a wake-up: too late: they had to go before ") && line.contains("this phone's clock says " + GatewayText.time(clock)))
        assertTrue(pushed.all().isEmpty())
    }

    @Test fun android_refusing_to_start_is_logged_and_the_sms_go_in_the_background() {
        androidStarts = false
        wakeUp(store.pushKey!!, ids = longArrayOf(7, 8))
        assertEquals(listOf("2 from a wake-up: Android refused to start sending; trying in the background"), notSent())
        assertEquals(listOf("start", "send kept"), did)
    }

    @Test fun a_wake_up_whose_sms_were_collected_already_only_asks_the_school() {
        answer = listOf(7)
        held.finished(collect())
        wakeUp(store.pushKey!!)
        assertEquals(emptyList<String>(), notSent())
        assertTrue(pushed.all().isEmpty())
        assertEquals(listOf("start"), did)
    }

    @Test fun the_log_and_the_website_line_never_hold_a_message_and_stay_short() {
        val key = store.pushKey!!
        wakeUp(key, exp = 1)
        wakeUp(PushCrypto.newKey())
        androidStarts = false
        wakeUp(key)
        val log = store.log.all().joinToString { it.what + it.detail }
        assertFalse(log.contains("Holiday") || log.contains("3001112233"))
        assertEquals(3, notSent().size)
        assertTrue("the website takes 160 letters", GatewayText.lastWake(store.lastWakeAt, store.lastWakeResult)!!.length <= 160)
    }
}
