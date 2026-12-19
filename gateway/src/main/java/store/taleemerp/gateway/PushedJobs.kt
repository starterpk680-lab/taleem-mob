package store.taleemerp.gateway

import android.content.Context
import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * SMS that arrived inside the website's wake-up push (type "sms_jobs").
 *
 * Pushes come through Google Play services, which phones never block, so the SMS reach the
 * phone even when the phone blocks this app's internet in the background (Data Saver,
 * TECNO/Infinix data control). Sending an SMS needs no internet, so they go out at once;
 * the results wait in the outbox (DeliveryLedger) until the internet works.
 *
 * The website encrypts them with AES-256-GCM using this phone's own key (made here, sent to
 * the website over HTTPS in the check-in), so Google only carries ciphertext.
 */
object PushCrypto {
    private const val AAD = "taleem-sms-v1"
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Serializable data class Payload(val jobs: List<SmsJob>, val exp: Long = 0L)

    /** A new random key: base64 of 32 bytes. */
    fun newKey(): String = Base64.encodeToString(ByteArray(32).also { SecureRandom().nextBytes(it) }, Base64.NO_WRAP)

    /** Decrypts and parses a push; null if it cannot be read (wrong key, damaged) or has expired. */
    fun open(keyB64: String, n: String?, c: String?, nowSeconds: Long = System.currentTimeMillis() / 1000): List<SmsJob>? {
        if (n.isNullOrBlank() || c.isNullOrBlank()) return null
        val plain = decrypt(keyB64, n, c) ?: return null
        val payload = runCatching { json.decodeFromString(Payload.serializer(), plain) }.getOrNull() ?: return null
        if (payload.exp in 1 until nowSeconds) return null // late: the website has put them back in the queue
        return payload.jobs
    }

    fun decrypt(keyB64: String, n: String, c: String): String? = runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(Base64.decode(keyB64, Base64.DEFAULT), "AES"), GCMParameterSpec(128, Base64.decode(n, Base64.DEFAULT)))
        cipher.updateAAD(AAD.toByteArray())
        String(cipher.doFinal(Base64.decode(c, Base64.DEFAULT)), Charsets.UTF_8)
    }.getOrNull()

    fun encrypt(keyB64: String, plain: String): Pair<String, String> {
        val nonce = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(Base64.decode(keyB64, Base64.DEFAULT), "AES"), GCMParameterSpec(128, nonce))
        cipher.updateAAD(AAD.toByteArray())
        return Base64.encodeToString(nonce, Base64.NO_WRAP) to Base64.encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    internal fun encodeJobs(jobs: List<SmsJob>): String = json.encodeToString(ListSerializer(SmsJob.serializer()), jobs)

    internal fun decodeJobs(text: String): List<SmsJob> = runCatching { json.decodeFromString(ListSerializer(SmsJob.serializer()), text) }.getOrDefault(emptyList())
}

/**
 * The pushed SMS kept until they are sent (seconds, usually), encrypted on disk with the
 * phone's push key so numbers and texts are never stored readable.
 */
class PushedJobs(context: Context, private val key: () -> String?) {
    constructor(context: Context) : this(context, { GatewayStore(context).pushKey })

    private val prefs = context.getSharedPreferences("gateway_pushed", Context.MODE_PRIVATE)

    companion object {
        private val LOCK = Any()

        /** Only one sender (service or background job) works through pushed SMS at a time. */
        val sending = kotlinx.coroutines.sync.Mutex()
    }

    fun all(): List<SmsJob> = synchronized(LOCK) {
        val k = key() ?: return@synchronized emptyList()
        val n = prefs.getString("n", null) ?: return@synchronized emptyList()
        val c = prefs.getString("c", null) ?: return@synchronized emptyList()
        PushCrypto.decrypt(k, n, c)?.let(PushCrypto::decodeJobs) ?: emptyList()
    }

    /** Adds SMS (an SMS already waiting is not added twice). Returns false if they cannot be kept. */
    fun add(jobs: List<SmsJob>): Boolean = synchronized(LOCK) {
        val k = key() ?: return@synchronized false
        write(k, (all() + jobs).distinctBy { it.id })
        true
    }

    fun remove(ids: Collection<Long>) = synchronized(LOCK) {
        val k = key() ?: return@synchronized
        val left = all().filterNot { it.id in ids }
        if (left.isEmpty()) prefs.edit().clear().apply() else write(k, left)
    }

    private fun write(k: String, jobs: List<SmsJob>) {
        val (n, c) = PushCrypto.encrypt(k, PushCrypto.encodeJobs(jobs))
        prefs.edit().putString("n", n).putString("c", c).apply()
    }
}
