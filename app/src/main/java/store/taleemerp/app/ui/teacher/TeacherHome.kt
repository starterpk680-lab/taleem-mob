package store.taleemerp.app.ui.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.home.CreamButton
import store.taleemerp.app.ui.home.HeroCard
import store.taleemerp.app.ui.home.HomeAction
import store.taleemerp.app.ui.home.HomeActions
import store.taleemerp.app.ui.home.HomeBar
import store.taleemerp.app.ui.home.LocalUnreadNotifications
import store.taleemerp.app.ui.home.LocalUserRole
import store.taleemerp.app.ui.home.canOpen
import store.taleemerp.app.ui.home.homeHeader
import store.taleemerp.app.ui.parent.HeroFrame
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.GoldProgress
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.Lesson
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.SmallAction
import store.taleemerp.core.designsystem.Timeline
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.designsystem.lessonProgress
import store.taleemerp.core.designsystem.rememberMinuteOfDay
import store.taleemerp.core.designsystem.withFreeTime
import store.taleemerp.core.network.TeacherHome
import store.taleemerp.core.network.TeacherPeriod
import store.taleemerp.core.util.Formats

/** What a teacher's header tells about the day: the lesson now, the next one, or that there is none. */
internal class DayNow(val label: String, val title: String, val lesson: TeacherPeriod? = null, val running: Boolean = false)

internal fun dayNow(h: TeacherHome, today: String, now: Int): DayNow {
    val timed = h.periods.mapNotNull { p -> Formats.minutesOf(p.starts)?.let { from -> Formats.minutesOf(p.ends)?.let { to -> Triple(p, from, to) } } }
    val running = timed.firstOrNull { now >= it.second && now < it.third }?.first
    val next = timed.filter { it.second > now }.minByOrNull { it.second }?.first
    return when {
        // A saved copy of another day says nothing about now.
        h.date != today -> DayNow(Formats.dayShort(h.date), "Pull down for today")
        !h.workingDay -> DayNow("Today", "Not a school day")
        running != null -> DayNow("Now, until ${running.ends?.take(5)}", running.name(), running, running = true)
        next != null -> DayNow("Next, at ${next.starts?.take(5)}", next.name(), next)
        h.periods.isEmpty() -> DayNow("Today", "No lessons on your timetable")
        else -> DayNow("Today", "No more lessons")
    }
}

/** "Urdu, Class 5 – A". */
internal fun TeacherPeriod.name() = listOfNotNull(subject, className).joinToString(", ").ifBlank { period ?: "Period" }

/** The day's lessons for the [Timeline]; free time between them is a thin row. */
internal fun lessonsOf(periods: List<TeacherPeriod>, onClick: ((TeacherPeriod) -> (() -> Unit)?)? = null, end: ((TeacherPeriod) -> (@Composable () -> Unit)?)? = null): List<Lesson> = withFreeTime(
    periods.map { p ->
        Lesson(
            p.starts, p.ends, p.subject ?: p.period ?: "Period",
            listOfNotNull(p.className, p.room?.takeIf { it.isNotBlank() }?.let { "Room $it" }).joinToString(", ").ifBlank { null },
            onClick = onClick?.invoke(p), end = end?.invoke(p),
        )
    },
    name = "Free",
)

/**
 * A teacher's day: the lesson that runs now (or comes next) on a dark header, the things done most,
 * what is still to do, and today's lessons as a line.
 */
@Composable
fun TeacherHomeScreen(
    res: Resource<TeacherHome>,
    name: String?,
    notice: Told?,
    onRefresh: () -> Unit,
    onRegister: (Long) -> Unit,
    onOpen: (String) -> Unit,
    onNewDiary: () -> Unit,
    /** The time in minutes since midnight; null: the phone's clock. */
    now: Int? = null,
) = HeroFrame(
    "Home", res, onRefresh,
    bar = { HomeBar(name, LocalUserRole.current ?: "Teacher", res.data?.date ?: Formats.today(), LocalUnreadNotifications.current > 0, onProfile = { onOpen("profile") }, onBell = { onOpen("notifications") }) },
    header = homeHeader(notice),
    hero = { h -> NowCard(h, now, onRegister) },
) { h ->
    part("quick", gap = 0.dp) { QuickRow(onOpen) }
    val jobs = toDo(h, onRegister, onOpen, onNewDiary)
    if (jobs.isNotEmpty()) part("to-do") { SectionHeader("To do") }
    cardRows(jobs, "job", { it.key }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { j ->
        val may = j.screen == null || canOpen(j.screen)
        ListRow(j.title, text = j.text, picture = { IconTile(j.icon, accent = j.accent) }, onClick = if (may) j.open else null) { if (may) SmallAction(j.button, j.open) }
    }
    if (h.periods.isNotEmpty()) part("today") {
        val today = h.date == Formats.today()
        SectionHeader(if (today) "Today" else Formats.dayShort(h.date), link = if (canOpen("classes")) "Open" else null, onLink = { onOpen("classes") })
        val lessons = remember(h.periods) { lessonsOf(h.periods) }
        Timeline(lessons, now = if (today) now ?: rememberMinuteOfDay().value else -1)
    }
}

@Composable
private fun NowCard(h: TeacherHome?, clock: Int?, onRegister: (Long) -> Unit) = HeroCard(Modifier.heightIn(min = 132.dp)) {
    if (h == null) return@HeroCard
    val now = clock ?: rememberMinuteOfDay().value
    val d = dayNow(h, Formats.today(), now)
    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(d.label, style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted)
        Text(d.title, style = MaterialTheme.typography.headlineMedium, color = Color.White)
        val register = d.lesson?.sectionId?.let { id -> h.registers.firstOrNull { it.sectionId == id } }
        val about = listOfNotNull(d.lesson?.room?.takeIf { it.isNotBlank() }?.let { "Room $it" }, register?.strength?.takeIf { it > 0 }?.let { "$it students" }).joinToString(", ")
        if (about.isNotEmpty()) Text(about, style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted)
        if (d.running) GoldProgress(lessonProgress(Lesson(d.lesson?.starts, d.lesson?.ends, ""), now), Modifier.padding(top = 8.dp))
        // The register of this lesson's class, else the first one that is still to take.
        val take = if (canTakeRegister(h)) register?.takeIf { it.sheet == null } ?: h.registers.firstOrNull { it.sheet == null } else null
        if (take != null) CreamButton(if (take === register || h.registers.size == 1) "Take attendance" else "Take attendance of ${take.label}", { onRegister(take.sectionId) }, Modifier.padding(top = 10.dp))
    }
}

/** A day's register is taken once a day; schools that take attendance in every lesson fill it from there. */
private fun canTakeRegister(h: TeacherHome) = h.can.attendance && h.attendanceMode != "period" && h.workingDay && h.date == Formats.today()

@Composable
private fun QuickRow(onOpen: (String) -> Unit) = HomeActions(
    listOf(
        "attendance" to HomeAction(TkIcons.Attendance, "Attendance") { onOpen("attendance") },
        "marks" to HomeAction(TkIcons.Pen, "Marks", Accent.Gold) { onOpen("marks") },
        "homework" to HomeAction(TkIcons.Book, "Homework", Accent.Gold) { onOpen("homework") },
        "classes" to HomeAction(TkIcons.Calendar, "My classes") { onOpen("classes") },
        "diary" to HomeAction(TkIcons.Diary, "Diary") { onOpen("diary") },
        "students" to HomeAction(TkIcons.Students, "Students") { onOpen("students") },
    ).filter { (key, _) -> canOpen(key) }.map { it.second },
)

private class Job(val key: String, val screen: String?, val icon: ImageVector, val accent: Accent, val title: String, val text: String, val button: String, val open: () -> Unit)

/** What still waits today: registers, hand-ins to check, the diary. */
private fun toDo(h: TeacherHome, onRegister: (Long) -> Unit, onOpen: (String) -> Unit, onNewDiary: () -> Unit): List<Job> = buildList {
    if (canTakeRegister(h)) h.registers.filter { it.sheet == null }.forEach { r ->
        add(Job("register:${r.sectionId}", "attendance", TkIcons.Attendance, Accent.Gold, r.label, if (r.strength > 0) "${r.strength} students, attendance not taken" else "Attendance not taken", "Take") { onRegister(r.sectionId) })
    }
    if (h.handInsWaiting > 0) add(Job("hand-ins", "homework", TkIcons.Book, Accent.Gold, "Homework", if (h.handInsWaiting == 1) "1 hand-in to check" else "${h.handInsWaiting} hand-ins to check", "Check") { onOpen("homework") })
    if (h.can.diary && h.diaryToday == 0 && h.workingDay && h.date == Formats.today()) add(Job("diary", null, TkIcons.Diary, Accent.Green, "Diary", "Nothing written for today", "Write", onNewDiary))
}
