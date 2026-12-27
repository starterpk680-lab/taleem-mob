package store.taleemerp.gateway

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class GatewayLogicTest {
    private lateinit var server: MockWebServer

    @Before fun setUp() { server = MockWebServer().apply { start() } }

    @After fun tearDown() { server.shutdown() }

    @Test fun code_is_read_from_the_qr_link_or_typed_text() {
        assertEquals("90148174", GatewayText.codeFrom("https://taleemerp.net/sms-pair?c=90148174"))
        assertEquals("90148174", GatewayText.codeFrom("https://taleemerp.net/sms-pair?x=1&c=90148174"))
        assertEquals("90148174", GatewayText.codeFrom("9014 8174"))
        assertEquals("90148174", GatewayText.codeFrom(" 9014-8174 "))
        assertNull(GatewayText.codeFrom("https://example.com/menu"))
        assertNull(GatewayText.codeFrom("123456")) // old 6-digit codes are not used any more
        assertNull(GatewayText.codeFrom("https://taleemerp.net/sms-pair?c=901481745"))
    }

    @Test fun android_results_become_plain_reasons() {
        assertEquals("sent", SmsOutcome.of(1, listOf(-1, -1)).status)
        assertEquals("retry", SmsOutcome.of(1, listOf(-1, 4)).status) // no signal: try later
        assertEquals("retry", SmsOutcome.of(1, listOf(2)).status) // airplane mode
        assertEquals("retry", SmsOutcome.of(1, null).status) // no answer from Android
        val f = SmsOutcome.of(1, listOf(1))
        assertEquals("failed", f.status)
        assertTrue(f.error!!.contains("balance"))
    }

    @Test fun wake_up_results_read_plainly_and_update_once_reported() {
        assertEquals("Answered in 3 s, nothing waiting.", GatewayText.answered(3, sending = 0, waiting = 0))
        // The website counts only what still waits after it handed out these.
        assertEquals("Answered in 1 s, sending 1 SMS.", GatewayText.answered(1, sending = 1, waiting = 0))
        assertEquals("Answered in 1 s, sending 10 SMS, 4 more waiting.", GatewayText.answered(1, sending = 10, waiting = 4))
        assertEquals("nothing may go now", "Answered in 1 s, 4 SMS waiting.", GatewayText.answered(1, sending = 0, waiting = 4))
        val pending = GatewayText.pushedResult(2, 2, reported = false)
        assertEquals("Sent 2 of 2 SMS from the wake-up. Results are reported when the internet works.", pending)
        // Once the outbox reaches the website, the same line says so.
        assertEquals("Sent 2 of 2 SMS from the wake-up and reported them.", GatewayText.markReported(pending))
        assertEquals(GatewayText.pushedResult(1, 1, reported = true), GatewayText.markReported(GatewayText.pushedResult(1, 1, reported = true)))
        // Other lines are left as they are.
        assertEquals("Answered in 3 s, nothing waiting.", GatewayText.markReported("Answered in 3 s, nothing waiting."))
    }

    @Test fun website_state_explains_why_nothing_is_sent() {
        assertTrue(GatewayText.stateProblem(GatewayState(paused = true))!!.contains("Paused"))
        assertTrue(GatewayText.stateProblem(GatewayState(active = false))!!.contains("switched off"))
        assertTrue(GatewayText.stateProblem(GatewayState(dailyLimit = 50, sentToday = 50))!!.contains("limit of 50"))
        assertNull(GatewayText.stateProblem(GatewayState(waiting = 3)))
        assertEquals("Sending… 3 waiting · 10 of 200 sent today", GatewayText.summary(GatewayState(waiting = 3, sentToday = 10), 0))
    }

    @Test fun pairing_and_collecting_talk_to_the_school_correctly() = runBlocking {
        val api = GatewayApi(server.url("/").toString())
        server.enqueue(MockResponse().setResponseCode(201).setBody("""{"token":"gw_abc","phone":{"id":4,"name":"Samsung A12"},"school":{"name":"Al-Noor","slug":"al-noor"},"poll_seconds":30}"""))
        val r = api.pair(PairRequest("90148174", DeviceInfo("Samsung", "A12", "11", "1.0"), listOf(SimInfo(0, "Jazz"), SimInfo(1, "Zong"))))
        assertEquals("gw_abc", r.token)
        val sent = server.takeRequest()
        assertEquals("/api/v1/gateway/pair", sent.path)
        val body = sent.body.readUtf8()
        assertTrue(body.contains("\"code\":\"90148174\"") && body.contains("\"carrier\":\"Zong\"") && body.contains("\"app_version\":\"1.0\""))
        assertFalse(body.contains("school")) // the code alone finds the school

        server.enqueue(MockResponse().setBody("""{"jobs":[{"id":9,"to":"+923001112233","body":"Ahmed was absent today.","segments":1,"sim_slot":1}],"school":"Al-Noor","paused":false,"active":true,"daily_limit":200,"sent_today":3,"waiting":1,"sim_slot":1,"poll_seconds":5}"""))
        val j = api.jobs("gw_abc", 10)
        assertEquals(1, j.jobs.single().simSlot)
        assertEquals(5, j.state.pollSeconds)
        assertEquals("Bearer gw_abc", server.takeRequest().getHeader("Authorization"))

        server.enqueue(MockResponse().setBody("{}"))
        api.report("gw_abc", listOf(SmsResult(9, "sent"), SmsResult(8, "failed", "No balance")))
        assertTrue(server.takeRequest().body.readUtf8().contains("\"status\":\"failed\""))
    }

    @Test fun heartbeat_tells_the_website_when_sms_is_off() = runBlocking {
        val api = GatewayApi(server.url("/").toString())
        server.enqueue(MockResponse().setBody("{}"))
        api.heartbeat("gw_abc", Heartbeat(50, false, "wifi", emptyList(), "1.1", smsAllowed = false))
        assertTrue(server.takeRequest().body.readUtf8().contains("\"sms_allowed\":false"))
    }

    @Test fun wrong_code_and_removed_phone_are_explained() = runBlocking {
        val api = GatewayApi(server.url("/").toString())
        server.enqueue(MockResponse().setResponseCode(422).setBody("""{"message":"This code is wrong or has expired."}"""))
        try {
            api.pair(PairRequest("00000000", DeviceInfo("a", "b", "c", "d"), emptyList()))
            fail()
        } catch (e: GatewayError.Refused) {
            assertTrue(e.message!!.contains("expired"))
        }
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"Unknown phone."}"""))
        try {
            api.jobs("gw_old", 10)
            fail()
        } catch (e: GatewayError) {
            assertTrue(e is GatewayError.Disconnected)
        }
    }

    @Test fun last_wake_up_is_shown_in_plain_words() {
        assertNull(GatewayText.lastWake(0L, ""))
        val pk = java.util.TimeZone.getTimeZone("Asia/Karachi")
        // 18 Dec 2026, 22:17 in Pakistan = 17:17 UTC.
        val at = java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC")).apply { clear(); set(2026, 11, 18, 17, 17) }.timeInMillis
        assertEquals("18 Dec, 10:17 PM · Answered in 3 s, nothing waiting.", GatewayText.lastWake(at, "Answered in 3 s, nothing waiting.", pk))
        assertEquals("18 Dec, 10:17 PM", GatewayText.lastWake(at, "", pk))
    }

    @Test fun night_hours_are_explained_in_the_notice() {
        val night = GatewayState(waiting = 3, sentToday = 10, dailyLimit = 200, quietUntil = "7:00 AM")
        assertEquals("Night hours: 3 SMS wait until 7:00 AM · 10 of 200 sent today", GatewayText.summary(night, 0))
        assertEquals("Night hours until 7:00 AM · 10 of 200 sent today", GatewayText.summary(night.copy(waiting = 0), 0))
        assertEquals("Ready · 10 of 200 sent today", GatewayText.summary(night.copy(waiting = 0, quietUntil = null), 0))
    }
}
