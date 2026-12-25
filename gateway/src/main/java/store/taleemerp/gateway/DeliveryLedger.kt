package store.taleemerp.gateway

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Makes sure every SMS is sent at most once and every result reaches the website.
 *
 *  - **Sent ledger**: ids of SMS this phone already sent (kept 7 days). If the website hands
 *    the same SMS out again, because a report never arrived and it was put back in the queue,
 *    the phone reports "sent" instead of texting the parent a second time.
 *  - **Outbox**: results waiting to be reported. They stay on the phone until the website
 *    confirms them, so a bad connection (or the phone blocking background internet) can
 *    delay a report but never lose it. Before this, a report that failed 4 times was dropped,
 *    and the website re-queued and re-sent that SMS.
 *
 * Kept in the app's private storage (no backups). Shared by the sending service and the
 * background check-in, so every method is synchronised on one lock.
 */
class DeliveryLedger(private val prefs: SharedPreferences, private val now: () -> Long = System::currentTimeMillis) {
    constructor(context: Context) : this(context.getSharedPreferences("gateway_delivery", Context.MODE_PRIVATE))

    companion object {
        private const val KEEP_MS = 7L * 24 * 60 * 60 * 1000
        private const val MAX_SENT = 5_000
        private const val MAX_OUTBOX = 2_000
        private val LATER = setOf("retry", "not_tried")
        private val LOCK = Any()
        private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        private val sentSer = MapSerializer(Long.serializer(), Long.serializer())
        private val outSer = ListSerializer(SmsResult.serializer())
    }

    fun alreadySent(id: Long): Boolean = synchronized(LOCK) { sent().containsKey(id) }

    fun markSent(id: Long) = synchronized(LOCK) {
        val cutoff = now() - KEEP_MS
        val map = sent().filterValues { it >= cutoff }.toMutableMap()
        map[id] = now()
        val kept = if (map.size > MAX_SENT) map.entries.sortedByDescending { it.value }.take(MAX_SENT).associate { it.key to it.value } else map
        prefs.edit().putString("sent", json.encodeToString(sentSer, kept)).apply()
    }

    /**
     * Adds results to the outbox (one entry per SMS and status). A newer result replaces an older
     * "try later" of the same SMS that was never reported: the website must not hear it afterwards.
     */
    fun queue(results: List<SmsResult>) = synchronized(LOCK) {
        if (results.isEmpty()) return@synchronized
        val newer = results.mapTo(HashSet()) { it.id }
        val merged = (outbox().filterNot { it.id in newer && it.status in LATER } + results).distinctBy { it.id to it.status }.takeLast(MAX_OUTBOX)
        prefs.edit().putString("outbox", json.encodeToString(outSer, merged)).apply()
    }

    fun pending(): List<SmsResult> = synchronized(LOCK) { outbox() }

    /** The website confirmed these results. */
    fun confirmed(results: List<SmsResult>) = synchronized(LOCK) {
        val done = results.map { it.id to it.status }.toSet()
        val left = outbox().filterNot { (it.id to it.status) in done }
        prefs.edit().putString("outbox", json.encodeToString(outSer, left)).apply()
    }

    private fun sent(): Map<Long, Long> = prefs.getString("sent", null)?.let { runCatching { json.decodeFromString(sentSer, it) }.getOrNull() } ?: emptyMap()

    private fun outbox(): List<SmsResult> = prefs.getString("outbox", null)?.let { runCatching { json.decodeFromString(outSer, it) }.getOrNull() } ?: emptyList()
}

/** Sends the outbox in chunks; what the website confirms is removed. Returns true when it is empty. */
suspend fun DeliveryLedger.flush(api: GatewayApi, token: String, pace: SmsPace? = null): Boolean {
    val waiting = pending()
    for (chunk in waiting.chunked(100)) {
        api.report(token, chunk, pace?.waitSeconds()) // throws on failure: the rest stays for next time
        confirmed(chunk)
    }
    return pending().isEmpty()
}
