package store.taleemerp.app.ui.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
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
import store.taleemerp.app.ui.parent.Attachments
import store.taleemerp.app.ui.parent.Chip
import store.taleemerp.app.ui.parent.InfoCard
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.Tone
import store.taleemerp.app.ui.parent.submissionTone
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.data.HomeworkDraft
import store.taleemerp.core.data.Resource
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.CheckData
import store.taleemerp.core.network.CheckStudent
import store.taleemerp.core.network.TeacherHomework
import store.taleemerp.core.network.TeacherOptions
import store.taleemerp.core.util.Formats
import store.taleemerp.core.util.HandInRules
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import store.taleemerp.app.ui.parent.LazyScreenFrame
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.parts

/* ------------------------------------------------------------ List */

@Composable
fun TeacherHomeworkScreen(
    res: Resource<List<TeacherHomework>>,
    canSet: Boolean,
    notice: String?,
    onRefresh: () -> Unit,
    onNew: () -> Unit,
    onCheck: (Long) -> Unit,
) {
    LazyScreenFrame(res, onRefresh, header = {
        NoticeStrip(notice)
        Text("Homework", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        if (canSet) Button(onClick = onNew, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Icon(Icons.Outlined.Add, null); Text("  Set homework") }
    }, empty = { it.isEmpty() }, emptyContent = {
        NothingHere(Icons.AutoMirrored.Outlined.Assignment, "No homework", "Homework you set for your classes appears here.")
    }) { items ->
        val today = Formats.today()
        parts(items, "homework", { it.id }) { h -> HomeworkItemCard(h, today) { onCheck(h.id) } }
    }
}

@Composable
private fun HomeworkItemCard(h: TeacherHomework, today: String, onClick: () -> Unit) {
    InfoCard(onClick = onClick) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(h.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(h.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Due ${dayLabel(h.dueOn, today)}", style = MaterialTheme.typography.labelMedium, color = if (h.dueOn == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FlowRowChips(h)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowChips(h: TeacherHomework) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (h.waiting > 0) Chip("${h.waiting} to check", Tone.Info)
        if (h.submissionType != "none") Chip("${h.handedIn} handed in", Tone.Muted)
        if (h.done > 0) Chip("${h.done} done", Tone.Good)
    }
}

/* ------------------------------------------------------------ Check (roster + hand-ins) */

private val CHECKS = listOf("done" to "Done", "late" to "Late", "not_done" to "Not done")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CheckScreen(
    res: Resource<CheckData>,
    edits: Map<Long, String?>,
    save: SaveState,
    notice: String?,
    canManage: Boolean,
    onBack: () -> Unit,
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
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            LazyScreenFrame(res, onRefresh, header = {
                NoticeStrip(notice)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                    Column(Modifier.weight(1f)) {
                        Text(res.data?.homework?.title ?: "Homework", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        res.data?.homework?.let { h ->
                            Text(listOfNotNull(h.className?.let { c -> h.section?.let { "$c $it" } ?: c }, h.subject, "due " + dayLabel(h.dueOn, Formats.today())).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }) { data ->
                part("about") {
                    data.homework.description?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    Attachments(data.homework.attachments, onOpen)
                    if (canManage) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onEdit) { Text("Edit") }
                        TextButton(onClick = { confirm = true }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                    }
                }
                if (data.homework.submissionType != "none") part("counts") {
                    val c = data.counts
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip("Handed in ${c.total} of ${data.students.size}", Tone.Muted)
                        Chip("To check ${c.waiting}", if (c.waiting > 0) Tone.Info else Tone.Muted)
                        Chip("Returned ${c.returned}", Tone.Warn)
                        Chip("Completed ${c.completed}", Tone.Good)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("all" to "All", "check" to "To check", "missing" to "Not handed in").forEach { (k, l) ->
                            FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(l) })
                        }
                    }
                }
                if (shown.isEmpty()) part("nobody") {
                    Text("Nobody here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    InfoCard {}
                }
                cardRows(shown, "student", { it.id }) { s ->
                    CheckRow(s, if (edits.containsKey(s.id)) edits[s.id] else s.status, data.canCheck, { onReview(s) }) { onMark(s.id, it) }
                }
            }
        }
        if (edits.isNotEmpty()) {
            Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    if (save.saving) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Button(onClick = onSave, enabled = !save.saving, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Save ${edits.size} ${if (edits.size == 1) "mark" else "marks"}") }
                }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Remove this homework?") },
        text = { Text("Parents will no longer see it, and its hand-ins are removed too.") },
        confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Text("Remove", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CheckRow(s: CheckStudent, current: String?, canCheck: Boolean, onReview: () -> Unit, onMark: (String?) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(s.rollNo?.toString() ?: "—", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(min = 28.dp))
            Text(s.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            s.submission?.let { sub -> Chip(HandInRules.statusLabel(sub.status), submissionTone(sub.status)) }
        }
        s.submission?.let { sub ->
            OutlinedButton(onClick = onReview, modifier = Modifier.heightIn(min = 44.dp)) { Text(if (sub.awaitingReview && canCheck) "Check work" else "View work") }
        }
        if (canCheck) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CHECKS.forEach { (k, l) ->
                    FilterChip(selected = current == k, onClick = { onMark(if (current == k) null else k) }, label = { Text(l) }, modifier = Modifier.heightIn(min = 40.dp))
                }
            }
        }
    }
}

/* ------------------------------------------------------------ Review one hand-in */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewSheet(ui: ReviewUi, canCheck: Boolean, onFeedback: (String) -> Unit, onDecide: (Boolean) -> Unit, onOpen: (Attachment) -> Unit, onClose: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = { if (!ui.save.saving) onClose() }, sheetState = sheet) {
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
            Text(ui.student.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Chip(HandInRules.statusLabel(sub.status), submissionTone(sub.status))
        }
        Text(listOfNotNull("Version ${sub.version}", sub.by?.let { "sent by $it" }, Formats.isoMillis(sub.submittedAt)?.let { Formats.ago(it) }, if (sub.late) "after the due date" else null).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        sub.body?.takeIf { it.isNotBlank() }?.let {
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) { Text(it, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium) }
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
            OutlinedTextField(ui.feedback, onFeedback, label = { Text("Note for the family") }, placeholder = { Text("Good work. / Please redo question 3.") }, enabled = !ui.save.saving, minLines = 2, modifier = Modifier.fillMaxWidth())
            ui.save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (ui.save.saving) LinearProgressIndicator(Modifier.fillMaxWidth())
            Button(onClick = { onDecide(true) }, enabled = !ui.save.saving && sub.status != "completed", modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Mark complete") }
            if (sub.status != "returned") OutlinedButton(onClick = { onDecide(false) }, enabled = !ui.save.saving, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Return for correction") }
        }
    }
}

/* ------------------------------------------------------------ Set / edit homework */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeworkEditorSheet(vm: TeacherViewModel, ed: HomeworkEditor, options: TeacherOptions?) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = vm::closeHomework, sheetState = sheet) {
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
        Text(if (h.id == null) "Set homework" else "Edit homework", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (options == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        Picker("Class", classes.map { it.id as Long? to it.name }, h.classId, enabled = !busy) { id -> onChange { it.copy(classId = id, sectionId = null) } }
        if (cls != null && cls.sections.size > 1) {
            Picker("Section", listOf<Pair<Long?, String>>(null to "All sections") + cls.sections.map { it.id as Long? to it.name }, h.sectionId, enabled = !busy) { id -> onChange { it.copy(sectionId = id) } }
        }
        Picker("Subject (optional)", listOf<Pair<Long?, String>>(null to "No subject") + options?.subjects.orEmpty().map { it.id as Long? to it.name }, h.subjectId, enabled = !busy) { id -> onChange { it.copy(subjectId = id) } }
        OutlinedTextField(h.title, { v -> onChange { it.copy(title = v.take(150)) } }, label = { Text("Homework") }, placeholder = { Text("e.g. Exercise 4.2, questions 1–10") }, enabled = !busy, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(h.description, { v -> onChange { it.copy(description = v.take(2000)) } }, label = { Text("Details (optional)") }, enabled = !busy, minLines = 2, modifier = Modifier.fillMaxWidth())
        Text("Due", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1, 2, 7).map { Formats.addDays(today, it) }.forEach { day ->
                FilterChip(selected = h.dueOn == day, onClick = { onChange { it.copy(dueOn = day) } }, enabled = !busy, label = { Text(dayLabel(day, today)) })
            }
            val custom = h.dueOn !in listOf(1, 2, 7).map { Formats.addDays(today, it) }
            FilterChip(selected = custom, onClick = { picking = true }, enabled = !busy, label = { Text(if (custom) dayLabel(h.dueOn, today) else "Pick a date") })
        }
        Picker("Hand-in from parents", options?.submissionTypes.orEmpty().map { it.value to it.label }.ifEmpty { listOf("none" to "No hand-in (checked in class)") }, h.submissionType, enabled = !busy) { v -> onChange { it.copy(submissionType = v) } }
        if (h.submissionType != "none") {
            Row(
                Modifier.fillMaxWidth().toggleable(h.allowResubmit, enabled = !busy, role = Role.Switch) { v -> onChange { it.copy(allowResubmit = v) } },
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
        if (ed.save.saving) LinearProgressIndicator(Modifier.fillMaxWidth())
        Button(onClick = onSave, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(if (h.id == null) "Set homework" else "Save changes") }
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
