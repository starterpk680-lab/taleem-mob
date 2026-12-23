package store.taleemerp.app.ui.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.parent.Attachments
import store.taleemerp.app.ui.parent.Chip
import store.taleemerp.app.ui.parent.InfoCard
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.Tone
import store.taleemerp.core.data.Resource
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.TeacherDiary
import store.taleemerp.core.network.TeacherOptions
import store.taleemerp.core.util.Formats
import store.taleemerp.app.ui.parent.LazyScreenFrame
import store.taleemerp.app.ui.parent.LoadMoreNearEnd
import store.taleemerp.app.ui.parent.Paging
import store.taleemerp.app.ui.parent.parts
import store.taleemerp.app.ui.parent.showMore
import androidx.compose.foundation.lazy.rememberLazyListState

@Composable
fun TeacherDiaryScreen(
    res: Resource<List<TeacherDiary>>,
    hasMore: Boolean,
    canWrite: Boolean,
    notice: String?,
    onRefresh: () -> Unit,
    onMore: () -> Unit,
    onNew: () -> Unit,
    onEdit: (TeacherDiary) -> Unit,
    onDelete: (Long) -> Unit,
    onOpen: (Attachment) -> Unit,
    paging: Paging = Paging(hasMore),
) {
    var confirm by remember { mutableStateOf<TeacherDiary?>(null) }
    val list = rememberLazyListState()
    LoadMoreNearEnd(list, paging, onMore = onMore)
    LazyScreenFrame(res, onRefresh, state = list, header = {
        NoticeStrip(notice)
        Text("Diary", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        if (canWrite) Button(onClick = onNew, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Icon(Icons.Outlined.Add, null); Text("  Write today's diary") }
    }, empty = { it.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.EditNote, "No diary yet", "Write what was done in class; parents see it in the app at once.")
    }) { items ->
        val today = Formats.today()
        parts(items, "diary", { it.id }) { d ->
            InfoCard(onClick = if (d.canManage) ({ onEdit(d) }) else null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(listOfNotNull(d.className?.let { c -> d.section?.let { "$c $it" } ?: c }, d.subject).joinToString(" · "), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(dayLabel(d.date, today) + (d.author?.let { " · $it" } ?: ""), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    when (d.status) {
                        "draft" -> Chip("Draft", Tone.Muted)
                        "scheduled" -> Chip("Scheduled", Tone.Info)
                        else -> Chip("Published", Tone.Good)
                    }
                }
                d.title?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium) }
                Text(d.body, style = MaterialTheme.typography.bodyMedium, maxLines = 6, overflow = TextOverflow.Ellipsis)
                Attachments(d.attachments, onOpen)
                if (d.canManage) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { onEdit(d) }) { Text("Edit") }
                    TextButton(onClick = { confirm = d }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
        showMore(paging, label = "Show older", onMore = onMore)
    }
    confirm?.let { d ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Remove this diary entry?") },
            text = { Text("Parents will no longer see it.") },
            confirmButton = { TextButton(onClick = { onDelete(d.id); confirm = null }) { Text("Remove", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryEditorSheet(vm: TeacherViewModel, ed: DiaryEditor, options: TeacherOptions?) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = vm::closeDiary, sheetState = sheet) {
        DiaryEditorForm(
            ed, options,
            onChange = vm::updateDiary,
            attach = { enabled -> AttachButtons(enabled, vm::cameraTarget, vm::addDiaryCamera, vm::addDiaryPhotos) },
            onRemove = vm::removeDiaryPhoto,
            onSave = vm::saveDiary,
        )
    }
}

/** The diary form (also used in screenshot tests). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiaryEditorForm(
    ed: DiaryEditor,
    options: TeacherOptions?,
    onChange: ((store.taleemerp.core.data.DiaryDraft) -> store.taleemerp.core.data.DiaryDraft) -> Unit,
    attach: @Composable (enabled: Boolean) -> Unit,
    onRemove: (store.taleemerp.core.data.ApiWriter.Upload) -> Unit,
    onSave: (publish: Boolean) -> Unit,
) {
    val d = ed.draft
    val classes = options?.diaryClasses.orEmpty()
    val cls = classes.firstOrNull { it.id == d.classId }
    val today = options?.today ?: Formats.today()
    val busy = ed.save.saving || ed.busy
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(if (d.id == null) "Write diary" else "Edit diary", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (options == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        Picker("Class", classes.map { it.id as Long? to it.name }, d.classId, enabled = !busy) { id -> onChange { it.copy(classId = id, sectionId = null) } }
        if (cls != null && cls.sections.size > 1) {
            Picker("Section", listOf<Pair<Long?, String>>(null to "All sections") + cls.sections.map { it.id as Long? to it.name }, d.sectionId, enabled = !busy) { id -> onChange { it.copy(sectionId = id) } }
        }
        Picker("Subject (optional)", listOf<Pair<Long?, String>>(null to "No subject") + options?.subjects.orEmpty().map { it.id as Long? to it.name }, d.subjectId, enabled = !busy) { id -> onChange { it.copy(subjectId = id) } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(today, Formats.addDays(today, -1)).forEach { day ->
                FilterChip(selected = d.date == day, onClick = { onChange { it.copy(date = day) } }, enabled = !busy && d.id == null, label = { Text(dayLabel(day, today)) })
            }
        }
        OutlinedTextField(d.title, { v -> onChange { it.copy(title = v.take(150)) } }, label = { Text("Title (optional)") }, enabled = !busy, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(d.body, { v -> onChange { it.copy(body = v.take(5000)) } }, label = { Text("What was done in class / work for today") }, enabled = !busy, minLines = 4, modifier = Modifier.fillMaxWidth())
        if (d.id == null) {
            attach(!busy)
            if (ed.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            ed.photos.forEach { p -> UploadRow(p, !busy) { onRemove(p) } }
        }
        ed.save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (ed.save.saving) LinearProgressIndicator(Modifier.fillMaxWidth())
        Button(onClick = { onSave(true) }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Publish to parents") }
        OutlinedButton(onClick = { onSave(false) }, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Save as draft") }
    }
}
