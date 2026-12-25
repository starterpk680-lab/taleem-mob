package store.taleemerp.app.ui.parent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.teacher.dayLabel
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.Lesson
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.SchoolText
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.Selector
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.Timeline
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.rememberMinuteOfDay
import store.taleemerp.core.designsystem.withFreeTime
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.DiaryItem
import store.taleemerp.core.network.NoticeItem
import store.taleemerp.core.network.Period
import store.taleemerp.core.util.Formats

/* ----------------------------------------------------------------- Diary */

@Composable
fun DiaryCard(d: DiaryItem, onOpen: (Attachment) -> Unit) {
    TCard(spacing = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(TkIcons.Diary)
            Column(Modifier.weight(1f)) {
                SchoolText(d.title?.takeIf { it.isNotBlank() } ?: d.subject ?: "General", style = MaterialTheme.typography.titleMedium)
                listOfNotNull(d.subject.takeIf { !d.title.isNullOrBlank() }, d.teacher).joinToString(", ").takeIf { it.isNotBlank() }?.let { SchoolText(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        SchoolText(d.body, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium)
        Attachments(d.attachments, onOpen)
    }
}

@Composable
fun DiaryScreen(res: Resource<List<DiaryItem>>, hasMore: Boolean, onRefresh: () -> Unit, onMore: () -> Unit, onOpen: (Attachment) -> Unit, header: @Composable () -> Unit, paging: Paging = Paging(hasMore)) {
    val state = rememberLazyListState()
    LoadMoreNearEnd(state, paging, onMore = onMore)
    val days = remember(res.data) { res.data.orEmpty().groupBy { it.date }.toList() }
    TitleFrame("Diary", res, onRefresh, state = state, header = { header() }, empty = { it.isEmpty() }, emptyContent = {
        NothingHere(TkIcons.Diary, "No diary yet", "What teachers write about each day’s classwork appears here.")
    }) {
        days.forEach { (date, items) ->
            part("day:$date", contentType = "day") { SectionHeader(dayLabel(date, Formats.today())) }
            parts(items, "diary:$date", { it.id }, contentType = "diary") { DiaryCard(it, onOpen) }
        }
        showMore(paging, label = "Show older entries", onMore = onMore)
    }
}

/* --------------------------------------------------------------- Notices */

/** One notice of the school: its beginning, and all of it after a tap. */
@Composable
internal fun NoticeCard(
    id: Long, title: String, line: String, body: String?, pinned: Boolean, files: List<Attachment>, onOpen: (Attachment) -> Unit,
    pill: Pair<String, PillTone>? = null, onRemove: (() -> Unit)? = null,
) {
    var open by rememberSaveable(id) { mutableStateOf(false) }
    var longer by rememberSaveable(id, body) { mutableStateOf(false) }
    TCard(onClick = if (longer || open) ({ open = !open }) else null, spacing = 8.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(if (pinned) TkIcons.Pin else TkIcons.Megaphone, accent = Accent.Gold)
            Column(Modifier.weight(1f)) {
                SchoolText(title, style = MaterialTheme.typography.titleMedium)
                Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                pill?.let { (text, tone) -> Pill(text, tone, Modifier.padding(top = 4.dp)) }
            }
        }
        if (!body.isNullOrBlank()) SchoolText(body, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, maxLines = if (open) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis, onTextLayout = { if (!open) longer = it.hasVisualOverflow })
        if (longer || open) Text(if (open) "Show less" else "Read all", style = MaterialTheme.typography.labelLarge, color = LocalTaleemColors.current.link)
        Attachments(files, onOpen)
        onRemove?.let { TextButton(onClick = it, modifier = Modifier.align(Alignment.End)) { Text("Remove", color = LocalTaleemColors.current.danger) } }
    }
}

@Composable
internal fun NoticeCard(n: NoticeItem, today: String, onOpen: (Attachment) -> Unit) = NoticeCard(n.id, n.title, dayLabel(n.publishOn, today), n.body, n.isPinned, listOfNotNull(n.attachment), onOpen)

@Composable
fun NoticesScreen(res: Resource<List<NoticeItem>>, onRefresh: () -> Unit, onOpen: (Attachment) -> Unit, header: @Composable () -> Unit = {}) {
    TitleFrame("Notices", res, onRefresh, header = { header() }, empty = { it.isEmpty() }, emptyContent = {
        NothingHere(TkIcons.Megaphone, "No notices", "School announcements appear here.")
    }) { list ->
        val today = Formats.today()
        parts(list, "notice", { it.id }) { NoticeCard(it, today, onOpen) }
    }
}

/* ------------------------------------------------------------- Timetable */

/** "08:00–08:40" as the website sends it → its two times. */
internal fun Period.hours(): Pair<String?, String?> = time.orEmpty().split('–', '-').map { it.trim() }.let { it.getOrNull(0)?.ifBlank { null } to it.getOrNull(1)?.ifBlank { null } }

/** One day of the class's timetable. Only on the day itself are lessons over or running. */
@Composable
internal fun DayLine(periods: List<Period>, today: Boolean, now: Int? = null) {
    val lessons = remember(periods) {
        withFreeTime(periods.map { p ->
            val (from, to) = p.hours()
            Lesson(from, to, p.subject ?: p.period ?: "Period", listOfNotNull(p.teacher, p.room?.takeIf { it.isNotBlank() }?.let { "Room $it" }).joinToString(", ").ifBlank { null })
        })
    }
    Timeline(lessons, now = if (today) now ?: rememberMinuteOfDay().value else NOT_TODAY)
}

/** Before every lesson: the whole day is still to come. */
private const val NOT_TODAY = -1

private val DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** The class's week, one day at a time. It opens on today. */
@Composable
fun TimetableScreen(res: Resource<List<Period>>, onRefresh: () -> Unit, header: @Composable () -> Unit, today: Int = Formats.weekday(), now: Int? = null) {
    // Sunday is there only in a school that teaches on it.
    val days = if (res.data.orEmpty().any { it.day == 7 }) 7 else 6
    var chosen by rememberSaveable { mutableStateOf(today) }
    val day = chosen.coerceIn(1, days)
    TitleFrame("Timetable", res, onRefresh, header = {
        header()
        Selector(DAYS.take(days), day - 1, { chosen = it + 1 })
    }, empty = { it.isEmpty() }, emptyContent = {
        NothingHere(TkIcons.Clock, "No timetable", "The school has not published the timetable yet.")
    }) { list ->
        val rows = list.filter { it.day == day }
        part("day") {
            if (rows.isEmpty()) NothingHere(TkIcons.Calendar, "No classes", "Nothing is on the timetable for this day.")
            else DayLine(rows, today = day == today, now = now)
        }
    }
}
