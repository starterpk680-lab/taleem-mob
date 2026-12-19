package store.taleemerp.gateway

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
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class DeliveryLedgerTest {
    private lateinit var server: MockWebServer
    private var clock = 1_000_000_000_000L
    private val prefs get() = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("ledger_test", Context.MODE_PRIVATE)

    @Before fun setUp() {
        server = MockWebServer().apply { start() }
        prefs.edit().clear().commit()
    }

    @After fun tearDown() { server.shutdown() }

    private fun ledger() = DeliveryLedger(prefs) { clock }

    @Test fun an_sms_already_sent_is_never_sent_again_and_is_forgotten_after_a_week() {
        val l = ledger()
        assertFalse(l.alreadySent(41))
        l.markSent(41)
        assertTrue(ledger().alreadySent(41)) // kept across restarts (new instance, same storage)
        clock += 8L * 24 * 60 * 60 * 1000
        l.markSent(42) // writing prunes entries older than 7 days
        assertFalse(l.alreadySent(41))
        assertTrue(l.alreadySent(42))
    }

    @Test fun reports_wait_in_the_outbox_until_the_website_confirms_them() = runBlocking {
        val l = ledger()
        val api = GatewayApi(server.url("/").toString())
        l.queue(listOf(SmsResult(1, "sent"), SmsResult(2, "failed", "No balance")))
        l.queue(listOf(SmsResult(1, "sent"), SmsResult(1, "delivered"))) // duplicates merged

        assertEquals(3, l.pending().size)

        // No connection: nothing is lost.
        server.enqueue(MockResponse().setResponseCode(503))
        try {
            l.flush(api, "gw_token")
            fail()
        } catch (_: Exception) {
        }
        assertEquals(3, ledger().pending().size)

        // Website confirms: the outbox empties, and what was sent is exactly what was waiting.
        server.takeRequest()
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"ok":true}"""))
        assertTrue(l.flush(api, "gw_token"))
        assertTrue(l.pending().isEmpty())
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body.contains("\"id\":2") && body.contains("No balance") && body.contains("delivered"))
    }
}
