package store.taleemerp.gateway

import android.content.Context
import android.content.SharedPreferences

/**
 * Android lets one app send about 30 SMS in 30 minutes, and every part of a long SMS counts (Urdu:
 * 67 letters a part). Above that it asks a question on the screen, and nobody is there to answer.
 * So this phone counts its parts, also across restarts, and stays below: 28 in any 30 minutes.
 *
 * Shared by the service and the background jobs, so every method is synchronised on one lock.
 */
class SmsPace(private val prefs: SharedPreferences, private val now: () -> Long = System::currentTimeMillis) {
    constructor(context: Context) : this(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE))

    companion object {
        const val PREFS = "gateway_pace"
        const val SAFE = 28

        /** What can be chosen in the app. */
        val CHOICES = listOf(SAFE, 60, 100)
        const val WINDOW_MS = 30 * 60_000L
        private val LOCK = Any()
    }

    /** Parts in 30 minutes. More than [SAFE] only while Android has never reported its limit on this phone. */
    var parts: Int
        get() = if (mayRaise) prefs.getInt("parts", SAFE) else SAFE
        set(v) {
            // A wait because the next SMS did not fit ends too; a wait because Android said no does not.
            prefs.edit().putInt("parts", v.coerceIn(SAFE, CHOICES.last())).apply { if (mayRaise) remove("wait_until") }.apply()
        }

    val mayRaise: Boolean get() = !prefs.getBoolean("limit_seen", false)

    /** Parts that may go now; 0 while waiting. */
    fun free(): Int = synchronized(LOCK) { if (waitMs() > 0) 0 else (parts - used()).coerceAtLeast(0) }

    /** How long no SMS may go: Android reported its limit, or the next SMS does not fit yet. */
    fun waitMs(): Long = (prefs.getLong("wait_until", 0L) - now()).let { if (it > WINDOW_MS) 0L else it.coerceAtLeast(0L) } // a clock that went back

    fun waitSeconds(): Int = ((waitMs() + 999) / 1000).toInt()

    /** Counts an SMS of [n] parts that is about to go. False: it does not fit now; [waitMs] then says how long. */
    fun take(n: Int): Boolean = synchronized(LOCK) {
        if (waitMs() > 0) return@synchronized false
        val sent = recent()
        val used = sent.sumOf { it.second }
        // One SMS longer than the whole allowance could otherwise never go.
        if (used + n > parts && used > 0) {
            var left = used
            val fitsAt = sent.first { left -= it.second; left + n <= parts || left == 0 }.first + WINDOW_MS
            waitUntil(fitsAt)
            return@synchronized false
        }
        save(sent + (now() to n))
        true
    }

    /** Android said no: nothing for 30 minutes, and from now on this phone stays at the safe speed. */
    fun limitReached() = synchronized(LOCK) {
        prefs.edit().putBoolean("limit_seen", true).apply()
        waitUntil(now() + WINDOW_MS)
    }

    private fun waitUntil(at: Long) = prefs.edit().putLong("wait_until", at).apply()

    private fun used(): Int = recent().sumOf { it.second }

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
