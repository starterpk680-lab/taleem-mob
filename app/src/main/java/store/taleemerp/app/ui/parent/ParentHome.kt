package store.taleemerp.app.ui.parent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.home.HeroCard
import store.taleemerp.app.ui.home.HomeAction
import store.taleemerp.app.ui.home.HomeActions
import store.taleemerp.app.ui.home.HomeBar
import store.taleemerp.app.ui.home.LocalUnreadNotifications
import store.taleemerp.app.ui.home.LocalUserName
import store.taleemerp.app.ui.home.LocalUserRole
import store.taleemerp.app.ui.home.canOpen
import store.taleemerp.app.ui.home.homeHeader
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.RoundPhoto
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.rememberMinuteOfDay
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.PortalSummary
import store.taleemerp.core.util.Formats

/**
 * Home of a parent or student: who is signed in and the child on a dark header, the things opened
 * most, what waits (fees, homework, the last result), then the child's day as a line. Arrival times
 * are not sent by the school's website, so there are none.
 */
@Composable
fun ParentHome(
    res: Resource<PortalSummary>,
    onRefresh: () -> Unit,
    onOpenTab: (String) -> Unit,
    onOpen: (Attachment) -> Unit,
    header: @Composable () -> Unit,
    /** The time in minutes since midnight; null: the phone's clock. */
    now: Int? = null,
    role: String? = LocalUserRole.current,
    me: String? = LocalUserName.current,
) {
    val student = role == "Student"
    HeroFrame(
        "Home", res, onRefresh,
        bar = { HomeBar(me, role, res.data?.today ?: Formats.today(), LocalUnreadNotifications.current > 0, onProfile = { onOpenTab("profile") }, onBell = { onOpenTab("notifications") }) },
        header = homeHeader(),
        hero = { d ->
            header()
            ChildCard(d, student, now, if (d != null && canOpen("attendance")) ({ onOpenTab("attendance") }) else null)
        },
    ) { s ->
        part("quick", gap = 0.dp) { QuickRow(onOpenTab) }
        val rows = waiting(s)
        if (rows.isNotEmpty()) part("now") { WaitingCard(rows, onOpenTab) }
        if (s.timetableToday.isNotEmpty()) part("day") {
            SectionHeader(if (student) "Your day" else "${firstName(s.child.name)}’s day", link = if (canOpen("timetable")) "Week" else null, onLink = { onOpenTab("timetable") })
            DayLine(s.timetableToday, today = s.today == Formats.today(), now = now)
        }
        val todays = s.diary.filter { it.date == s.today }
        part("diary") {
            SectionHeader("Today’s diary", link = if (canOpen("diary")) "All" else null, onLink = { onOpenTab("diary") })
            if (todays.isEmpty()) Text(if (s.diary.isEmpty()) "Teachers have not written the diary yet." else "Nothing written for today yet. Last entry: ${Formats.dayShort(s.diary.first().date)}.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        parts(todays, "diary", { it.id }) { DiaryCard(it, onOpen) }
        if (s.modules.notices && s.notices.isNotEmpty()) {
            part("notices") { SectionHeader("Notices", link = if (canOpen("notices")) "See all" else null, onLink = { onOpenTab("notices") }) }
            parts(s.notices, "notice", { it.id }) { NoticeCard(it, s.today, onOpen) }
        }
    }
}

internal fun firstName(name: String) = name.trim().substringBefore(' ')

/**
 * "Ahmed is at school". Once the last lesson is over, or when this is a saved copy of an earlier day,
 * it says so instead of claiming the child is still there. [who] is null for a student: "You are …".
 */
internal fun whereabouts(s: PortalSummary, who: String?, today: String, now: Int): String {
    val name = who ?: "You"
    val (isNow, was) = if (who == null) "are" to "were" else "is" to "was"
    val old = s.today != today
    val day = if (old) "on ${Formats.dayMonth(s.today)}" else "today"
    val end = s.timetableToday.mapNotNull { Formats.minutesOf(it.hours().second) }.maxOrNull()
    return when (s.summary.attendance.today) {
        "present" -> when {
            old || (end != null && now >= end) -> "$name $was at school $day"
            end == null -> "$name $isNow present today"
            else -> "$name $isNow at school"
        }
        "late" -> "$name came late $day"
        "absent" -> "$name ${if (old) was else isNow} absent $day"
        "leave" -> "$name ${if (old) was else isNow} on leave $day"
        else -> if (old) "No attendance $day" else "Attendance is not taken yet"
    }
}

@Composable
private fun ChildCard(d: PortalSummary?, student: Boolean, now: Int?, onClick: (() -> Unit)?) = HeroCard(Modifier.heightIn(min = 104.dp), onClick) {
    if (d == null) return@HeroCard
    val minutes = now ?: rememberMinuteOfDay().value
    val large = LocalDensity.current.fontScale > 1.3f
    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(whereabouts(d, if (student) null else firstName(d.child.name), Formats.today(), minutes), style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text(listOfNotNull(d.child.className, d.child.admissionNo).joinToString(", "), style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted)
        }
        val photo = d.child.photoUrl
        if (photo != null) RoundPhoto(photo, 72.dp) else if (!large) Avatar(d.child.name, 60.dp, selected = true)
    }
}

@Composable
private fun QuickRow(onOpen: (String) -> Unit) = HomeActions(
    listOf(
        "fees" to HomeAction(TkIcons.Wallet, "Fees") { onOpen("fees") },
        "results" to HomeAction(TkIcons.Star, "Results", Accent.Gold) { onOpen("results") },
        "attendance" to HomeAction(TkIcons.Attendance, "Attendance") { onOpen("attendance") },
        "homework" to HomeAction(TkIcons.Book, "Homework", Accent.Gold) { onOpen("homework") },
        "timetable" to HomeAction(TkIcons.Calendar, "Timetable") { onOpen("timetable") },
        "diary" to HomeAction(TkIcons.Diary, "Diary", Accent.Gold) { onOpen("diary") },
    ).filter { (key, _) -> canOpen(key) }.map { it.second },
)

private class Waiting(val key: String, val icon: ImageVector, val accent: Accent, val title: String, val text: String?)

/** Fees, homework, the last result and the month's attendance, one row each. */
@Composable
private fun WaitingCard(rows: List<Waiting>, onOpen: (String) -> Unit) = TCard(padding = RowsPadding, spacing = 0.dp) {
    rows.forEachIndexed { i, w ->
        if (i > 0) ListDivider()
        val open = canOpen(w.key)
        ListRow(w.title, text = w.text, picture = { IconTile(w.icon, accent = w.accent) }, onClick = if (open) ({ onOpen(w.key) }) else null) {
            if (open) Icon(TkIcons.Forward, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun waiting(s: PortalSummary): List<Waiting> = buildList {
    s.summary.fees?.takeIf { s.modules.fees }?.let { f ->
        val accent = when { f.overdue > 0 -> Accent.Red; f.balance > 0 -> Accent.Gold; else -> Accent.Green }
        val text = when {
            f.overdue > 0 && f.overdue < f.balance -> "${Formats.money(f.overdue)} of it is late"
            f.overdue > 0 -> f.nextDue?.let { "Was due ${Formats.date(it)}" } ?: "Late"
            f.balance > 0 -> f.nextDue?.let { "Until ${Formats.date(it)}" }
            else -> f.lastPaid?.paidOn?.let { "Last paid ${Formats.date(it)}" }
        }
        add(Waiting("fees", TkIcons.Wallet, accent, if (f.balance > 0) "${Formats.money(f.balance)} due" else "Fees are paid", text))
    }
    if (s.modules.homework) {
        val open = s.homeworkDue.filter { it.toDo }
        // The website counts all homework that is not past, also what is done. With a few it can be told apart.
        val (title, next) = when {
            s.homeworkDueCount > s.homeworkDue.size -> "${s.homeworkDueCount} homework due" to s.homeworkDue.firstOrNull()
            open.isEmpty() -> "No homework to do" to null
            else -> "${open.size} homework to do" to open.first()
        }
        add(Waiting("homework", TkIcons.Book, if (next != null) Accent.Gold else Accent.Green, title, next?.let { "${it.title}, ${Formats.due(it.dueOn).lowercaseFirst()}" }))
    }
    s.summary.result?.takeIf { s.modules.exams }?.let { r ->
        add(Waiting("results", TkIcons.Star, Accent.Gold, listOfNotNull(r.exam, r.percentage?.let { Formats.percent(it) }).joinToString(", "), listOfNotNull(r.grade?.let { "Grade $it" }, r.position?.let { "${Formats.nth(it)} in class" }).joinToString(", ").ifBlank { null }))
    }
    val a = s.summary.attendance
    if (a.total > 0) add(
        Waiting(
            "attendance", TkIcons.Attendance, Accent.Green, "${Formats.percent(a.percent)} attendance this month",
            listOfNotNull("${a.present} present", "${a.absent} absent", a.late.takeIf { it > 0 }?.let { "$it late" }, a.leave.takeIf { it > 0 }?.let { "$it on leave" }).joinToString(", "),
        ),
    )
}

internal fun String.lowercaseFirst() = replaceFirstChar { it.lowercase() }
