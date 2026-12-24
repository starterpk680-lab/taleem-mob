package store.taleemerp.core.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Dates and money as people in Pakistan read them. Uses java.util/java.text
 * on purpose: java.time needs Android 8+, and the app supports Android 6.
 *
 * Making a formatter is slow on Android (it loads the phone's language data), so each one is made
 * once per thread and used again. They are not safe to share between threads, hence [ThreadLocal].
 */
object Formats {
    private val tz: TimeZone = TimeZone.getTimeZone("Asia/Karachi")
    private val dates = object : ThreadLocal<HashMap<String, SimpleDateFormat>>() {
        override fun initialValue() = HashMap<String, SimpleDateFormat>()
    }
    private val amounts = object : ThreadLocal<NumberFormat>() {
        override fun initialValue(): NumberFormat = NumberFormat.getNumberInstance(Locale("en", "PK")).apply { minimumFractionDigits = 0 }
    }

    private fun fmt(p: String): SimpleDateFormat = dates.get()!!.getOrPut(p) { SimpleDateFormat(p, Locale.ENGLISH).apply { timeZone = tz } }

    fun parseDate(ymd: String): Calendar? = runCatching {
        Calendar.getInstance(tz, Locale.ENGLISH).apply { time = fmt("yyyy-MM-dd").parse(ymd.take(10))!! }
    }.getOrNull()

    /** "2026-12-10" → "10 Dec 2026". */
    fun date(ymd: String?): String = ymd?.let { d -> parseDate(d)?.let { fmt("d MMM yyyy").format(it.time) } } ?: ""

    /** "2026-12-10" → "10 Dec", where the year is clear. */
    fun dayMonth(ymd: String): String = parseDate(ymd)?.let { fmt("d MMM").format(it.time) } ?: ymd

    /** "10 Dec" in this year, "10 Dec 2025" in another: short, and never unclear. */
    fun dateShort(ymd: String): String = if (ymd.take(4) == today().take(4)) dayMonth(ymd) else date(ymd)

    /** "2026-12-10" → "Thu, 10 Dec". */
    fun dayShort(ymd: String): String = parseDate(ymd)?.let { fmt("EEE, d MMM").format(it.time) } ?: ymd

    /** "2026-12" → "December 2026". */
    fun month(ym: String): String = parseDate("$ym-01")?.let { fmt("MMMM yyyy").format(it.time) } ?: ym

    /** "2026-12" + delta months → "2027-01". */
    fun shiftMonth(ym: String, delta: Int): String {
        val c = parseDate("$ym-01") ?: return ym
        c.add(Calendar.MONTH, delta)
        return fmt("yyyy-MM").format(c.time)
    }

    fun today(): String = fmt("yyyy-MM-dd").format(Calendar.getInstance(tz).time)

    /** "2026-02" → "2026-02-28". */
    fun monthEnd(ym: String): String = addDays(shiftMonth(ym, 1) + "-01", -1)

    /** Minutes since midnight in Pakistan time (e.g. 9:15 → 555). */
    fun minutesNow(): Int = Calendar.getInstance(tz).let { it.get(Calendar.HOUR_OF_DAY) * 60 + it.get(Calendar.MINUTE) }

    /** The day of the week in Pakistan: 1 = Monday … 7 = Sunday, as the server counts. */
    fun weekday(): Int = (Calendar.getInstance(tz).get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1

    /** "09:15" or "9:15:00" → 555; null when it cannot be read. */
    fun minutesOf(hhmm: String?): Int? {
        val p = hhmm?.trim()?.split(':') ?: return null
        val h = p.getOrNull(0)?.toIntOrNull() ?: return null
        val m = p.getOrNull(1)?.toIntOrNull() ?: 0
        return if (h in 0..23 && m in 0..59) h * 60 + m else null
    }

    /** "2026-12-10" plus n days (works across months and years). */
    fun addDays(ymd: String, days: Int): String = parseDate(ymd)?.let { c -> c.add(Calendar.DAY_OF_MONTH, days); fmt("yyyy-MM-dd").format(c.time) } ?: ymd

    fun thisMonth(): String = today().take(7)

    /** 50.0 → "50", 12.5 → "12.5" (marks, days, stock). */
    fun number(d: Double): String = if (d % 1.0 == 0.0) d.toLong().toString() else String.format(Locale.ENGLISH, "%.2f", d).trimEnd('0').trimEnd('.')

    /** Days from today to [ymd] (negative = past). */
    fun daysFromToday(ymd: String): Int? {
        val a = parseDate(today()) ?: return null
        val b = parseDate(ymd) ?: return null
        return ((b.timeInMillis - a.timeInMillis) / 86_400_000L).toInt()
    }

    /** "Due today", "Due tomorrow", "Due in 3 days", "Was due 2 days ago". */
    fun due(ymd: String): String = when (val d = daysFromToday(ymd)) {
        null -> date(ymd)
        0 -> "Due today"
        1 -> "Due tomorrow"
        -1 -> "Was due yesterday"
        else -> if (d > 1) "Due in $d days" else "Was due ${-d} days ago"
    }

    /**
     * 3750.0 → "Rs 3,750"; keeps paisa only when present. The space is one that never breaks, so an
     * amount always stays on one line. Use [plain] for text that leaves the app.
     */
    fun money(amount: Double): String {
        val nf = amounts.get()!!
        nf.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
        return "Rs\u00A0" + nf.format(amount)
    }

    /** The same text with ordinary spaces, for messages to parents. */
    fun plain(text: String): String = text.replace('\u00A0', ' ')

    fun percent(p: Double?): String = p?.let { if (it % 1.0 == 0.0) "${it.toInt()}%" else "${"%.1f".format(Locale.ENGLISH, it)}%" } ?: "—"

    /** 1 → "1st", 2 → "2nd", 11 → "11th", 23 → "23rd". */
    fun nth(n: Int): String = n.toString() + when {
        n % 100 in 11..13 -> "th"
        n % 10 == 1 -> "st"
        n % 10 == 2 -> "nd"
        n % 10 == 3 -> "rd"
        else -> "th"
    }

    /** Calendar grid for a month: leading blanks (null) then day numbers; week starts Monday. */
    fun monthGrid(ym: String): List<Int?> {
        val c = parseDate("$ym-01") ?: return emptyList()
        val first = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Monday = 0
        val days = c.getActualMaximum(Calendar.DAY_OF_MONTH)
        return List(first) { null } + (1..days).toList()
    }

    /** "Good morning" / "Good afternoon" / "Good evening" in Pakistan time. */
    fun greeting(): String = when (Calendar.getInstance(tz).get(Calendar.HOUR_OF_DAY)) {
        in 0..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }

    private val utc = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ENGLISH).apply { timeZone = TimeZone.getTimeZone("UTC") }
    }

    /** Server time like 2026-12-10T10:00:00+00:00 (or …Z) to milliseconds. Works on Android 6 (no java.time). */
    fun isoMillis(iso: String?): Long? {
        if (iso == null || iso.length < 19) return null
        return runCatching {
            val base = utc.get()!!.parse(iso.substring(0, 19))!!.time
            val rest = iso.substring(19).substringAfter('.', iso.substring(19)).trimStart('0', '1', '2', '3', '4', '5', '6', '7', '8', '9')
            val offset = when {
                rest.isEmpty() || rest == "Z" -> 0L
                rest.length >= 6 && (rest[0] == '+' || rest[0] == '-') -> {
                    val sign = if (rest[0] == '-') -1 else 1
                    sign * (rest.substring(1, 3).toLong() * 60 + rest.substring(4, 6).toLong()) * 60_000
                }
                else -> 0L
            }
            base - offset
        }.getOrNull()
    }

    /** Server time to the clock in Pakistan: "9:41 am". */
    fun time(iso: String): String? = isoMillis(iso)?.let { fmt("h:mm a").format(it).lowercase(Locale.ENGLISH) }

    /** The day (2026-12-24) in Pakistan at this moment. */
    fun dayOf(millis: Long): String = fmt("yyyy-MM-dd").format(millis)

    /** "Updated 5 min ago" style text for saved data. */
    fun ago(millis: Long?, now: Long = System.currentTimeMillis()): String {
        if (millis == null) return ""
        val m = (now - millis) / 60_000
        return when {
            m < 1 -> "just now"
            m < 60 -> "$m min ago"
            m < 24 * 60 -> "${m / 60} h ago"
            else -> "${m / (24 * 60)} days ago"
        }
    }
}
