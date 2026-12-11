package store.taleemerp.core

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import store.taleemerp.core.data.DraftFile
import store.taleemerp.core.data.SubmissionDraft
import store.taleemerp.core.data.SubmissionDrafts
import store.taleemerp.core.data.SubmissionUploader
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.HomeworkItem
import store.taleemerp.core.network.Submission
import store.taleemerp.core.util.HandInRules
import store.taleemerp.core.util.ImageShrinker
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

class HandInTest {
    private lateinit var server: MockWebServer
    private lateinit var tmp: File

    @Before fun setUp() {
        server = MockWebServer().apply { start() }
        tmp = Files.createTempDirectory("handin").toFile()
    }

    @After fun tearDown() {
        server.shutdown()
        tmp.deleteRecursively()
    }

    private val photo = DraftFile("/x/p.jpg", "p.jpg", "image/jpeg", 10)
    private val pdf = DraftFile("/x/d.pdf", "d.pdf", "application/pdf", 10)

    @Test fun rules_match_the_server() {
        assertNotNull(HandInRules.problem("none", "hi", emptyList()))
        assertNotNull(HandInRules.problem("text", "  ", listOf(photo)))
        assertNull(HandInRules.problem("text", "answer", emptyList()))
        assertNotNull(HandInRules.problem("photo", "text only", emptyList()))
        assertNotNull(HandInRules.problem("photo", "", listOf(pdf)))
        assertNull(HandInRules.problem("photo", "", listOf(photo)))
        assertNull(HandInRules.problem("document", "", listOf(pdf)))
        assertNotNull(HandInRules.problem("any", "", emptyList()))
        assertNull(HandInRules.problem("any", "", listOf(pdf)))
        assertNotNull(HandInRules.problem("any", "x", List(6) { photo }))
    }

    @Test fun who_can_hand_in() {
        val h = HomeworkItem(1, "t", null, null, "2026-12-10", "2026-12-11", submissionType = "any")
        assertTrue(h.canHandIn)
        assertFalse(h.copy(submissionType = "none").canHandIn)
        assertTrue(h.copy(submission = Submission(1, "returned")).canHandIn)
        assertFalse(h.copy(submission = Submission(1, "completed")).canHandIn)
        assertTrue(h.copy(submission = Submission(1, "submitted")).canHandIn)
        assertFalse(h.copy(allowResubmit = false, submission = Submission(1, "submitted")).canHandIn)
    }

    @Test fun photo_size_math() {
        assertEquals(2, ImageShrinker.sampleSize(4000, 3000, 1600))
        assertEquals(1, ImageShrinker.sampleSize(1600, 1200, 1600))
        assertEquals(4, ImageShrinker.sampleSize(8000, 6000, 1600))
        assertEquals(1600 to 1200, ImageShrinker.target(2000, 1500, 1600))
        assertEquals(900 to 1600, ImageShrinker.target(1800, 3200, 1600))
        // Default: a 12 MP camera photo keeps 2400 px so a full page stays readable;
        // a phone screenshot (1080×2400) is not shrunk at all.
        assertEquals(1, ImageShrinker.sampleSize(4000, 3000))
        assertEquals(2400 to 1800, ImageShrinker.target(4000, 3000))
        assertEquals(1080 to 2400, ImageShrinker.target(1080, 2400))
        assertEquals(800 to 600, ImageShrinker.target(800, 600))
    }

    @Test fun drafts_survive_and_list_pending() = runBlocking {
        val store = SubmissionDrafts(tmp)
        val f = store.copyIn("acct", 5, 21, "pdf-bytes".byteInputStream(), "a.pdf", "application/pdf", "pdf")
        store.write("acct", SubmissionDraft(5, 21, body = "hello", files = listOf(f)))
        val back = store.read("acct", 5, 21)!!
        assertEquals("hello", back.body)
        assertEquals(1, back.files.size)
        assertEquals(setOf(21L), store.pending("acct", 5))
        assertEquals(emptySet<Long>(), store.pending("acct", 6))
        File(f.path).delete()
        assertEquals(0, store.read("acct", 5, 21)!!.files.size) // missing files are dropped
        store.delete("acct", 5, 21)
        assertNull(store.read("acct", 5, 21))
    }

    @Test fun too_big_files_are_refused() = runBlocking {
        val store = SubmissionDrafts(tmp)
        val big = java.io.ByteArrayInputStream(ByteArray((SubmissionDrafts.MAX_BYTES + 1).toInt()))
        val r = runCatching { store.copyIn("acct", 5, 21, big, "big.pdf", "application/pdf", "pdf") }
        assertTrue(r.isFailure)
    }

    private val ok = """{"submission":{"id":3,"status":"submitted","body":"hi","attachments":[],"version":1}}"""

    @Test fun upload_sends_multipart_with_key_and_progress() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(201).setBody(ok))
        val file = File(tmp, "p.jpg").apply { writeBytes(ByteArray(50_000)) }
        val draft = SubmissionDraft(5, 21, key = "key-12345678", body = "hi", files = listOf(DraftFile(file.path, "p.jpg", "image/jpeg", file.length())))
        val progress = mutableListOf<Float>()
        val r = SubmissionUploader(OkHttpClient(), server.url("/").toString(), emptyList()).send(draft) { progress += it }
        assertEquals("submitted", r.getOrThrow().status)
        val req = server.takeRequest()
        assertEquals("/api/v1/portal/children/5/homework/21/submission", req.path)
        assertEquals("key-12345678", req.getHeader("Idempotency-Key"))
        val body = req.body.readUtf8()
        assertTrue(body.contains("name=\"files[]\"; filename=\"p.jpg\""))
        assertTrue(body.contains("name=\"body\""))
        assertTrue(progress.any { it in 0.1f..0.99f })
        assertEquals(1f, progress.last())
    }

    @Test fun dropped_connection_is_retried_with_the_same_key() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setResponseCode(201).setBody(ok))
        // Same settings as the app's client (stale connections are re-dialled by OkHttp itself).
        val client = OkHttpClient.Builder().readTimeout(2, TimeUnit.SECONDS).build()
        val r = SubmissionUploader(client, server.url("/").toString(), listOf(1, 1)).send(SubmissionDraft(5, 21, key = "same-key-1", body = "hi"))
        assertTrue("failed: ${r.exceptionOrNull()} after ${server.requestCount} requests", r.isSuccess)
        assertEquals(3, server.requestCount)
        repeat(3) { assertEquals("same-key-1", server.takeRequest().getHeader("Idempotency-Key")) }
    }

    @Test fun mistakes_are_not_retried() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(422).setBody("""{"message":"x","errors":{"files":["Please add at least one photo of the work."]}}"""))
        val r = SubmissionUploader(OkHttpClient(), server.url("/").toString(), listOf(1, 1)).send(SubmissionDraft(5, 21, body = "hi"))
        val e = r.exceptionOrNull()
        assertTrue(e is ApiError.Validation)
        assertEquals("Please add at least one photo of the work.", e!!.message)
        assertEquals(1, server.requestCount)
    }
}
