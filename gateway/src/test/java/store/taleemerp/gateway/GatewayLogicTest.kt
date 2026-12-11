package store.taleemerp.gateway

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class GatewayLogicTest {
    private lateinit var server: MockWebServer

    @Before fun setUp() { server = MockWebServer().apply { start() } }

    @After fun tearDown() { server.shutdown() }

    @Test fun school_address_is_understood_however_it_is_typed() {
        assertEquals("al-noor", GatewayText.schoolSlug("al-noor"))
        assertEquals("al-noor", GatewayText.schoolSlug("  Al-Noor "))
        assertEquals("al-noor", GatewayText.schoolSlug("https://taleemerp.store/s/al-noor/"))
        assertEquals("al-noor", GatewayText.schoolSlug("taleemerp.store/s/al-noor?x=1"))
        assertEquals("al-noor", GatewayText.schoolSlug("al-noor.taleemerp.store"))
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
        val r = api.pair(PairRequest("al-noor", "123456", DeviceInfo("Samsung", "A12", "11", "1.0"), listOf(SimInfo(0, "Jazz"), SimInfo(1, "Zong"))))
        assertEquals("gw_abc", r.token)
        val sent = server.takeRequest()
        assertEquals("/api/v1/gateway/pair", sent.path)
        val body = sent.body.readUtf8()
        assertTrue(body.contains("\"code\":\"123456\"") && body.contains("\"carrier\":\"Zong\"") && body.contains("\"app_version\":\"1.0\""))

        server.enqueue(MockResponse().setBody("""{"jobs":[{"id":9,"to":"+923001112233","body":"Ahmed was absent today.","segments":1,"sim_slot":1}],"school":"Al-Noor","paused":false,"active":true,"daily_limit":200,"sent_today":3,"waiting":1,"sim_slot":1,"poll_seconds":5}"""))
        val j = api.jobs("gw_abc", 10)
        assertEquals(1, j.jobs.single().simSlot)
        assertEquals(5, j.state.pollSeconds)
        assertEquals("Bearer gw_abc", server.takeRequest().getHeader("Authorization"))

        server.enqueue(MockResponse().setBody("{}"))
        api.report("gw_abc", listOf(SmsResult(9, "sent"), SmsResult(8, "failed", "No balance")))
        assertTrue(server.takeRequest().body.readUtf8().contains("\"status\":\"failed\""))
    }

    @Test fun wrong_code_and_removed_phone_are_explained() = runBlocking {
        val api = GatewayApi(server.url("/").toString())
        server.enqueue(MockResponse().setResponseCode(422).setBody("""{"message":"This code is wrong or has expired."}"""))
        try {
            api.pair(PairRequest("al-noor", "000000", DeviceInfo("a", "b", "c", "d"), emptyList()))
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
}
