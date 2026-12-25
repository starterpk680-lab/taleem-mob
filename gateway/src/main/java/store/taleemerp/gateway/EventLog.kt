package store.taleemerp.gateway

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * What this phone did: the last 100 events, kept only on the phone until a person shares them.
 * Never the text of a message, and of a number only the last 3 digits.
 */
class EventLog(private val file: File, private val now: () -> Long = System::currentTimeMillis) {
    constructor(context: Context) : this(File(context.filesDir, "events.log"))

    data class Event(val at: Long, val what: String, val detail: String)

    companion object {
        const val KEEP = 100
        private val LOCK = Any()
        private val NUMBER = Regex("\\+?\\d[\\d\\s-]{5,}\\d")

        /** "+923001234567" → "…567", also inside a sentence. */
        fun mask(text: String): String = NUMBER.replace(text) { m -> "…" + m.value.filter(Char::isDigit).takeLast(3) }

        fun time(at: Long, zone: TimeZone = TimeZone.getDefault()): String =
            SimpleDateFormat("d MMM, h:mm:ss a", Locale.ENGLISH).apply { timeZone = zone }.format(Date(at))
    }

    /** [detail] must never hold a message text; numbers in it are shortened here. */
    fun add(what: String, detail: String = "") {
        runCatching {
            synchronized(LOCK) {
                val line = listOf(now().toString(), clean(what), clean(mask(detail)).take(200)).joinToString("\t")
                file.writeText((lines() + line).takeLast(KEEP).joinToString("\n"))
            }
        }
    }

    /** Oldest first. */
    fun all(): List<Event> = runCatching { synchronized(LOCK) { lines() } }.getOrDefault(emptyList()).mapNotNull { l ->
        val p = l.split('\t')
        Event(p[0].toLongOrNull() ?: return@mapNotNull null, p.getOrElse(1) { "" }, p.getOrElse(2) { "" })
    }

    /** For "Share log": newest first, with what is needed to help. */
    fun share(device: DeviceInfo, zone: TimeZone = TimeZone.getDefault()): String = buildString {
        append("TaleemERP SMS ${device.appVersion} · ${device.brand} ${device.model} · Android ${device.android}\n")
        append("Numbers are shortened; message texts are never kept.\n\n")
        all().asReversed().forEach { append(time(it.at, zone)).append("  ").append(it.what).append(if (it.detail.isBlank()) "" else ": ${it.detail}").append('\n') }
    }

    private fun lines(): List<String> = if (file.exists()) file.readLines().filter { it.isNotBlank() } else emptyList()

    private fun clean(s: String) = s.replace('\n', ' ').replace('\t', ' ')
}

/** The app was stopped completely (Force stop, a cleaner app): Android then blocks everything until a person opens it. */
object ForceStop {
    /** When that last happened, if it is newer than [seen]. Android 11 and newer can tell. */
    fun at(context: Context, seen: Long): Long? {
        if (Build.VERSION.SDK_INT < 30) return null
        return runCatching {
            context.getSystemService(android.app.ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 10)
                .firstOrNull { byForce(it.reason, it.description) }?.timestamp?.takeIf { it > seen }
        }.getOrNull()
    }

    /** Android uses the same reason for swiping away from recent apps and for an app update; those are harmless. */
    fun byForce(reason: Int, description: String?): Boolean =
        (reason == 10 || reason == 11) && listOf("remove task", "install").none { description.orEmpty().contains(it, ignoreCase = true) }
}
