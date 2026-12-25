package store.taleemerp.gateway

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A4: Android's own SMS limit (about 30 parts in 30 minutes), and a key that cannot be read for a day. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class SmsPaceTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private var clock = 1_800_000_000_000L
    private val minute = 60_000L
    private val hour = 60 * minute

    private fun pace() = SmsPace(context.getSharedPreferences(SmsPace.PREFS, Context.MODE_PRIVATE)) { clock }

    private val limitHit = listOf(5) // SmsManager.RESULT_ERROR_LIMIT_EXCEEDED

    @Before fun clean() = listOf("gateway", "gateway_delivery", SmsPace.PREFS).forEach { context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }

    @After fun keystore() { GatewayStore.cipherFor = ::GatewayCipher }

    private fun sms(ids: Iterable<Int>) = ids.map { SmsJob(it.toLong(), "+923001112233", "x", segments = 1) }

    @Test fun a_hundred_long_urdu_sms_never_pass_the_limit_and_none_fails() = runBlocking {
        val android = mutableListOf<Long>() // one entry per part, as Android counts
        val waiting = sms(1..100).toMutableList()
        val sent = mutableListOf<Long>()
        val parts = 3
        var asked = 0
        val started = clock
        while (waiting.isNotEmpty() && clock - started < 24 * hour) {
            // A new SmsPace each time: the count survives a restart of the app.
            val results = SmsBatch(DeliveryLedger(context), pace(), { parts }, 0) { job ->
                clock += 3_000
                android.removeAll { it <= clock - 30 * minute }
                if (android.size + parts > 30) {
                    asked++
                    SmsOutcome.of(job.id, limitHit)
                } else {
                    repeat(parts) { android += clock }
                    SmsResult(job.id, "sent")
                }
            }.run(waiting.take(10))
            assertFalse(results.any { it.status == "failed" })
            results.filter { it.status == "sent" }.forEach { r -> sent += r.id; waiting.removeAll { it.id == r.id } }
            clock += minute
        }
        assertEquals("Android never had to ask", 0, asked)
        assertEquals((1L..100L).toList(), sent)
        assertTrue("and not slower than needed: ${(clock - started) / minute} minutes", clock - started < 6 * hour + 30 * minute)
    }

    @Test fun what_does_not_fit_is_not_tried_and_the_website_hears_for_how_long() = runBlocking {
        val server = MockWebServer().apply { start(); repeat(2) { enqueue(MockResponse().setBody("{}")) } }
        val api = GatewayApi(server.url("/").toString())
        val ledger = DeliveryLedger(context)
        val results = SmsBatch(ledger, pace(), { 10 }, 0) { SmsResult(it.id, "sent") }.run(sms(1..4))
        assertEquals(listOf("sent", "sent", "not_tried", "not_tried"), results.map { it.status })
        clock += 10 * minute
        ledger.queue(results)
        ledger.flush(api, "gw_key", pace())
        val report = server.takeRequest().body.readUtf8()
        assertTrue(report, report.contains("\"wait_seconds\":1200"))
        api.jobs("gw_key", 10, pace().free())
        assertTrue(server.takeRequest().body.readUtf8().contains("\"parts\":0"))
        clock += 20 * minute
        assertEquals(28, pace().free())
        server.shutdown()
    }

    @Test fun androids_limit_waits_30_minutes() = runBlocking {
        val results = SmsBatch(DeliveryLedger(context), pace(), { 1 }, 0) { SmsOutcome.of(it.id, limitHit) }.run(sms(1..3))
        assertEquals(listOf("retry", "not_tried", "not_tried"), results.map { it.status })
        assertEquals("limit", results.first().reason)
        assertPausedFor30Minutes()
    }

    private fun assertPausedFor30Minutes() {
        assertEquals(0, pace().free())
        clock += 29 * minute
        assertEquals("29 minutes", 0, pace().free())
        clock += 2 * minute
        assertEquals("31 minutes", 28, pace().free())
    }

    /**
     * Above its limit Android asks on the screen and holds the SMS. The app gets no answer: "unconfirmed",
     * not "limit". So an SMS without an answer after many parts is treated as the limit.
     */
    private fun unconfirmedAfter(partsSent: Int) = runBlocking {
        repeat(partsSent) { assertTrue(pace().take(1)) }
        clock += 5 * minute
        SmsBatch(DeliveryLedger(context), pace(), { 3 }, 0) { SmsOutcome.of(it.id, null) }.run(sms(1..2))
    }

    @Test fun unconfirmed_after_20_parts_pauses_like_the_limit_and_the_website_hears_it() = runBlocking {
        val results = unconfirmedAfter(20)
        assertEquals(listOf("unconfirmed", null), results.map { it.reason })
        assertEquals(listOf("retry", "not_tried"), results.map { it.status })
        val server = MockWebServer().apply { start(); enqueue(MockResponse().setBody("{}")) }
        val ledger = DeliveryLedger(context).apply { queue(results) }
        ledger.flush(GatewayApi(server.url("/").toString()), "gw_key", pace())
        val report = server.takeRequest().body.readUtf8()
        server.shutdown()
        assertTrue(report, report.contains("\"wait_seconds\":1800"))
        assertPausedFor30Minutes()
    }

    /** The SMS itself does not count towards the 20: they were sent before it. */
    @Test fun unconfirmed_after_19_parts_does_not_pause() {
        unconfirmedAfter(19)
        assertEquals(28 - 19 - 3, pace().free())
    }

    @Test fun parts_older_than_30_minutes_do_not_make_unconfirmed_a_limit() {
        repeat(20) { assertTrue(pace().take(1)) }
        clock += 26 * minute
        unconfirmedAfter(0) // 31 minutes after them
        assertEquals(28 - 3, pace().free())
    }

    @Test fun a_clock_that_goes_back_does_not_block_the_phone_for_long() {
        repeat(28) { assertTrue(pace().take(1)) }
        assertFalse(pace().take(1))
        clock -= 24 * hour
        assertFalse("still counted", pace().take(1))
        clock += 31 * minute
        assertTrue(pace().take(1))
    }

    /** A test version let people choose 60 or 100. */
    @Test fun a_higher_speed_saved_before_is_ignored() {
        context.getSharedPreferences(SmsPace.PREFS, Context.MODE_PRIVATE).edit().putInt("parts", 60).commit()
        assertEquals(28, pace().free())
        repeat(28) { assertTrue(pace().take(1)) }
        assertFalse(pace().take(1))
        assertEquals("the website hears 28 too", 28, PhoneInfo(context).heartbeat().smsPace)
    }

    @Test fun the_phone_says_sending_slowly_and_when_it_is_done() {
        val s = GatewayState("Al-Noor", waiting = 142, sentToday = 56, dailyLimit = 500, paced = true, doneAbout = "11:40 AM")
        assertEquals("Sending slowly: 142 waiting, done at about 11:40 AM · 56 of 500 sent today", GatewayText.summary(s, 0))
        assertEquals("Sending… 142 waiting · 56 of 500 sent today", GatewayText.summary(s.copy(paced = false), 0))
    }

    /* ------------------------------------------------------------ the key */

    private class BadKeystore : KeyCipher {
        var bad = false
        override fun encrypt(plain: String) = if (bad) null else "f:$plain"
        override fun decrypt(stored: String) = if (bad) null else stored.removePrefix("f:")
        override fun reset() { bad = false }
    }

    @Test fun a_key_unreadable_for_a_day_says_disconnect_and_connect_again() {
        val keystore = BadKeystore()
        GatewayStore.cipherFor = { keystore }
        val store = GatewayStore(context)
        store.save(GatewayStore.Pairing("gw_old", "al-noor", "Al-Noor", "School phone"))
        keystore.bad = true
        val shown = { shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications.map { it.extras.getCharSequence("android.text").toString() } }
        var text = ""
        repeat(24) { text = GatewayNotes.keyUnreadable(context, store, clock); clock += hour }
        assertTrue("23 hours: $text", text.contains("restart the phone") && !text.contains("Disconnect"))
        text = GatewayNotes.keyUnreadable(context, store, clock)
        assertTrue("24 hours: $text", text.contains("Disconnect from school") && text.contains("connect it again"))
        assertEquals("one notification, the new one", listOf(text), shown())
        assertTrue("still connected until the person decides", store.paired)

        // And that advice works: the bad key is replaced when the phone is connected again.
        store.clear()
        assertTrue(store.save(GatewayStore.Pairing("gw_new", "al-noor", "Al-Noor", "School phone")))
        assertEquals("gw_new", store.pairing()?.token)
        assertEquals(0L, store.unreadableMs)
    }
}
