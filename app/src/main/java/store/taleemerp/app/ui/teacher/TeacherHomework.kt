package store.taleemerp.app.ui.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import store.taleemerp.app.ui.motion.AppSheet
import store.taleemerp.app.ui.parent.Attachments
import store.taleemerp.app.ui.parent.Chip
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.submissionTone
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.data.HomeworkDraft
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.FieldLabel
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Mark
import store.taleemerp.core.designsystem.MarkKind
import store.taleemerp.core.designsystem.MarkTrack
import store.taleemerp.core.designsystem.Meter
import store.taleemerp.core.designsystem.PageWithBar
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SchoolText
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.Selector
import store.taleemerp.core.designsystem.SmallAction
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TextInput
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.designsystem.ticking
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.CheckData
import store.taleemerp.core.network.CheckStudent
import store.taleemerp.core.network.TeacherHomework
import store.taleemerp.core.network.TeacherOptions
import store.taleemerp.core.util.Formats
import store.taleemerp.core.util.HandInRules

/* ------------------------------------------------------------ List */

/** Homework of the last two weeks and what is still due. How many children the class has is not sent with it, so there is no "of 34". */
@Composable
fun TeacherHomeworkScreen(
    res: Resource<List<TeacherHomework>>,
    canSet: Boolean,
    notice: Told?,
    onRefresh: () -> Unit,
    onNew: () -> Unit,
    onCheck: (Long) -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val classes = remember(res.data) { res.data.orEmpty().mapNotNull { it.group }.distinct().sorted() }
    val group = chosen?.takeIf { it in classes }
    val today = Formats.today()
    PageWithBar(if (canSet) ({ PrimaryButton("Set homework", onNew, Modifier.weight(1f)) }) else null) {
        TitleFrame(
            "Homework", res, onRefresh,
            header = if (notice == null && classes.size < 2) null else ({
                NoticeStrip(notice)
                if (classes.size > 1) Selector(listOf("All") + classes, classes.indexOf(group) + 1, { chosen = classes.getOrNull(it - 1) })
            }),
            empty = { it.isEmpty() },
            emptyContent = { NothingHere(TkIcons.Book, "No homework", "Homework you set for your classes appears here.") },
        ) { all ->
            val items = if (group == null) all else all.filter { it.group == group }
            val (due, earlier) = items.partition { it.dueOn >= today }
            if (due.isEmpty()) part("nothing-due") { Text("Nothing is due.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            // What is due first stands first.
            cardRows(due.sortedBy { it.dueOn }, "due", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { HomeworkRow(it, today) { onCheck(it.id) } }
            if (earlier.isNotEmpty()) part("earlier-title") { SectionHeader("Earlier") }
            cardRows(earlier, "earlier", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { HomeworkRow(it, today) { onCheck(it.id) } }
        }
    }
}

/** "Class 5 A", or only the class when it is for all sections. */
private val TeacherHomework.group: String? get() = className?.let { c -> section?.let { "$c $it" } ?: c }

@Composable
private fun HomeworkRow(h: TeacherHomework, today: String, onOpen: () -> Unit) {
    val counts = listOfNotNull(
        if (h.submissionType != "none") "${h.handedIn} handed in" else null,
        if (h.waiting > 0) "${h.waiting} to check" else null,
        if (h.done > 0) "${h.done} done" else null,
    ).joinToString(", ")
    ListRow(
        h.title, text = listOfNotNull(h.subject, h.group, dueLabel(h.dueOn, today)).joinToString(", "), onClick = onOpen,
        picture = { IconTile(TkIcons.Book, accent = if (h.waiting > 0) Accent.Gold else Accent.Green) },
        under = if (counts.isEmpty()) null else ({ Text(counts, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface) }),
    ) { if (h.waiting > 0) SmallAction("Check", onOpen) }
}

/** "due tomorrow", "due 10 Dec". */
private fun dueLabel(day: String, today: String) = "due " + dayLabel(day, today).let { if (',' in it) Formats.dayMonth(day) else it.lowercase() }

/* ------------------------------------------------------------ Check (roster + hand-ins) */

private val CHECKS = listOf(Mark("done", "Done", "Done", MarkKind.Good), Mark("late", "Late", "Late", MarkKind.Warn), Mark("not_done", "Not\u00A0done", "Not done", MarkKind.Bad))
private val FILTERS = listOf("all" to "All", "check" to "To check", "missing" to "Not handed in")

/** One homework: how many handed in, then every student with Done / Late / Not done. The save button comes with the first mark. */
@Composable
fun CheckScreen(
    res: Resource<CheckData>,
    edits: Map<Long, String?>,
    save: SaveState,
    notice: Told?,
    canManage: Boolean,
    onRefresh: () -> Unit,
    onMark: (Long, String?) -> Unit,
    onSave: () -> Unit,
    onReview: (CheckStudent) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpen: (Attachment) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf("all") }
    var confirm by remember { mutableStateOf(false) }
    val shown = remember(res.data, filter) {
        res.data?.students.orEmpty().filter { s ->
            when (filter) {
                "check" -> s.submission?.awaitingReview == true
                "missing" -> s.submission == null
                else -> true
            }
        }
    }
    PageWithBar(if (edits.isEmpty()) null else ({
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            PrimaryButton("Save ${edits.size} ${if (edits.size == 1) "mark" else "marks"}", onSave, Modifier.fillMaxWidth(), loading = save.saving)
        }
    })) {
        TitleFrame("Check homework", res, onRefresh, header = if (notice != null) ({ NoticeStrip(notice) }) else null) { data ->
            val h = data.homework
            part("about") {
                TCard(spacing = 8.dp) {
                    SchoolText(h.title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge)
                    Text(listOfNotNull(h.subject, h.className?.let { c -> h.section?.let { "$c $it" } ?: c }, dueLabel(h.dueOn, Formats.today())).joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    h.description?.takeIf { it.isNotBlank() }?.let { SchoolText(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium) }
                    Attachments(h.attachments, onOpen)
                    if (h.submissionType != "none" && data.students.isNotEmpty()) {
                        val c = data.counts
                        Meter(c.total.toFloat() / data.students.size, Modifier.padding(top = 4.dp))
                        Text(
                            listOfNotNull("${c.total} of ${data.students.size} handed in", "${c.waiting} to check".takeIf { c.waiting > 0 }, "${c.returned} sent back".takeIf { c.returned > 0 }, "${c.completed} done".takeIf { c.completed > 0 }).joinToString(", "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (canManage) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoftButton(onClick = onEdit, modifier = Modifier.heightIn(min = Dimens.Touch)) { Text("Edit") }
                        TextButton(onClick = { confirm = true }, modifier = Modifier.heightIn(min = Dimens.Touch)) { Text("Remove", color = LocalTaleemColors.current.danger) }
                    }
                }
            }
            if (h.submissionType != "none") part("filter") { Selector(FILTERS.map { it.second }, FILTERS.indexOfFirst { it.first == filter }, { filter = FILTERS[it].first }) }
            if (shown.isEmpty()) part("nobody") { Text(if (filter == "check") "Nothing left to check." else if (filter == "missing") "Everybody has handed in." else "No students in this class.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            cardRows(shown, "student", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { s ->
                CheckRow(s, if (edits.containsKey(s.id)) edits[s.id] else s.status, data.canCheck, save.saving, { onReview(s) }) { onMark(s.id, it) }
            }
        }
    }
    if (confirm) ConfirmBox("Remove this homework?", "Parents will no longer see it, and its hand-ins are removed too.", "Remove", onConfirm = { confirm = false; onDelete() }, onDismiss = { confirm = false })
}

@Composable
private fun CheckRow(s: CheckStudent, current: String?, canCheck: Boolean, saving: Boolean, onReview: () -> Unit, onMark: (String?) -> Unit) {
    val sub = s.submission
    Column {
        ListRow(
            s.name, picture = { RollNo(s.rollNo) }, onClick = if (sub != null) onReview else null,
            text = sub?.let { listOfNotNull(HandInRules.statusLabel(it.status), "late".takeIf { _ -> it.late }).joinToString(", ") },
        ) { if (sub != null) { if (sub.awaitingReview && canCheck) SmallAction("Check", onReview) else Text("View", style = MaterialTheme.typography.labelMedium, color = LocalTaleemColors.current.link) } }
        // A second tap on the same mark takes it away again.
        if (canCheck) MarkTrack(CHECKS, current, s.name, { onMark(if (current == it) null else it) }, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), enabled = !saving, fill = true)
    }
}

/* ------------------------------------------------------------ Review one hand-in */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewSheet(review: ReviewUi?, canCheck: Boolean, onFeedback: (String) -> Unit, onDecide: (Boolean) -> Unit, onOpen: (Attachment) -> Unit, onClose: () -> Unit) {
    AppSheet(review, onClose, locked = review?.save?.saving == true) { ui ->
        ReviewForm(ui, canCheck, onFeedback, onDecide, onOpen)
    }
}

@Composable
fun ReviewForm(ui: ReviewUi, canCheck: Boolean, onFeedback: (String) -> Unit, onDecide: (Boolean) -> Unit, onOpen: (Attachment) -> Unit) {
    val sub = ui.student.submission ?: return
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(ui.student.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Chip(HandInRules.statusLabel(sub.status), submissionTone(sub.status))
        }
        Text(listOfNotNull("Version ${sub.version}", sub.by?.let { "sent by $it" }, Formats.isoMillis(sub.submittedAt)?.let { Formats.ago(it) }, if (sub.late) "after the due date" else null).joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        sub.body?.takeIf { it.isNotBlank() }?.let {
            Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth()) { SchoolText(it, Modifier.fillMaxWidth().padding(12.dp), style = MaterialTheme.typography.bodyMedium) }
        }
        Attachments(sub.attachments, onOpen)
        if (sub.history.size > 1) {
            Text("History", style = MaterialTheme.typography.labelLarge)
            sub.history.forEach { e ->
                Text(
                    listOfNotNull(
                        when (e.action) { "submitted" -> "Handed in"; "resubmitted" -> "Handed in again"; "returned" -> "Returned"; else -> "Marked complete" },
                        e.by, Formats.isoMillis(e.at)?.let { Formats.ago(it) },
                    ).joinToString(" · ") + (e.note?.let { "\n$it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall, maxLines = 6, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (canCheck) {
            TextInput(ui.feedback, { if (!ui.save.saving) onFeedback(it) }, "Note for the family", placeholder = "Good work, or what to redo", error = ui.save.error, singleLine = false)
            PrimaryButton("Mark complete", { onDecide(true) }, Modifier.fillMaxWidth(), loading = ui.save.saving, enabled = !ui.save.saving && sub.status != "completed")
            if (sub.status != "returned") SoftButton(onClick = { onDecide(false) }, enabled = !ui.save.saving, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Text("Return for correction") }
        }
    }
}

/* ------------------------------------------------------------ Set / edit homework */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeworkEditorSheet(vm: TeacherViewModel, editor: HomeworkEditor?, options: TeacherOptions?) {
    AppSheet(editor, vm::closeHomework, locked = editor?.save?.saving == true) { ed ->
        HomeworkEditorForm(ed, options, vm::updateHomework, { enabled -> AttachButtons(enabled, vm::cameraTarget, vm::addHomeworkCamera, vm::addHomeworkPhotos, vm::addHomeworkPdf) }, vm::removeHomeworkFile, vm::saveHomework)
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeworkEditorForm(
    ed: HomeworkEditor,
    options: TeacherOptions?,
    onChange: ((HomeworkDraft) -> HomeworkDraft) -> Unit,
    attach: @Composable (enabled: Boolean) -> Unit,
    onRemove: (ApiWriter.Upload) -> Unit,
    onSave: () -> Unit,
) {
    val h = ed.draft
    val classes = options?.homeworkClasses.orEmpty()
    val cls = classes.firstOrNull { it.id == h.classId }
    val today = options?.today ?: Formats.today()
    val busy = ed.save.saving || ed.busy
    var picking by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(if (h.id == null) "Set homework" else "Edit homework", style = MaterialTheme.typography.titleLarge)
        if (options == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        Picker("Class", classes.map { it.id as Long? to it.name }, h.classId, enabled = !busy) { id -> onChange { it.copy(classId = id, sectionId = null) } }
        SectionChoice(cls, h.sectionId, !busy) { id -> onChange { it.copy(sectionId = id) } }
        Picker("Subject (optional)", listOf<Pair<Long?, String>>(null to "No subject") + options?.subjects.orEmpty().map { it.id as Long? to it.name }, h.subjectId, enabled = !busy) { id -> onChange { it.copy(subjectId = id) } }
        TextInput(h.title, { v -> if (!busy) onChange { it.copy(title = v.take(150)) } }, "Homework", placeholder = "Exercise 4.2, questions 1 to 10")
        TextInput(h.description, { v -> if (!busy) onChange { it.copy(description = v.take(2000)) } }, "Details (optional)", singleLine = false)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FieldLabel("Due")
            val days = listOf(1, 2, 7).map { Formats.addDays(today, it) }
            val at = days.indexOf(h.dueOn)
            // The last choice opens the calendar, and then shows the day that was picked there.
            Selector(days.map { dayLabel(it, today) } + (if (at < 0) dayLabel(h.dueOn, today) else "Pick a date"), if (at < 0) days.size else at, { i -> if (!busy) { if (i < days.size) onChange { it.copy(dueOn = days[i]) } else picking = true } }, wrap = true)
        }
        Picker("Hand-in from parents", options?.submissionTypes.orEmpty().map { it.value to it.label }.ifEmpty { listOf("none" to "No hand-in (checked in class)") }, h.submissionType, enabled = !busy) { v -> onChange { it.copy(submissionType = v) } }
        if (h.submissionType != "none") {
            Row(
                Modifier.fillMaxWidth().toggleable(h.allowResubmit, enabled = !busy, role = Role.Switch, onValueChange = ticking { v -> onChange { it.copy(allowResubmit = v) } }),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Allow sending again before you check", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(checked = h.allowResubmit, onCheckedChange = null)
            }
        }
        if (h.id == null) {
            attach(!busy)
            if (ed.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            ed.files.forEach { f -> UploadRow(f, !busy) { onRemove(f) } }
        }
        ed.save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        PrimaryButton(if (h.id == null) "Set homework" else "Save changes", onSave, Modifier.fillMaxWidth(), loading = ed.save.saving, enabled = !busy)
    }

    if (picking) {
        val utc = remember { TimeZone.getTimeZone("UTC") }
        val fmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).apply { timeZone = utc } }
        val start = remember(today) { fmt.parse(today)?.time ?: System.currentTimeMillis() }
        val state = rememberDatePickerState(
            initialSelectedDateMillis = fmt.parse(h.dueOn)?.time,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= start
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { ms -> onChange { it.copy(dueOn = fmt.format(java.util.Date(ms))) } }; picking = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}
