package store.taleemerp.app.ui.parent

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxHeight
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.AttendanceMonth
import store.taleemerp.core.network.DiaryItem
import store.taleemerp.core.network.ExamResult
import store.taleemerp.core.network.FeesPage
import store.taleemerp.core.network.HomeworkItem
import store.taleemerp.core.network.HomeworkPage
import store.taleemerp.core.network.Invoice
import store.taleemerp.core.network.NoticeItem
import store.taleemerp.core.network.Period
import store.taleemerp.core.network.PortalSummary
import store.taleemerp.core.network.Totals
import store.taleemerp.core.util.Formats
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.remember

/* ------------------------------------------------------------------ Home */

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentHome(res: Resource<PortalSummary>, wide: Boolean, onRefresh: () -> Unit, onOpenTab: (String) -> Unit, onOpen: (Attachment) -> Unit, header: @Composable () -> Unit) {
    val role = store.taleemerp.app.ui.home.LocalUserRole.current
    val me = store.taleemerp.app.ui.home.LocalUserName.current
    ScreenFrame(res, onRefresh, header = {
        store.taleemerp.app.ui.home.GreetingHeader(
            caption = listOfNotNull(res.data?.today?.let { Formats.dayShort(it) }, role).joinToString(" · "),
            title = (if (role == "Student") "Hey" else "Hi") + (me?.let { ", ${it.substringBefore(' ')}" } ?: ""),
            avatarName = if (role == "Student") me else null,
            unread = store.taleemerp.app.ui.home.LocalUnreadNotifications.current > 0,
            onBell = { onOpenTab("notifications") },
        )
        header()
    }) { s ->
        val att = s.summary.attendance
        val c = LocalTaleemColors.current
        // Dark child status card (handoff 2e).
        store.taleemerp.core.designsystem.Hero(Modifier.fillMaxWidth().clickable(enabled = store.taleemerp.app.ui.home.canOpen("attendance")) { onOpenTab("attendance") }, padding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(listOfNotNull(s.child.className, s.child.admissionNo).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = androidx.compose.ui.graphics.Color(0xFFCBD5E1), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(Formats.dayShort(s.today), style = MaterialTheme.typography.bodySmall, color = androidx.compose.ui.graphics.Color(0xFFCBD5E1))
            }
            Text(
                when (att.today) {
                    "present" -> "At school today"
                    "late" -> "Came late today"
                    "absent" -> "Absent today"
                    "leave" -> "On leave today"
                    else -> "Attendance not marked yet"
                },
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                color = androidx.compose.ui.graphics.Color.White,
            )
            val figures = buildList {
                add(Triple(Formats.percent(att.percent), "Attendance", null))
                if (s.modules.exams) add(Triple(s.summary.result?.percentage?.let { Formats.percent(it) } ?: "—", "Last result", null))
                if (s.modules.homework) add(Triple(s.homeworkDueCount.toString(), "Homework due", c.gold.takeIf { s.homeworkDueCount > 0 }))
            }
            // Three across normally; two (or one) per row with large text, so nothing is cut.
            store.taleemerp.core.designsystem.ResponsiveGrid(figures.size, minItemWidth = 92.dp, maxPerRow = 3, spacing = 8.dp) { i, m ->
                val (v, l, col) = figures[i]
                HeroFigure(v, l, col, m)
            }
        }

        if (s.modules.fees) s.summary.fees?.let { f ->
            store.taleemerp.core.designsystem.TCard(onClick = if (store.taleemerp.app.ui.home.canOpen("fees")) ({ onOpenTab("fees") }) else null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val tone = when { f.overdue > 0 -> c.danger to c.dangerBg; f.balance > 0 -> c.warning to c.warningBg; else -> c.success to c.successBg }
                    store.taleemerp.core.designsystem.IconChip(Icons.Outlined.Payments, tone.first, tone.second, size = 40.dp, iconSize = 20.dp)
                    Column(Modifier.weight(1f)) {
                        Text(if (f.balance > 0) "${Formats.money(f.balance)} due" else "Fees paid up", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text(
                            when {
                                f.overdue > 0 -> "${Formats.money(f.overdue)} overdue"
                                f.nextDue != null && f.balance > 0 -> "Due ${Formats.date(f.nextDue)}"
                                f.lastPaid?.paidOn != null -> "Last paid ${Formats.date(f.lastPaid!!.paidOn!!)}"
                                else -> "Vouchers and receipts"
                            },
                            style = MaterialTheme.typography.bodySmall, color = if (f.overdue > 0) c.danger else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (store.taleemerp.app.ui.home.canOpen("fees")) Text("View", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (s.modules.homework) {
            SectionTitle("Homework due (${s.homeworkDueCount})") { if (s.homeworkDueCount > 0 && store.taleemerp.app.ui.home.canOpen("homework")) TextButton(onClick = { onOpenTab("homework") }) { Text("See all") } }
            if (s.homeworkDue.isEmpty()) Text("Nothing due. 🎉", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else s.homeworkDue.take(3).forEach { HomeworkCard(it, onOpen) }
        }

        SectionTitle("Today’s diary") { if (store.taleemerp.app.ui.home.canOpen("diary")) TextButton(onClick = { onOpenTab("diary") }) { Text("Diary") } }
        val todays = s.diary.filter { it.date == s.today }
        if (todays.isEmpty()) Text(if (s.diary.isEmpty()) "Teachers have not written the diary yet." else "Nothing written for today yet. Last entry: ${Formats.dayShort(s.diary.first().date)}.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        else todays.forEach { DiaryCard(it, onOpen) }

        if (s.timetableToday.isNotEmpty()) {
            SectionTitle("Today’s classes")
            InfoCard {
                s.timetableToday.forEachIndexed { i, p ->
                    if (i > 0) HorizontalDivider()
                    PeriodRow(p)
                }
            }
        }

        if (s.modules.notices && s.notices.isNotEmpty()) {
            SectionTitle("Notices") { if (store.taleemerp.app.ui.home.canOpen("notices")) TextButton(onClick = { onOpenTab("notices") }) { Text("See all") } }
            s.notices.forEach { NoticeCard(it, onOpen) }
        }
        Spacer(Modifier.size(8.dp))
    }
}

/** Translucent figure tile inside the child status card. */
@Composable
private fun HeroFigure(value: String, label: String, valueColor: androidx.compose.ui.graphics.Color?, modifier: Modifier) {
    Column(
        modifier.fillMaxHeight().clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.07f)).padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp), color = valueColor ?: androidx.compose.ui.graphics.Color.White)
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium), color = androidx.compose.ui.graphics.Color(0xFFCBD5E1))
    }
}

@Composable
private fun Stat(label: String, value: String, tone: Tone, modifier: Modifier, sub: String? = null, onClick: () -> Unit) {
    InfoCard(modifier, onClick = onClick) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Numbers wrap rather than being cut ("Rs 12,5…" would be misleading).
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = toneColor(tone), maxLines = 2)
        sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
    }
}

@Composable
private fun toneColor(t: Tone) = when (t) {
    Tone.Good -> LocalTaleemColors.current.success
    Tone.Warn -> LocalTaleemColors.current.warning
    Tone.Bad -> MaterialTheme.colorScheme.error
    Tone.Info -> MaterialTheme.colorScheme.primary
    Tone.Muted -> MaterialTheme.colorScheme.onSurface
}

@Composable
private fun PeriodRow(p: Period) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(p.time ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(min = 92.dp))
        Column(Modifier.weight(1f)) {
            Text(p.subject ?: p.period ?: "Period", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            p.teacher?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/* ----------------------------------------------------------------- Diary */

@Composable
fun DiaryCard(d: DiaryItem, onOpen: (Attachment) -> Unit) {
    InfoCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.EditNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(listOfNotNull(d.subject ?: "General", d.title).joinToString(" · "), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        }
        Text(d.body, style = MaterialTheme.typography.bodyMedium)
        d.teacher?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Attachments(d.attachments, onOpen)
    }
}

@Composable
fun DiaryScreen(res: Resource<List<DiaryItem>>, hasMore: Boolean, onRefresh: () -> Unit, onMore: () -> Unit, onOpen: (Attachment) -> Unit, header: @Composable () -> Unit, paging: Paging = Paging(hasMore)) {
    val state = rememberLazyListState()
    LoadMoreNearEnd(state, paging, onMore = onMore)
    val days = remember(res.data) { res.data.orEmpty().groupBy { it.date }.toList() }
    LazyScreenFrame(res, onRefresh, state = state, header = { header() }, empty = { it.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.EditNote, "No diary yet", "What teachers write about each day’s classwork appears here.")
    }) {
        days.forEach { (date, items) ->
            part("day:$date", contentType = "day") { Text(if (date == Formats.today()) "Today" else Formats.dayShort(date), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
            parts(items, "diary:$date", { it.id }, contentType = "diary") { DiaryCard(it, onOpen) }
        }
        showMore(paging, label = "Show older entries", onMore = onMore)
    }
}

/* -------------------------------------------------------------- Homework */

@Composable
fun HomeworkCard(h: HomeworkItem, onOpen: (Attachment) -> Unit, hasDraft: Boolean = false, onHandIn: ((HomeworkItem) -> Unit)? = null, waiting: Boolean = false) {
    var open by rememberSaveable(h.id) { mutableStateOf(false) }
    val days = Formats.daysFromToday(h.dueOn)
    InfoCard(Modifier.animateContentSize(), onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(h.title, style = MaterialTheme.typography.titleSmall, maxLines = if (open) 6 else 2, overflow = TextOverflow.Ellipsis)
                Text("${h.subject ?: "General"} · given ${Formats.dayShort(h.assignedOn)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val sub = h.submission
            if (sub != null) Chip(store.taleemerp.core.util.HandInRules.statusLabel(sub.status), submissionTone(sub.status))
            else when (h.check) {
                "done" -> Chip("Done", Tone.Good)
                "late" -> Chip("Done late", Tone.Warn)
                "not_done" -> Chip("Not done", Tone.Bad)
                else -> Chip(Formats.due(h.dueOn), if (days != null && days < 0) Tone.Muted else if (days != null && days <= 1) Tone.Warn else Tone.Info)
            }
        }
        if (open) {
            h.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Attachments(h.attachments, onOpen)
            h.submission?.let { sub ->
                sub.body?.takeIf { it.isNotBlank() }?.let { Text("Sent: $it", style = MaterialTheme.typography.bodySmall, maxLines = 6, overflow = TextOverflow.Ellipsis) }
                Attachments(sub.attachments, onOpen)
            }
        } else if (!h.description.isNullOrBlank() || h.attachments.isNotEmpty()) {
            Text("Tap for details" + if (h.attachments.isNotEmpty()) " · ${h.attachments.size} file(s)" else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        if (onHandIn != null) SubmissionBlock(h, hasDraft, onHandIn = { onHandIn(h) }, onOpen = onOpen, waiting = waiting)
    }
}

@Composable
fun HomeworkScreen(res: Resource<HomeworkPage>, onRefresh: () -> Unit, onOpen: (Attachment) -> Unit, header: @Composable () -> Unit, pending: Set<Long> = emptySet(), onHandIn: ((HomeworkItem) -> Unit)? = null, waiting: Set<Long> = emptySet()) {
    LazyScreenFrame(res, onRefresh, header = { header() }, empty = { it.upcoming.isEmpty() && it.past.isEmpty() }, emptyContent = {
        NothingHere(Icons.AutoMirrored.Outlined.Assignment, "No homework", "Homework set by teachers appears here.")
    }) { p ->
        part("due-title") {
            SectionTitle("Due")
            if (p.upcoming.isEmpty()) Text("Nothing due.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        parts(p.upcoming, "due", { it.id }) { HomeworkCard(it, onOpen, it.id in pending, onHandIn, it.id in waiting) }
        if (p.past.isNotEmpty()) part("past-title") { SectionTitle("Last 30 days") }
        parts(p.past, "past", { it.id }) { HomeworkCard(it, onOpen, it.id in pending, onHandIn, it.id in waiting) }
    }
}

/* ------------------------------------------------------------ Attendance */

@Composable
fun AttendanceScreen(res: Resource<AttendanceMonth>, month: String, onRefresh: () -> Unit, onShift: (Int) -> Unit, header: @Composable () -> Unit) {
    ScreenFrame(res, onRefresh, header = {
        header()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onShift(-1) }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Previous month") }
            Text(Formats.month(month), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IconButton(onClick = { onShift(1) }, enabled = month < Formats.thisMonth()) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Next month") }
        }
    }) { a ->
        TotalsRow(a.monthTotals)
        CalendarGrid(a)
        Legend()
        a.sessionTotals?.let { t ->
            InfoCard {
                Text("Whole session ${a.session ?: ""}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(Formats.percent(t.percent), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                LinearProgressIndicator(progress = { ((t.percent ?: 0.0) / 100).toFloat() }, modifier = Modifier.fillMaxWidth().clip(CircleShape))
                Text("${t.present} present · ${t.absent} absent · ${t.leave} leave · ${t.late} late", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        a.missedPeriods?.takeIf { it.isNotEmpty() }?.let { missed ->
            SectionTitle("Classes missed this month")
            InfoCard {
                missed.forEach { m -> Text("${Formats.dayShort(m.date)} · ${m.period ?: ""}${m.subject?.let { " · $it" } ?: ""}", style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TotalsRow(t: Totals) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Chip("${Formats.percent(t.percent)} attendance", if ((t.percent ?: 100.0) >= 75) Tone.Good else Tone.Warn)
        Chip("${t.present} present", Tone.Good)
        Chip("${t.absent} absent", Tone.Bad)
        if (t.leave > 0) Chip("${t.leave} leave", Tone.Info)
        if (t.late > 0) Chip("${t.late} late", Tone.Warn)
    }
}

@Composable
private fun CalendarGrid(a: AttendanceMonth) {
    val cells = Formats.monthGrid(a.month)
    val c = LocalTaleemColors.current
    val err = MaterialTheme.colorScheme.error
    val info = LocalTaleemColors.current.blue // leave: blue, so it never looks like present (green)
    InfoCard {
        Row(Modifier.fillMaxWidth()) {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (0 until 7).forEach { i ->
                    val day = week.getOrNull(i)
                    Box(Modifier.weight(1f).aspectRatio(1f).padding(1.dp), contentAlignment = Alignment.Center) {
                        if (day != null) {
                            val ymd = "${a.month}-${day.toString().padStart(2, '0')}"
                            val mark = a.days[ymd]
                            val color = attendanceColor(mark?.status, c, err, info)
                            val isToday = ymd == a.today
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape)
                                    .background(color?.copy(alpha = 0.18f) ?: androidx.compose.ui.graphics.Color.Transparent)
                                    .then(if (isToday) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(day.toString(), style = MaterialTheme.typography.bodySmall, fontWeight = if (mark != null) FontWeight.SemiBold else null, color = color ?: MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf("present" to "Present", "absent" to "Absent", "leave" to "Leave", "late" to "Late").forEach { (k, l) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                val col = attendanceColor(k, LocalTaleemColors.current, MaterialTheme.colorScheme.error, LocalTaleemColors.current.blue)!!
                Box(Modifier.size(10.dp).clip(CircleShape).background(col))
                Text(" $l", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/* --------------------------------------------------------------- Results */

@Composable
fun ResultsScreen(res: Resource<List<ExamResult>>, onRefresh: () -> Unit, header: @Composable () -> Unit) {
    LazyScreenFrame(res, onRefresh, header = { header() }, empty = { it.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.WorkspacePremium, "No results yet", "Results appear here when the school publishes them.")
    }) { list -> parts(list, "exam", { it.examId }) { r -> ResultCard(r, startOpen = r === list.first()) } }
}

@Composable
private fun ResultCard(r: ExamResult, startOpen: Boolean) {
    var open by rememberSaveable(r.examId) { mutableStateOf(startOpen) }
    InfoCard(Modifier.animateContentSize(), onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(r.exam, style = MaterialTheme.typography.titleMedium)
                Text(listOfNotNull(r.session, r.date?.let { Formats.date(it) }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Formats.percent(r.percentage), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    r.grade?.let { Chip("Grade $it", Tone.Info) }
                    r.result?.let { Chip(it.replaceFirstChar { c -> c.uppercase() }, if (it == "fail") Tone.Bad else Tone.Good) }
                }
            }
        }
        r.positionClass?.let { Text("Position in class: $it" + (r.positionSection?.let { s -> " · in section: $s" } ?: ""), style = MaterialTheme.typography.bodySmall) }
        if (open) {
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            r.subjects.forEach { s ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(s.subject, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(
                        when { s.absent -> "Absent"; !s.entered -> "—"; else -> "${fmtNum(s.obtained)}/${fmtNum(s.total)}" },
                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                        color = if (s.pass == false || s.absent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(s.grade ?: "", style = MaterialTheme.typography.labelMedium, modifier = Modifier.widthIn(min = 36.dp), textAlign = TextAlign.End)
                }
            }
            r.obtained?.let { Text("Total ${fmtNum(it)} / ${fmtNum(r.total)}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp)) }
            r.remarks?.let { Text("Remarks: $it", style = MaterialTheme.typography.bodySmall) }
        } else {
            Text("Tap to see subject marks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

private fun fmtNum(d: Double?): String = d?.let { if (it % 1.0 == 0.0) it.toInt().toString() else "%.1f".format(it) } ?: "—"

/* ------------------------------------------------------------------ Fees */

@Composable
fun FeesScreen(res: Resource<FeesPage>, onRefresh: () -> Unit, header: @Composable () -> Unit) {
    LazyScreenFrame(res, onRefresh, header = { header() }) { f ->
        val t = f.totals
        part("balance") { InfoCard {
            Text("Balance due", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(if (t.balance > 0) Formats.money(t.balance) else "Paid up", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                color = if (t.overdue > 0) MaterialTheme.colorScheme.error else if (t.balance > 0) LocalTaleemColors.current.warning else LocalTaleemColors.current.success)
            if (t.overdue > 0) Text("${Formats.money(t.overdue)} is overdue", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            if (t.balance > 0 && t.nextDue != null) Text("Next due date: ${Formats.date(t.nextDue)}", style = MaterialTheme.typography.bodySmall)
            t.lastPaid?.let { Text("Last payment ${Formats.money(it.amount)} on ${Formats.date(it.paidOn)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } }
        part("vouchers-title") {
            SectionTitle("Fee vouchers")
            if (f.invoices.isEmpty()) Text("No fee vouchers yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        parts(f.invoices, "voucher", { it.id }) { InvoiceCard(it) }
        if (f.receipts.isNotEmpty()) part("receipts-title") { SectionTitle("Payments received") }
        cardRows(f.receipts, "receipt", { it.group }) { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(r.receiptNo, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(remember(r) { listOfNotNull(Formats.date(r.paidOn), r.method).joinToString(" · ") }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(remember(r.amount) { Formats.money(r.amount) }, style = MaterialTheme.typography.titleSmall, color = LocalTaleemColors.current.success)
            }
        }
    }
}

@Composable
private fun InvoiceCard(i: Invoice) {
    var open by rememberSaveable(i.id) { mutableStateOf(false) }
    InfoCard(Modifier.animateContentSize(), onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(i.title ?: i.invoiceNo, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${i.invoiceNo}${i.dueDate?.let { " · due ${Formats.date(it)}" } ?: ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Formats.money(i.total), style = MaterialTheme.typography.titleSmall)
                when (i.status) {
                    "paid" -> Chip("Paid", Tone.Good)
                    "overdue" -> Chip("Overdue", Tone.Bad)
                    "partial" -> Chip("Part paid", Tone.Warn)
                    else -> Chip("Unpaid", Tone.Warn)
                }
            }
        }
        if (open) {
            HorizontalDivider()
            i.items.forEach { line ->
                Row(Modifier.fillMaxWidth()) {
                    Text(line.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(Formats.money(line.amount), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (i.paid > 0) Text("Paid ${Formats.money(i.paid)} · balance ${Formats.money(i.balance)}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

/* --------------------------------------------------------------- Notices */

@Composable
fun NoticeCard(n: NoticeItem, onOpen: (Attachment) -> Unit) {
    var open by rememberSaveable(n.id) { mutableStateOf(false) }
    InfoCard(Modifier.animateContentSize(), onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(if (n.isPinned) Icons.Outlined.PushPin else Icons.Outlined.Campaign, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(n.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(Formats.dayShort(n.publishOn), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        n.body?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = if (open) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis) }
        n.attachment?.let { Attachments(listOf(it), onOpen) }
    }
}

@Composable
fun NoticesScreen(res: Resource<List<NoticeItem>>, onRefresh: () -> Unit, onOpen: (Attachment) -> Unit) {
    LazyScreenFrame(res, onRefresh, empty = { it.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.Campaign, "No notices", "School announcements appear here.")
    }) { list -> parts(list, "notice", { it.id }) { NoticeCard(it, onOpen) } }
}

/* ------------------------------------------------------------- Timetable */

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(res: Resource<List<Period>>, onRefresh: () -> Unit, header: @Composable () -> Unit) {
    val today = (java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Karachi")).get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7 + 1
    var day by rememberSaveable { mutableStateOf(today.coerceIn(1, 6)) }
    ScreenFrame(res, onRefresh, header = {
        header()
        PrimaryTabRow(selectedTabIndex = day - 1) {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEachIndexed { i, l -> Tab(selected = day == i + 1, onClick = { day = i + 1 }, text = { Text(l) }) }
        }
    }, empty = { it.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.Schedule, "No timetable", "The school has not published the timetable yet.")
    }) { list ->
        val rows = list.filter { it.day == day }
        if (rows.isEmpty()) Text("No classes on this day.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        else InfoCard { rows.forEachIndexed { i, p -> if (i > 0) HorizontalDivider(); PeriodRow(p) } }
    }
}
