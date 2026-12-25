package store.taleemerp.gateway

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.messaging.RemoteMessage

/**
 * Wake-ups of the last 7 days, and how many of them Google delivered with a lower priority than the
 * website asked for. Google does that when wake-ups often show nothing; they then come late.
 */
class WakeCounts(private val prefs: SharedPreferences, private val now: () -> Long = System::currentTimeMillis) {
    constructor(context: Context) : this(context.getSharedPreferences("gateway_wakes", Context.MODE_PRIVATE))

    companion object {
        private const val DAY = 24 * 60 * 60_000L
        private const val DAYS = 7
        private val LOCK = Any()

        fun lowered(m: RemoteMessage): Boolean = m.originalPriority == RemoteMessage.PRIORITY_HIGH && m.priority != RemoteMessage.PRIORITY_HIGH
    }

    fun add(lowered: Boolean) = synchronized(LOCK) {
        val today = now() / DAY
        val days = days().toMutableMap()
        val (t, l) = days[today] ?: (0 to 0)
        days[today] = (t + 1) to (l + if (lowered) 1 else 0)
        prefs.edit().putString("days", days.entries.joinToString(",") { "${it.key}:${it.value.first}:${it.value.second}" }).apply()
    }

    fun week(): Wakes = synchronized(LOCK) { days().values.let { d -> Wakes(d.sumOf { it.first }, d.sumOf { it.second }) } }

    private fun days(): Map<Long, Pair<Int, Int>> {
        val today = now() / DAY
        return prefs.getString("days", null).orEmpty().split(',').mapNotNull { e ->
            val p = e.split(':').mapNotNull(String::toLongOrNull)
            if (p.size == 3 && p[0] in (today - DAYS + 1)..today) p[0] to (p[1].toInt() to p[2].toInt()) else null
        }.toMap()
    }
}
