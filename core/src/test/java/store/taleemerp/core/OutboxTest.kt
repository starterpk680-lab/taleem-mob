package store.taleemerp.core

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.data.OfflineSaver
import store.taleemerp.core.data.Outbox
import store.taleemerp.core.data.OutboxRequest
import store.taleemerp.core.data.OutboxSender
import store.taleemerp.core.data.SaveOutcome
import store.taleemerp.core.network.ApiError
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

class OutboxTest {
    private lateinit var server: MockWebServer
    private lateinit var tmp: File

    @Before fun setUp() {
        server = MockWebServer().apply { start() }
        tmp = Files.createTempDirectory("outbox").toFile()
    }

    @After fun tearDown() {
        server.shutdown()
        tmp.deleteRecursively()
    }

    private val client = OkHttpClient.Builder().callTimeout(5, TimeUnit.SECONDS).build()
    private fun sender(outbox: Outbox, tokens: Map<String, String> = mapOf("alnoor:7" to "tok-7", "city:9" to "tok-9")) =
        OutboxSender(outbox, client, server.url("/").toString()) { tokens[it] }

    private val attendance = OutboxRequest("POST", "api/v1/teacher/attendance/3", json = """{"date":"2026-12-11","marks":{"5":{"status":"present"}}}""")

    @Test fun kept_items_survive_a_restart() = runBlocking {
        val a = Outbox(tmp)
        a.add("alnoor:7", 2, "attendance", "Attendance · 3 A", attendance, "k1")
        val b = Outbox(tmp).apply { load() }
        assertEquals(1, b.items.value.size)
        assertEquals("k1", b.items.value[0].key)
        assertEquals(2L, b.items.value[0].branchId)
    }

    @Test fun same_save_tapped_twice_is_kept_once() = runBlocking {
        val o = Outbox(tmp)
        o.add("alnoor:7", null, "attendance", "A", attendance, "k1")
        o.add("alnoor:7", null, "attendance", "A", attendance, "k1")
        assertEquals(1, o.items.value.size)
    }

    @Test fun sends_with_each_accounts_own_sign_in_and_the_same_key() = runBlocking {
        val o = Outbox(tmp)
        o.add("alnoor:7", 2, "attendance", "A", attendance, "k1")
        o.add("city:9", null, "notice", "N", OutboxRequest("POST", "api/v1/admin/notices", json = "{}"), "k2")
        server.enqueue(MockResponse().setBody("""{"message":"ok"}"""))
        server.enqueue(MockResponse().setBody("""{"message":"ok"}"""))
        val r = sender(o).flush()
        assertEquals(2, r.sent.size)
        assertTrue(o.items.value.isEmpty())
        val first = server.takeRequest()
        assertEquals("Bearer tok-7", first.getHeader("Authorization"))
        assertEquals("k1", first.getHeader("Idempotency-Key"))
        assertEquals("2", first.getHeader("X-Branch-Id"))
        assertEquals("/api/v1/teacher/attendance/3", first.path)
        assertTrue(first.body.readUtf8().contains("present"))
        val second = server.takeRequest()
        assertEquals("Bearer tok-9", second.getHeader("Authorization"))
        assertEquals(null, second.getHeader("X-Branch-Id"))
    }

    @Test fun files_are_copied_and_sent_as_multipart() = runBlocking {
        val photo = File(tmp, "p.jpg").apply { writeBytes(ByteArray(64) { 1 }) }
        val o = Outbox(File(tmp, "box"))
        o.add("alnoor:7", null, "diary", "D", OutboxRequest("POST", "api/v1/teacher/diary", fields = mapOf("body" to "Read page 4"), files = listOf(ApiWriter.Upload(photo, "p.jpg", "image/jpeg"))), "k3")
        photo.delete() // the original may be cleaned up; the outbox has its own copy
        server.enqueue(MockResponse().setBody("{}"))
        assertEquals(1, sender(o).flush().sent.size)
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body.contains("Read page 4"))
        assertTrue(body.contains("filename=\"p.jpg\""))
        assertTrue(File(tmp, "box").listFiles { f -> f.isDirectory }.orEmpty().isEmpty()) // copies removed once sent
    }

    @Test fun no_signal_keeps_everything_for_later() = runBlocking {
        val o = Outbox(tmp)
        o.add("alnoor:7", null, "attendance", "A", attendance, "k1")
        o.add("alnoor:7", null, "attendance", "B", attendance, "k2")
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        val r = sender(o).flush()
        assertTrue(r.offline)
        assertEquals(2, r.stillWaiting)
        assertEquals(1, server.requestCount) // stops at the first failure
        assertEquals(1, o.items.value[0].attempts)
    }

    @Test fun a_refusal_is_kept_with_the_schools_message_and_not_retried() = runBlocking {
        val o = Outbox(tmp)
        o.add("alnoor:7", null, "attendance", "A", attendance, "k1")
        o.add("alnoor:7", null, "notice", "N", OutboxRequest("POST", "api/v1/admin/notices", json = "{}"), "k2")
        server.enqueue(MockResponse().setResponseCode(422).setBody("""{"message":"Attendance for this day is locked."}"""))
        server.enqueue(MockResponse().setBody("{}"))
        val r = sender(o).flush()
        assertEquals(1, r.refused.size)
        assertEquals(1, r.sent.size)
        val left = o.items.value.single()
        assertTrue(left.refused)
        assertTrue(left.lastError!!.contains("locked"))
        assertEquals(0, sender(o).flush().sent.size)
        assertEquals(2, server.requestCount)
    }

    @Test fun signed_out_account_is_not_sent() = runBlocking {
        val o = Outbox(tmp)
        o.add("gone:1", null, "attendance", "A", attendance, "k1")
        val r = sender(o).flush()
        assertEquals(0, server.requestCount)
        assertTrue(r.refused.single().key == "k1")
        o.clear("gone:1")
        assertTrue(o.items.value.isEmpty())
    }

    @Test fun saver_queues_only_on_no_signal() = runBlocking {
        val o = Outbox(tmp)
        var kicks = 0
        val saver = OfflineSaver(o, { "alnoor:7" to 2L }) { kicks++ }
        val ok = saver.save("attendance", "A", attendance, "k1") { Result.success("done") }
        assertEquals(SaveOutcome.Sent("done"), ok)
        val bad = saver.save("attendance", "A", attendance, "k2") { Result.failure<String>(ApiError.Validation("Choose the class.", emptyMap())) }
        assertTrue(bad is SaveOutcome.Failed)
        assertTrue(o.items.value.isEmpty())
        val off = saver.save("attendance", "A", attendance, "k3") { Result.failure<String>(ApiError.Offline()) }
        assertEquals(SaveOutcome.Queued, off)
        assertEquals(1, o.items.value.size)
        assertEquals(1, kicks)
    }
}
