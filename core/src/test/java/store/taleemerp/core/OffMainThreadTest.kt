package store.taleemerp.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.data.PortalRepository
import store.taleemerp.core.data.SnapshotStore
import store.taleemerp.core.network.ApiClient
import store.taleemerp.core.network.SaveResult
import store.taleemerp.core.util.Formats
import java.nio.file.Files
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** The thread that draws the screen must never wait for the internet, the storage or JSON. */
class OffMainThreadTest {
    private val server = MockWebServer().apply { start() }
    private val dir = Files.createTempDirectory("snap").toFile()

    /** One thread standing in for Android's main thread. */
    private val main = Executors.newSingleThreadExecutor { Thread(it, "pretend-main") }.asCoroutineDispatcher()

    @After fun tearDown() { server.shutdown(); main.close(); dir.deleteRecursively() }

    /** Reports the thread it was read on. */
    private object ThreadName : KSerializer<String> {
        override val descriptor = PrimitiveSerialDescriptor("ThreadName", PrimitiveKind.STRING)
        override fun deserialize(decoder: Decoder): String { decoder.decodeString(); return Thread.currentThread().name }
        override fun serialize(encoder: Encoder, value: String) = encoder.encodeString(value)
    }

    /** The answer starts at once but its end takes over a second (2G). The screen keeps drawing meanwhile. */
    @Test fun a_slow_answer_does_not_freeze_the_screen() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"message":"${"x".repeat(1200)}"}""").throttleBody(100, 100, TimeUnit.MILLISECONDS))
        val writer = ApiWriter(OkHttpClient(), server.url("/").toString())
        var frames = 0
        val result = CoroutineScope(main).async {
            val answer = async { writer.json("GET", "api/v1/admin/fees/payments", null, SaveResult.serializer()) }
            while (!answer.isCompleted) { delay(16); frames++ }
            answer.await()
        }.await()
        assertEquals(1200, result.getOrThrow().message!!.length)
        assertTrue("only $frames frames could be drawn while waiting", frames > 25)
    }

    @Test fun saved_copies_and_answers_are_parsed_in_the_background() = runBlocking {
        val repo = PortalRepository(ApiClient.raw(server.url("/").toString(), OkHttpClient()), SnapshotStore(dir)) { "school:1" }
        repeat(2) { server.enqueue(MockResponse().setBody("\"hello\"")) }
        val seen = CoroutineScope(main).async { repo.load("x", ThreadName).toList() + repo.load("x", ThreadName).toList() }.await().mapNotNull { it.data }
        assertEquals("two answers and one saved copy", 3, seen.size)
        seen.forEach { assertNotEquals("pretend-main", it.substringBefore(" @")) }
    }

    /** The formatters are kept and used again, so they must stay right when several threads use them at once. */
    @Test fun money_and_dates_are_right_from_many_threads() {
        val pool = Executors.newFixedThreadPool(8)
        val jobs = (0 until 400).map { i ->
            pool.submit(Callable {
                val day = i % 28 + 1
                assertEquals("$day Dec 2026", Formats.date("2026-12-%02d".format(day)))
                assertEquals("Rs\u00A01,250.5", Formats.money(1250.5))
                assertEquals("Rs\u00A048,500", Formats.money(48500.0))
                assertEquals(1_796_896_800_000L, Formats.isoMillis("2026-12-10T10:00:00+00:00"))
                assertEquals("December 2026", Formats.month("2026-12"))
            })
        }
        jobs.forEach { it.get(20, TimeUnit.SECONDS) }
        pool.shutdown()
    }
}
