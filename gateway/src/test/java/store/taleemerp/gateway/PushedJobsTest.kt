package store.taleemerp.gateway

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class PushedJobsTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<Context>()

    // Made by the website's PHP (openssl aes-256-gcm, AAD "taleem-sms-v1", tag appended), key 0x11×32, nonce 0x22×12.
    private val key = "ERERERERERERERERERERERERERERERERERERERERERE="
    private val n = "IiIiIiIiIiIiIiIi"
    private val c = "bNVtJqK8vWW+RPxVLITT4jOxuY1Iu457YX862TjQVTN1TokuccqWujd61w8/2ZK5a2G+uRmq3SYbVDJWOeo3FaEKx7RzqXNhggxp4nuGii7fjN5jL8y+Kykj654PkjPgvHVrLkkq8UJLgG2K4Oep9j4diZk7YQ=="

    @Before fun setUp() {
        ctx.getSharedPreferences("gateway_pushed", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test fun reads_sms_the_website_encrypted() {
        val jobs = PushCrypto.open(key, n, c, nowSeconds = 1_800_000_000L)!!
        assertEquals(1, jobs.size)
        assertEquals(7L, jobs[0].id)
        assertEquals("03001110001", jobs[0].to)
        assertEquals("فیس یاد دہانی", jobs[0].body)
        assertEquals(1, jobs[0].simSlot)
    }

    @Test fun refuses_a_wrong_key_damaged_data_or_a_late_push() {
        assertNull(PushCrypto.open(PushCrypto.newKey(), n, c, nowSeconds = 1_800_000_000L))
        assertNull(PushCrypto.open(key, n, c.replaceRange(10, 12, "AA"), nowSeconds = 1_800_000_000L))
        assertNull(PushCrypto.open(key, null, c))
        assertNull(PushCrypto.open(key, n, c, nowSeconds = 4_102_444_801L)) // after "exp": the website has re-queued them
    }

    @Test fun pushed_sms_are_kept_encrypted_until_sent() {
        val myKey = PushCrypto.newKey()
        val store = PushedJobs(ctx) { myKey }
        assertTrue(store.add(listOf(SmsJob(1, "03001234567", "Holiday tomorrow"), SmsJob(2, "03217654321", "Fee due"))))
        assertTrue(store.add(listOf(SmsJob(2, "03217654321", "Fee due")))) // the same SMS twice is kept once
        assertEquals(listOf(1L, 2L), store.all().map { it.id })

        val disk = ctx.getSharedPreferences("gateway_pushed", Context.MODE_PRIVATE).all.values.joinToString()
        assertFalse(disk.contains("03001234567"))
        assertFalse(disk.contains("Holiday"))

        store.remove(listOf(1L))
        assertEquals(listOf(2L), store.all().map { it.id })
        store.remove(listOf(2L))
        assertTrue(store.all().isEmpty())

        // No key (cannot be kept safely): nothing is stored.
        assertFalse(PushedJobs(ctx) { null }.add(listOf(SmsJob(3, "0300", "x"))))
    }

    @Test fun keys_are_32_random_bytes() {
        val a = PushCrypto.newKey()
        assertEquals(44, a.length)
        assertFalse(a == PushCrypto.newKey())
        val (nonce, ct) = PushCrypto.encrypt(a, "{\"jobs\":[],\"exp\":0}")
        assertEquals("{\"jobs\":[],\"exp\":0}", PushCrypto.decrypt(a, nonce, ct))
    }
}
