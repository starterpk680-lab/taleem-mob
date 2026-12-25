package store.taleemerp.gateway

import android.content.Context
import android.content.SharedPreferences

/**
 * Android lets one app send about 30 SMS in 30 minutes, and every part of a long SMS counts (Urdu:
 * 67 letters a part). Above that it asks a question on the screen, and nobody is there to answer.
 * So this phone counts its parts, also across restarts, and stays below: 28 in any 30 minutes.
 *
 * There is no setting to raise it, on purpose: while Android asks, it holds the SMS and the app gets no
 * answer ("unconfirmed"). The SMS is tried again later, and a parent can get it twice.
 *
 * Shared by the service and the background jobs, so every method is synchronised on one lock.
 */
class SmsPace(private val prefs: SharedPreferences, private val now: () -> Long = System::currentTimeMillis) {
    constructor(context: Context) : this(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE))

    companion object {
        const val PREFS = "gateway_pace"
        const val PARTS = 28

        /** After this many parts in 30 minutes, an SMS without an answer probably waits behind Android's question. */
        const val NEAR_LIMIT = 20
        const val WINDOW_MS = 30 * 60_000L
        private val LOCK = Any()
    }

    /** Parts that may go now; 0 while waiting. */
    fun free(): Int = synchronized(LOCK) { if (waitMs() > 0) 0 else (PARTS - used()).coerceAtLeast(0) }

    /** How long no SMS may go: Android reported its limit, or the next SMS does not fit yet. */
    fun waitMs(): Long = (prefs.getLong("wait_until", 0L) - now()).let { if (it > WINDOW_MS) 0L else it.coerceAtLeast(0L) } // a clock that went back

    fun waitSeconds(): Int = ((waitMs() + 999) / 1000).toInt()

    /** Counts an SMS of [n] parts that is about to go. False: it does not fit now; [waitMs] then says how long. */
    fun take(n: Int): Boolean = synchronized(LOCK) {
        if (waitMs() > 0) return@synchronized false
        val sent = recent()
        val used = sent.sumOf { it.second }
        // One SMS longer than the whole allowance could otherwise never go.
        if (used + n > PARTS && used > 0) {
            var left = used
            val fitsAt = sent.first { left -= it.second; left + n <= PARTS || left == 0 }.first + WINDOW_MS
            waitUntil(fitsAt)
            return@synchronized false
        }
        save(sent + (now() to n))
        true
    }

    /** Android said no, or most likely asks on the screen: nothing for 30 minutes. */
    fun limitReached() = synchronized(LOCK) { waitUntil(now() + WINDOW_MS) }

    private fun waitUntil(at: Long) = prefs.edit().putLong("wait_until", at).apply()

    /** Parts counted in the last 30 minutes. */
    fun used(): Int = synchronized(LOCK) { recent().sumOf { it.second } }

    /** (when, parts) of the last 30 minutes, oldest first. Times in the future (the clock went back) count as now. */
    private fun recent(): List<Pair<Long, Int>> {
        val t = now()
        var future = false
        val sent = prefs.getString("sent", null).orEmpty().split(',').mapNotNull { e ->
            val (at, n) = e.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
            (at.toLongOrNull() ?: return@mapNotNull null).let { if (it > t) { future = true; t } else it } to (n.toIntOrNull() ?: return@mapNotNull null)
        }.filter { it.first > t - WINDOW_MS }.sortedBy { it.first }
        if (future) save(sent) // or they would stay "now" until the clock is back there
        return sent
    }

    private fun save(sent: List<Pair<Long, Int>>) = prefs.edit().putString("sent", sent.joinToString(",") { "${it.first}:${it.second}" }).apply()
}
