package store.taleemerp.app.ui.school

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import store.taleemerp.app.ui.parent.Chip
import store.taleemerp.app.ui.parent.InfoCard
import store.taleemerp.app.ui.parent.LazyScreenFrame
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.SectionTitle
import store.taleemerp.app.ui.parent.Tone
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.parts
import store.taleemerp.app.ui.teacher.NoticeStrip
import store.taleemerp.core.data.MarkEntry
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.ResponsiveGrid
import store.taleemerp.core.network.AdminExamsPage
import store.taleemerp.core.network.CertificatesPage
import store.taleemerp.core.network.ChildLibrary
import store.taleemerp.core.network.ClassesPage
import store.taleemerp.core.network.EventsPage
import store.taleemerp.core.network.InventoryPage
import store.taleemerp.core.network.LeaveItem
import store.taleemerp.core.network.LeavePage
import store.taleemerp.core.network.LibraryPage
import store.taleemerp.core.network.MarksSheet
import store.taleemerp.core.network.MarksStudent
import store.taleemerp.core.network.PeriodSheet
import store.taleemerp.core.network.PeriodStudent
import store.taleemerp.core.network.ReportPage
import store.taleemerp.core.network.ReportsIndex
import store.taleemerp.core.network.TeacherExams
import store.taleemerp.core.util.Formats
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

private fun range(from: String?, to: String?): String = when {
    from == null -> ""
    to == null || to == from -> Formats.date(from)
    else -> "${Formats.date(from)} – ${Formats.date(to)}"
}

@Composable
private fun BackRow(title: String, sub: String?, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            sub?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/* ------------------------------------------------------------ Marks */

@Composable
fun TeacherMarksScreen(res: Resource<TeacherExams>, notice: String?, onRefresh: () -> Unit, onOpen: (Long, Long) -> Unit) {
    LazyScreenFrame(res, onRefresh, header = { NoticeStrip(notice) }, empty = { it.exams.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.WorkspacePremium, "No papers to mark", "Exam papers of the subjects you teach appear here.")
    }) { d ->
        part("title") { Text("Marks", style = MaterialTheme.typography.headlineSmall) }
        d.exams.forEachIndexed { x, e ->
            part("exam:$x", contentType = "exam") {
                SectionTitle(e.name) { if (e.published) Chip("Published", Tone.Muted) }
                if (e.from != null) Text(range(e.from, e.to), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            parts(e.papers, "paper:$x", { it.id }, contentType = "paper") { p ->
                InfoCard(onClick = { onOpen(e.id, p.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(listOfNotNull(p.className, p.subject).joinToString(" · "), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Out of ${Formats.number(p.totalMarks)}" + (p.date?.let { " · ${Formats.date(it)}" } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val done = p.students > 0 && p.entered >= p.students
                        Chip("${p.entered}/${p.students}", if (done) Tone.Good else if (p.entered > 0) Tone.Warn else Tone.Muted)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarksEntryScreen(res: Resource<MarksSheet>, ui: MarksUi, notice: String?, onBack: () -> Unit, onRefresh: () -> Unit, onMark: (Long, String) -> Unit, onAbsent: (Long, Boolean) -> Unit, onSave: () -> Unit) {
    LazyScreenFrame(res, onRefresh, header = {
        BackRow(res.data?.let { listOfNotNull(it.paper.className, it.paper.subject).joinToString(" · ") } ?: "Marks", res.data?.exam?.name, onBack)
        NoticeStrip(notice)
    }) { d ->
        val locked = d.exam.published
        part("about") { Text(
            if (locked) "Results are published, so marks are locked. Ask the office to unpublish to change them."
            else "Out of ${Formats.number(d.paper.totalMarks)}" + (d.paper.passMarks?.let { " · pass ${Formats.number(it)}" } ?: "") + ". Leave blank if not checked yet.",
            style = MaterialTheme.typography.bodyMedium, color = if (locked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        ) }
        val outOf = "/ ${Formats.number(d.paper.totalMarks)}"
        if (d.students.isEmpty()) part("none") { InfoCard {} }
        // The paper is part of the key, so what was typed for one paper never shows up in another.
        cardRows(d.students, "mark:${ui.paper}", { it.id }, contentType = "mark") { s ->
            MarkRow(s, ui.edits[s.id], locked, outOf, { onMark(s.id, it) }) { onAbsent(s.id, it) }
        }
        part("save") {
            ui.save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (ui.save.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (!locked) Button(onClick = onSave, enabled = ui.edits.isNotEmpty() && !ui.save.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(if (ui.edits.isEmpty()) "No changes" else "Save ${ui.edits.size} ${if (ui.edits.size == 1) "mark" else "marks"}")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarkRow(s: MarksStudent, e: MarkEntry?, locked: Boolean, outOf: String, onMark: (String) -> Unit, onAbsent: (Boolean) -> Unit) {
    val absent = e?.absent ?: s.isAbsent
    // Saved with the row, so a typed mark is still there after scrolling away and back.
    var text by rememberSaveable { mutableStateOf(s.marks?.let { Formats.number(it) }.orEmpty()) }
    // Name on its own line (never squeezed, even with large text); marks and Absent below.
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(s.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        listOfNotNull(s.rollNo?.let { "Roll $it" }, s.section?.let { "Section $it" }).joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
            Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // Wraps as whole pieces on narrow screens (never splits "Absent").
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = if (absent) "" else text,
                onValueChange = { v -> text = v; onMark(v) },
                enabled = !locked && !absent, singleLine = true, placeholder = { Text(if (absent) "A" else "–") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
                modifier = Modifier.widthIn(min = 88.dp, max = 120.dp).semantics { contentDescription = "Marks for ${s.name}" },
            )
            Text(outOf, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, softWrap = false)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = absent, enabled = !locked, onCheckedChange = { onAbsent(it); if (!it) text = "" })
                Text("Absent", style = MaterialTheme.typography.labelLarge, softWrap = false, maxLines = 1)
            }
        }
    }
}

/* ------------------------------------------------------------ Period attendance */

private val STATUSES = listOf("present", "absent", "late", "leave")
private val WITHOUT_LATE = STATUSES - "late"
private fun label(s: String) = s.replaceFirstChar { it.uppercase() }

@Composable
fun PeriodRegisterScreen(res: Resource<PeriodSheet>, ui: PeriodUi, onBack: () -> Unit, onRefresh: () -> Unit, onMark: (Long, String) -> Unit, onRest: () -> Unit, onSave: () -> Unit) {
    LazyScreenFrame(res, onRefresh, header = {
        BackRow(res.data?.section?.label ?: "Period attendance", res.data?.period?.let { listOfNotNull(it.name, it.time, it.subject).joinToString(" · ") }, onBack)
    }) { d ->
        val statuses = if (d.allowLate) STATUSES else WITHOUT_LATE
        part("about") {
            d.sheet?.let { Text("Taken by ${it.by.orEmpty()} — you can correct it today.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (!d.canMark) Text("Only the teacher of this period can mark it.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            if (d.canMark) OutlinedButton(onClick = onRest, modifier = Modifier.heightIn(min = 48.dp)) { Text("Everyone else present") }
        }
        if (d.students.isEmpty()) part("none") { InfoCard {} }
        cardRows(d.students, "student", { it.id }) { s -> PeriodMarkRow(s, ui.marks[s.id], statuses, d.canMark) { onMark(s.id, it) } }
        part("save") {
            ui.save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (ui.save.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (d.canMark) Button(onClick = onSave, enabled = !ui.save.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Save attendance") }
        }
    }
}

@Composable
private fun PeriodMarkRow(s: PeriodStudent, mark: String?, statuses: List<String>, canMark: Boolean, onMark: (String) -> Unit) {
    val c = LocalTaleemColors.current
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(s.rollNo?.toString() ?: "—", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(min = 28.dp))
            Text(s.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            s.daily?.let { Chip("Day: ${label(it)}", if (it == "absent") Tone.Bad else Tone.Muted) }
        }
        ResponsiveGrid(statuses.size, minItemWidth = 76.dp, maxPerRow = 4, spacing = 6.dp) { idx, m ->
            val st = statuses[idx]
            val color = when (st) { "present" -> c.success; "absent" -> MaterialTheme.colorScheme.error; "late" -> c.warning; else -> MaterialTheme.colorScheme.tertiary }
            val on = mark == st
            Surface(
                onClick = { if (canMark) onMark(st) }, enabled = canMark, shape = MaterialTheme.shapes.small,
                color = if (on) color else color.copy(alpha = 0.08f), contentColor = if (on) MaterialTheme.colorScheme.surface else color,
                border = if (on) null else androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.35f)),
                modifier = m.heightIn(min = 44.dp).semantics { contentDescription = "${s.name}: ${label(st)}"; role = Role.RadioButton; selected = on },
            ) {
                Text(label(st), style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 10.dp))
            }
        }
    }
}

/* ------------------------------------------------------------ Leave */

private fun leaveTone(s: String) = when (s) { "approved" -> Tone.Good; "rejected" -> Tone.Bad; "cancelled" -> Tone.Muted; else -> Tone.Warn }

@Composable
fun LeaveScreen(res: Resource<LeavePage>, notice: String?, onRefresh: () -> Unit, onNew: () -> Unit, onDecide: (Long, Boolean, String?) -> Unit, onCancel: (Long) -> Unit) {
    LazyScreenFrame(res, onRefresh, header = { NoticeStrip(notice) }) { d ->
        part("about") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Leave", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                if (d.can.apply && d.me != null) Button(onClick = onNew, modifier = Modifier.heightIn(min = 48.dp)) { Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Text(" Apply") }
            }
            d.me?.balance?.takeIf { it.isNotEmpty() }?.let { bal ->
                SectionTitle("Your balance this year")
                InfoCard {
                    bal.forEach { b ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(b.type, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text(if (b.allowed > 0) "${Formats.number(b.remaining)} of ${Formats.number(b.allowed)} left" else "${Formats.number(b.used)} used", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            if (d.can.approve && d.pendingCount > 0) Chip("${d.pendingCount} waiting for your decision", Tone.Warn)
            if (d.items.isEmpty()) NothingHere(Icons.Outlined.EventBusy, "No leave this year", if (d.can.apply) "Tap Apply to ask for leave." else "Leave applications appear here.")
        }
        parts(d.items, "leave", { it.id }) { l -> LeaveCard(l, d.can.approve, onDecide, onCancel) }
    }
}

@Composable
private fun LeaveCard(l: LeaveItem, approver: Boolean, onDecide: (Long, Boolean, String?) -> Unit, onCancel: (Long) -> Unit) {
    var rejecting by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf("") }
    InfoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (l.mine) (l.type ?: "Leave") else "${l.employee?.name.orEmpty()} · ${l.type.orEmpty()}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(range(l.from, l.to) + " · ${Formats.number(l.days)} ${if (l.days == 1.0) "day" else "days"}" + if (l.halfDay) " (half day)" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Chip(label(l.status), leaveTone(l.status))
        }
        l.reason?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        l.decisionNote?.let { Text("${l.decidedBy ?: "Office"}: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (l.status == "pending") {
            if (approver && !l.mine) {
                if (rejecting) {
                    OutlinedTextField(note, { note = it.take(255) }, label = { Text("Reason for rejecting") }, modifier = Modifier.fillMaxWidth())
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onDecide(l.id, false, note) }, enabled = note.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp)) { Text("Reject") }
                        TextButton(onClick = { rejecting = false }) { Text("Back") }
                    }
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onDecide(l.id, true, null) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Approve") }
                        OutlinedButton(onClick = { rejecting = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Reject") }
                    }
                }
            } else if (l.mine) {
                TextButton(onClick = { onCancel(l.id) }) { Text("Cancel application", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LeaveFormSheet(f: LeaveForm, page: LeavePage?, onChange: ((LeaveForm) -> LeaveForm) -> Unit, onSave: () -> Unit, onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Apply for leave", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text("Type", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                page?.types?.filter { it.isActive }?.forEach { t ->
                    androidx.compose.material3.FilterChip(selected = f.typeId == t.id, onClick = { onChange { it.copy(typeId = t.id) } }, label = { Text(t.name + if (!t.isPaid) " (unpaid)" else "") })
                }
            }
            DateButton("First day", f.from) { v -> onChange { it.copy(from = v, to = if (it.to < v) v else it.to) } }
            if (!f.halfDay) DateButton("Last day", f.to) { v -> onChange { it.copy(to = v) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(f.halfDay, { v -> onChange { it.copy(halfDay = v) } })
                Text("Half day")
            }
            OutlinedTextField(f.reason, { v -> onChange { it.copy(reason = v.take(500)) } }, label = { Text("Reason") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            f.save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (f.save.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Button(onClick = onSave, enabled = !f.save.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Send application") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateButton(label: String, value: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(18.dp))
        Text("  $label: ${Formats.date(value)}", modifier = Modifier.weight(1f))
    }
    if (open) {
        val fmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).apply { timeZone = TimeZone.getTimeZone("UTC") } }
        val state = rememberDatePickerState(initialSelectedDateMillis = fmt.parse(value)?.time)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { onPick(fmt.format(java.util.Date(it))) }; open = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

/* ------------------------------------------------------------ Calendar */

private fun eventTone(type: String) = when (type) { "holiday" -> Tone.Good; "ptm", "meeting" -> Tone.Info; "sports" -> Tone.Warn; else -> Tone.Muted }

@Composable
fun CalendarScreen(res: Resource<EventsPage>, month: String, onRefresh: () -> Unit, onShift: (Int) -> Unit) {
    LazyScreenFrame(res, onRefresh, header = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onShift(-1) }) { Icon(Icons.Outlined.ChevronLeft, "Previous month") }
            Text(Formats.month(month), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IconButton(onClick = { onShift(1) }) { Icon(Icons.Outlined.ChevronRight, "Next month") }
        }
    }, empty = { it.events.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.CalendarMonth, "Nothing this month", "Holidays, events and meetings appear here.")
    }) { d ->
        parts(d.events, "event", { it.id }) { e ->
            InfoCard {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.widthIn(min = 52.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(e.startsOn.takeLast(2).trimStart('0'), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(Formats.dayShort(e.startsOn).substringBefore(','), style = MaterialTheme.typography.labelSmall)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(e.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(listOfNotNull(range(e.startsOn, e.endsOn).takeIf { e.endsOn != e.startsOn }, listOfNotNull(e.startTime, e.endTime).joinToString("–").ifBlank { null }, e.location).joinToString(" · ").ifBlank { Formats.date(e.startsOn) }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        e.description?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        Chip(d.types[e.type] ?: label(e.type), eventTone(e.type))
                    }
                }
            }
        }
    }
}

/* ------------------------------------------------------------ Library */

@Composable
fun ChildLibraryScreen(res: Resource<ChildLibrary>, header: @Composable () -> Unit, onRefresh: () -> Unit) {
    LazyScreenFrame(res, onRefresh, header = { header() }, empty = { it.data.isEmpty() }, emptyContent = {
        NothingHere(Icons.AutoMirrored.Outlined.MenuBook, "No library books", "Books borrowed from the school library appear here with their return date.")
    }) { d ->
        part("title") { Text("Library", style = MaterialTheme.typography.headlineSmall) }
        parts(d.data, "book", { it.id }) { b ->
            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(b.title.orEmpty(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        b.author?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        Text(if (b.returnedOn != null) "Returned ${Formats.date(b.returnedOn)}" else "Return by ${Formats.date(b.dueOn)}", style = MaterialTheme.typography.bodySmall)
                    }
                    when {
                        b.returnedOn != null -> Chip("Returned", Tone.Muted)
                        b.overdue -> Chip("Overdue", Tone.Bad)
                        else -> Chip("With child", Tone.Info)
                    }
                }
                if (b.fine > 0) Text("Fine Rs ${Formats.number(b.fine)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
fun LibraryDeskScreen(res: Resource<LibraryPage>, search: String, notice: String?, onSearch: (String) -> Unit, onRefresh: () -> Unit, onIssue: (store.taleemerp.core.network.LibraryBookRow) -> Unit, onReturn: (Long) -> Unit) {
    LazyScreenFrame(res, onRefresh, header = {
        NoticeStrip(notice)
        Text("Library", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(search, onSearch, singleLine = true, leadingIcon = { Icon(Icons.Outlined.Search, null) }, placeholder = { Text("Book title or author") }, modifier = Modifier.fillMaxWidth())
    }) { d ->
        part("stats") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("${d.stats.out} issued", Tone.Info)
                if (d.stats.overdue > 0) Chip("${d.stats.overdue} overdue", Tone.Bad)
                Chip("${d.stats.titles} titles", Tone.Muted)
            }
        }
        if (d.issues.isNotEmpty()) part("out-title") { SectionTitle("Books out now") }
        cardRows(d.issues, "out", { it.id }) { x ->
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(x.book.orEmpty(), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    val line = remember(x) { "${x.borrower.orEmpty()} · due ${Formats.date(x.dueOn)}" + if (x.fine > 0) " · fine Rs ${Formats.number(x.fine)}" else "" }
                    Text(line, style = MaterialTheme.typography.bodySmall, color = if (x.overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (d.can.issue) TextButton(onClick = { onReturn(x.id) }) { Text("Returned") }
            }
        }
        part("books-title") {
            SectionTitle("Books")
            if (d.books.data.isEmpty()) Text("No books found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        parts(d.books.data, "book", { it.id }) { b ->
            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(b.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(listOfNotNull(b.author, b.accessionNo?.let { "No. $it" }, "${b.available} of ${b.copies} on shelf").joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (d.can.issue && b.available > 0) OutlinedButton(onClick = { onIssue(b) }, modifier = Modifier.heightIn(min = 44.dp)) { Text("Issue") }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueSheet(ui: IssueUi, onQuery: (String) -> Unit, onPick: (store.taleemerp.core.network.Borrower) -> Unit, onDue: (String) -> Unit, onSave: () -> Unit, onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Issue “${ui.book.title}”", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(ui.query, onQuery, singleLine = true, label = { Text("Student or staff name") }, modifier = Modifier.fillMaxWidth())
            ui.found.forEach { b ->
                Surface(onClick = { onPick(b) }, shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(b.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        b.detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
            DateButton("Return by", ui.due, onDue)
            ui.save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Button(onClick = onSave, enabled = ui.who != null && !ui.save.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(ui.who?.let { "Issue to ${it.name}" } ?: "Choose who takes it") }
        }
    }
}

/* ------------------------------------------------------------ Owner views */

@Composable
fun CertificatesScreen(res: Resource<CertificatesPage>, onRefresh: () -> Unit) {
    LazyScreenFrame(res, onRefresh, empty = { it.issued.data.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.WorkspacePremium, "No certificates yet", "Certificates issued on the website appear here.")
    }) { d ->
        part("title") {
            Text("Certificates", style = MaterialTheme.typography.headlineSmall)
            Text("Issuing and printing stay on the website.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        parts(d.issued.data, "certificate", { it.id }) { c ->
            InfoCard {
                Text(c.title.orEmpty(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(listOfNotNull(c.student, c.serialNo?.let { "No. $it" }, c.issuedOn?.let { Formats.date(it) }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun InventoryScreen(res: Resource<InventoryPage>, onRefresh: () -> Unit) {
    val groups = remember(res.data) { res.data?.items.orEmpty().groupBy { it.category ?: "Other" }.toList() }
    LazyScreenFrame(res, onRefresh, empty = { it.items.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.Inventory2, "No items", "Stock items added on the website appear here.")
    }) { d ->
        part("title") {
            Text("Inventory", style = MaterialTheme.typography.headlineSmall)
            if (d.lowCount > 0) Chip("${d.lowCount} running low", Tone.Warn)
        }
        groups.forEach { (cat, items) ->
            part("group:$cat", contentType = "group") { SectionTitle(cat) }
            cardRows(items, "item:$cat", { it.id }, contentType = "item") {
                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(it.name, style = MaterialTheme.typography.bodyLarge)
                        it.location?.let { l -> Text(l, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    Text("${Formats.number(it.stock)} ${it.unit.orEmpty()}".trim(), style = MaterialTheme.typography.labelLarge, color = if (it.low) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
fun ClassesScreen(res: Resource<ClassesPage>, onRefresh: () -> Unit) {
    LazyScreenFrame(res, onRefresh, empty = { it.classes.isEmpty() }, emptyContent = {
        NothingHere(Icons.AutoMirrored.Outlined.MenuBook, "No classes", "Classes and sections set up on the website appear here.")
    }) { d ->
        part("title") { Text("Classes", style = MaterialTheme.typography.headlineSmall) }
        parts(d.classes, "class", { it.id }) { c ->
            InfoCard {
                Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                c.sections.forEach { s ->
                    Text("Section ${s.name}" + (s.classTeacher?.let { " · $it" } ?: " · no class teacher") + (s.room?.let { " · Room $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun AdminExamsScreen(res: Resource<AdminExamsPage>, onRefresh: () -> Unit, onOpen: ((Long) -> Unit)? = null) {
    LazyScreenFrame(res, onRefresh, empty = { it.exams.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.WorkspacePremium, "No exams this session", "Exams created on the website appear here.")
    }) { d ->
        part("title") {
            Text("Exams", style = MaterialTheme.typography.headlineSmall)
            if (onOpen != null) Text("Tap an exam to work out and publish its results.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        parts(d.exams, "exam", { it.id }) { e ->
            InfoCard(onClick = onOpen?.let { { it(e.id) } }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(e.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(listOfNotNull(e.typeLabel, range(e.startDate, e.endDate).ifBlank { null }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${e.papers} papers · ${e.marksEntered} marks entered · ${e.results} results", style = MaterialTheme.typography.bodySmall)
                    }
                    Chip(if (e.publishedAt != null) "Published" else "Not published", if (e.publishedAt != null) Tone.Good else Tone.Muted)
                }
            }
        }
    }
}

@Composable
fun ReportsScreen(res: Resource<ReportsIndex>, onRefresh: () -> Unit, onOpen: (String) -> Unit) {
    LazyScreenFrame(res, onRefresh, empty = { it.groups.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.BarChart, "No reports", "Reports you are allowed to see appear here.")
    }) { d ->
        part("title") {
            Text("Reports", style = MaterialTheme.typography.headlineSmall)
            Text("Download PDF or Excel from the website.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        d.groups.forEachIndexed { x, g ->
            part("group:$x", contentType = "group") { SectionTitle(g.label) }
            parts(g.reports, "report:$x", { it.key }, contentType = "report") { r ->
                InfoCard(onClick = { onOpen(r.key) }) {
                    Text(r.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    r.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }
}

private fun cell(o: JsonObject?, key: String, type: String): String {
    val p = o?.get(key) as? JsonPrimitive ?: return ""
    val raw = p.contentOrNull ?: return ""
    return when (type) {
        "money" -> raw.toDoubleOrNull()?.let { "Rs " + String.format(Locale.ENGLISH, "%,.0f", it) } ?: raw
        "percent" -> raw.toDoubleOrNull()?.let { Formats.number(it) + "%" } ?: raw
        "number" -> raw.toDoubleOrNull()?.let { Formats.number(it) } ?: raw
        "date" -> Formats.date(raw).ifBlank { raw }
        else -> raw
    }
}

/** A report ready to draw: the text of every cell and how wide each column is. */
@androidx.compose.runtime.Immutable
class ReportTable(val columns: List<store.taleemerp.core.network.ReportColumn>, val widths: List<androidx.compose.ui.unit.Dp>, val rows: List<List<String>>, val hasTotals: Boolean)

/** Works out the whole table. A long report has thousands of cells, so the view model does this off the main thread. */
fun reportTable(d: ReportPage): ReportTable {
    val cols = d.result.columns
    val rows = (d.result.rows + listOfNotNull(d.result.totals)).map { r -> cols.map { c -> cell(r, c.key, c.type) } }
    // Each column as wide as its longest value (within limits), so short columns do not push numbers off screen.
    val widths = cols.mapIndexed { i, c -> (maxOf(c.label.length, rows.maxOfOrNull { it[i].length } ?: 0) * 9 + 20).coerceIn(56, 200).dp }
    return ReportTable(cols, widths, rows, d.result.totals != null)
}

/** Any report as a scrollable table (wide reports scroll sideways). Only the rows on screen are built. */
@Composable
fun ReportScreen(res: Resource<ReportPage>, onBack: () -> Unit, onRefresh: () -> Unit, prepared: ReportTable? = null) {
    val page = res.data
    val table = prepared ?: remember(page) { page?.let(::reportTable) }
    val sideways = rememberScrollState()
    LazyScreenFrame(res, onRefresh, header = { BackRow(res.data?.report?.title ?: "Report", res.data?.report?.description, onBack) }, empty = { it.result.rows.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.BarChart, "Nothing to show", "There is no data for this report yet.")
    }) { d ->
        if (table != null) {
            // Row 0 is the headings; all rows share one sideways position, so the table moves as one.
            cardRows(List(table.rows.size + 1) { it }, "row", { it }, between = 0.dp, divider = {}) { i ->
                Column(Modifier.horizontalScroll(sideways)) {
                    if (i == 0) {
                        ReportLine(table, table.columns.map { it.label }, MaterialTheme.typography.labelLarge, FontWeight.SemiBold)
                        HorizontalDivider()
                    } else {
                        ReportLine(table, table.rows[i - 1], MaterialTheme.typography.bodyMedium, if (table.hasTotals && i == table.rows.size) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }
        d.result.note?.let { note -> part("note") { Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
    }
}

@Composable
private fun ReportLine(t: ReportTable, cells: List<String>, style: androidx.compose.ui.text.TextStyle, weight: FontWeight) {
    Row {
        t.columns.forEachIndexed { i, c ->
            Text(cells[i], style = style, fontWeight = weight, textAlign = if (c.type == "text" || c.type == "date") TextAlign.Start else TextAlign.End, modifier = Modifier.width(t.widths[i]).padding(6.dp))
        }
    }
}
