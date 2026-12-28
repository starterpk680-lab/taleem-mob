package store.taleemerp.app.ui.office

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.parent.DayLine
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.teacher.Picker
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.FormPage
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.PageWithBar
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.Selector
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TextInput
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.ticking
import store.taleemerp.core.util.Formats

/** "What is not here is on the website", as a quiet button at the end of a page. */
@Composable
internal fun OnTheWebsite(text: String, onOpen: () -> Unit) = SoftButton(onClick = onOpen, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Text(text) }

/* ------------------------------------------------------------ Subjects */

@Composable
fun SubjectsScreen(res: Resource<SubjectsPage>, onRefresh: () -> Unit, onOpen: (Subject?) -> Unit, onClassSubjects: () -> Unit) {
    val can = res.data?.can ?: MayEdit()
    PageWithBar(if (can.create) ({ PrimaryButton("Add subject", { onOpen(null) }, Modifier.weight(1f)) }) else null) {
        TitleFrame("Subjects", res, onRefresh, empty = { it.subjects.isEmpty() }, emptyContent = { NothingHere(TkIcons.Book, "No subjects yet", if (can.create) "Add the first one with the button below." else "The school has not added subjects yet.") }) { p ->
            cardRows(p.subjects, "subject", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { s ->
                ListRow(
                    s.name, picture = { IconTile(TkIcons.Book) }, onClick = if (can.edit) ({ onOpen(s) }) else null,
                    text = listOfNotNull(s.code, p.types[s.type], "optional".takeIf { s.isOptional }, when (s.classes) { 0 -> "in no class yet"; 1 -> "in 1 class"; else -> "in ${s.classes} classes" }).joinToString(", "),
                )
            }
            part("more") { OnTheWebsite("Which class has which subject", onClassSubjects) }
        }
    }
}

@Composable
fun SubjectFormPage(f: SubjectForm, page: SubjectsPage?, onChange: ((SubjectForm) -> SubjectForm) -> Unit, onSave: () -> Unit, onDelete: () -> Unit) {
    var deleting by rememberSaveable { mutableStateOf(false) }
    FormPage(if (f.id == null) "New subject" else "Edit subject", bar = {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            f.save.error?.let { ErrorNote(it) }
            PrimaryButton("Save", onSave, Modifier.fillMaxWidth(), loading = f.save.busy, enabled = !f.save.busy)
        }
    }) {
        TCard(spacing = 14.dp) {
            TextInput(f.name, { v -> onChange { it.copy(name = v.take(80), errors = it.errors - "name") } }, "Name *", placeholder = "e.g. English", error = f.errors["name"], keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
            TextInput(f.code, { v -> onChange { it.copy(code = v.uppercase().filter { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' }.take(20), errors = it.errors - "code") } }, "Code *", placeholder = "e.g. ENG", error = f.errors["code"], keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters))
            Picker("Type", page?.types.orEmpty().ifEmpty { mapOf("theory" to "Theory") }.toList(), f.type, enabled = !f.save.busy) { v -> onChange { it.copy(type = v) } }
        }
        TCard(padding = RowsPadding) {
            ListRow("Optional subject", Modifier.toggleable(f.optional, enabled = !f.save.busy, role = Role.Switch, onValueChange = ticking { v -> onChange { it.copy(optional = v) } }), text = "Only some students of the class take it.", picture = { IconTile(TkIcons.Star, accent = Accent.Gold) }) { Switch(checked = f.optional, onCheckedChange = null) }
        }
        if (f.id != null && page?.can?.delete == true) TextButton(onClick = { deleting = true }, enabled = !f.save.busy, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Text("Delete subject", color = LocalTaleemColors.current.danger) }
    }
    if (deleting) ConfirmBox("Delete ${f.name}?", "A subject that is used in a class can't be deleted.", "Delete", onConfirm = { deleting = false; onDelete() }, onDismiss = { deleting = false })
}

/* ------------------------------------------------------------ Timetable */

private val SHORT_DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** The week of one class or one teacher, a day at a time. It opens on today. */
@Composable
fun OfficeTimetableScreen(res: Resource<TimetablePage>, onRefresh: () -> Unit, onSection: (Long) -> Unit, onTeacher: (Long) -> Unit, onWebsite: () -> Unit, today: Int = Formats.weekday(), now: Int? = null) {
    val page = res.data
    var byTeacher by rememberSaveable { mutableStateOf(false) }
    var chosen by rememberSaveable { mutableStateOf(today) }
    val days = page?.dayNumbers ?: (1..6).toList()
    val day = if (chosen in days) chosen else days.first()
    TitleFrame("Timetable", res, onRefresh, header = {
        if (page != null) {
            Selector(listOf("Class", "Teacher"), if (byTeacher) 1 else 0, { byTeacher = it == 1 })
            if (byTeacher) Picker("Teacher", page.teachers.map { Pair<Long?, String>(it.id, it.name) }, page.filters.teacher) { it?.let(onTeacher) }
            else Picker("Class", page.sections.map { Pair<Long?, String>(it.id, it.label) }, page.filters.section) { it?.let(onSection) }
            Selector(days.map { SHORT_DAYS[(it - 1).coerceIn(0, 6)] }, days.indexOf(day), { chosen = days[it] })
        }
    }) { p ->
        val fits = if (byTeacher) p.filters.teacher != null else p.filters.section != null
        part("day") {
            val lessons = if (fits) p.lessons(day) else emptyList()
            when {
                p.sections.isEmpty() -> NothingHere(TkIcons.Calendar, "No classes yet", "Add classes and sections first.")
                !fits -> NothingHere(TkIcons.Person, if (byTeacher) "Choose a teacher" else "Choose a class", "The timetable appears here.")
                lessons.isEmpty() -> NothingHere(TkIcons.Calendar, "No lessons", "Nothing is on the timetable for this day.")
                else -> DayLine(lessons, today = day == today, now = now)
            }
        }
        part("edit") { OnTheWebsite("Change the timetable", onWebsite) }
        if (page?.periods?.isEmpty() == true) part("bell") { Text("The bell (periods) is not set up yet.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
