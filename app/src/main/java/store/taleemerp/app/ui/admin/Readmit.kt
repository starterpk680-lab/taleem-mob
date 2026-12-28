package store.taleemerp.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import store.taleemerp.app.ui.school.DateButton
import store.taleemerp.app.ui.teacher.Picker
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.FormPage
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextInput
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.ClassOption
import store.taleemerp.core.util.Formats

/* A student who left comes back, on his own record. The rules are the website's; this only asks and shows. */

@Immutable
@Serializable
data class LastPlace(
    val label: String = "",
    @SerialName("class_id") val classId: Long? = null,
    @SerialName("section_id") val sectionId: Long? = null,
    @SerialName("roll_no") val rollNo: Int? = null,
    @SerialName("this_session") val thisSession: Boolean = false,
)

/** [left] false: he is a student here but in no class. [balance] null: this person may not see fees. */
@Immutable
@Serializable
data class ReadmitInfo(
    val left: Boolean = true,
    @SerialName("left_on") val leftOn: String? = null,
    val days: Int? = null,
    val limit: Int = 30,
    val suggested: String = "same",
    val last: LastPlace? = null,
    val owes: Boolean = false,
    val balance: Double? = null,
) {
    val oldFee: String? get() = when {
        !owes -> null
        balance != null -> "Old unpaid fee: ${Formats.money(balance)}"
        else -> "An old fee is still unpaid"
    }
}

@Immutable
@Serializable
data class ReadmitPage(val readmit: ReadmitInfo? = null, val classes: List<ClassOption> = emptyList())

@Serializable
private data class Saved(val message: String? = null)

@Immutable
data class ReadmitDraft(
    val number: String = "same",
    val classId: Long? = null,
    val sectionId: Long? = null,
    val roll: String = "",
    val date: String = "",
    val reason: String = "",
)

@Immutable
data class ReadmitState(
    val student: Long? = null,
    val info: ReadmitInfo? = null,
    val classes: List<ClassOption> = emptyList(),
    /** The school could not be asked if there is something to do. */
    val loadError: String? = null,
    /** The box with the questions is open. */
    val open: Boolean = false,
    val draft: ReadmitDraft = ReadmitDraft(),
    val saving: Boolean = false,
    val errors: Map<String, String> = emptyMap(),
    val error: String? = null,
    val key: String = newKey(),
) {
    /** With the same number, back in the same section: the old roll number is still his. */
    val keptRoll: Int? get() = info?.last?.takeIf { draft.number == "same" && it.thisSession && it.sectionId == draft.sectionId }?.rollNo

    companion object { fun newKey() = "back-" + UUID.randomUUID().toString().replace("-", "").take(24) }
}

/** The answers the box starts with: what the school's rule suggests, and the last class when it is one of this branch's. */
fun firstDraft(info: ReadmitInfo, classes: List<ClassOption>, today: String): ReadmitDraft {
    val cls = classes.firstOrNull { it.id == info.last?.classId }
    return ReadmitDraft(info.suggested, cls?.id, cls?.sections?.firstOrNull { it.id == info.last?.sectionId }?.id, date = today)
}

class ReadmitController(
    private val scope: CoroutineScope,
    private val writer: ApiWriter?,
    /** He is back: what the school says, and whose page to ask again. */
    private val onBack: (student: Long, message: String) -> Unit,
) {
    val state = MutableStateFlow(ReadmitState())

    /** This person may do it. Without the permission the school is not even asked. */
    var allowed = false
    private var loading: Job? = null

    /** Open the box as soon as the school's answer is there ("Open and re-admit" at New admission). */
    private var openFor: Long? = null

    fun openWhenLoaded(student: Long) { openFor = student }

    fun load(student: Long) {
        val w = writer ?: return
        if (!allowed || state.value.saving) return
        loading?.cancel()
        if (state.value.student != student) state.value = ReadmitState(student)
        loading = scope.launch {
            w.json("GET", "api/v1/admin/students/$student/readmit", null, ReadmitPage.serializer())
                .onSuccess { p ->
                    val s = state.value
                    // What is being typed in the box stays; the page under it is fresh.
                    state.value = s.copy(info = p.readmit, classes = p.classes, loadError = null, open = s.open && p.readmit != null)
                    if (openFor == student) { openFor = null; open() }
                }
                // Not found, not allowed: there is nothing to offer here.
                .onFailure { e -> state.value = state.value.copy(loadError = e.message.takeUnless { e is ApiError.NotFound || e is ApiError.Forbidden }) }
        }
    }

    /** Another student, or none. */
    fun clear() {
        loading?.cancel()
        openFor = null
        state.value = ReadmitState()
    }

    fun open() {
        val s = state.value
        val info = s.info ?: return
        if (!s.open) state.value = s.copy(open = true, draft = firstDraft(info, s.classes, Formats.today()), errors = emptyMap(), error = null, key = ReadmitState.newKey())
    }

    fun close() { if (!state.value.saving) state.value = state.value.copy(open = false) }

    /** Changed answers are a new request: under the old key the school would only repeat its old answer. */
    fun edit(change: (ReadmitDraft) -> ReadmitDraft) {
        val s = state.value
        if (!s.saving) state.value = s.copy(draft = change(s.draft), error = null, key = ReadmitState.newKey())
    }

    fun chooseClass(id: Long) = edit { d -> d.copy(classId = id, sectionId = state.value.classes.firstOrNull { it.id == id }?.sections?.singleOrNull()?.id, roll = "") }

    fun save() {
        val s = state.value
        val student = s.student ?: return
        val info = s.info ?: return
        val w = writer ?: return
        if (s.saving) return
        val d = s.draft
        // Quick checks before sending; the school checks everything again.
        val local = buildMap {
            if (d.sectionId == null) put("section_id", "Choose the class and section.")
            if (d.date > Formats.today()) put("date", "This day has not come yet.")
            if (info.leftOn != null && d.date < info.leftOn) put("date", "This is before the day the student left (${Formats.date(info.leftOn)}).")
            if (d.reason.trim().length < 3) put("reason", "Write the reason.")
        }
        if (local.isNotEmpty()) { state.value = s.copy(errors = local, error = null); return }
        state.value = s.copy(saving = true, errors = emptyMap(), error = null)
        scope.launch {
            val body = buildJsonObject {
                put("section_id", d.sectionId)
                put("number", d.number)
                d.roll.toIntOrNull()?.let { put("roll_no", it) }
                put("date", d.date)
                put("reason", d.reason.trim())
            }
            w.json("POST", "api/v1/admin/students/$student/readmit", body, Saved.serializer(), s.key)
                .onSuccess { r ->
                    state.value = ReadmitState(student)
                    onBack(student, r.message ?: "The student is back.")
                }
                .onFailure { e ->
                    val fields = (e as? ApiError.Validation)?.fields.orEmpty()
                    val shown = fields.filterKeys { it in FIELDS }
                    // Not about one answer (already in a class, the plan is full, no internet): said above the button.
                    state.value = state.value.copy(saving = false, errors = shown, error = if (shown.isEmpty()) e.message else (fields - FIELDS).values.firstOrNull())
                }
        }
    }

    private companion object { val FIELDS = setOf("section_id", "roll_no", "date", "reason") }
}

/** On the student's page: he left (or is in no class), the old unpaid fee, and the way back. */
@Composable
fun ReadmitCard(s: ReadmitState, onOpen: () -> Unit, onRetry: () -> Unit) {
    val info = s.info
    if (info == null && s.loadError == null) return
    TCard(padding = RowsPadding, spacing = 0.dp) {
        if (info == null) {
            ListRow("Re-admit could not be loaded", text = s.loadError, picture = { IconTile(TkIcons.CloudOff, accent = Accent.Gold) }) { SoftButton(onClick = onRetry) { Text("Try again") } }
        } else {
            ListRow(
                if (!info.left) "Not in any class" else "Left the school" + (info.leftOn?.let { " on ${Formats.date(it)}" } ?: ""),
                text = if (info.left) "Back again? Results, fee history and login stay." else "Missing from attendance, fees and exams.",
                picture = { IconTile(TkIcons.LogOut, accent = Accent.Gold) },
            )
            info.oldFee?.let { ListDivider(); ListRow(it, text = "It stays in the fee history.", picture = { IconTile(TkIcons.Wallet, accent = Accent.Red) }) }
            PrimaryButton(if (info.left) "Re-admit" else "Choose a class", onOpen, Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp))
        }
    }
}

/** The questions, the same as on the website. */
@Composable
fun ReadmitForm(s: ReadmitState, name: String, admissionNo: String?, on: ReadmitController) =
    ReadmitForm(s, name, admissionNo, on::edit, on::chooseClass, on::save)

@Composable
fun ReadmitForm(s: ReadmitState, name: String, admissionNo: String?, onChange: ((ReadmitDraft) -> ReadmitDraft) -> Unit, onClass: (Long) -> Unit, onSave: () -> Unit) {
    val info = s.info ?: return
    val d = s.draft
    val may = !s.saving
    val c = LocalTaleemColors.current
    FormPage(if (info.left) "Re-admit" else "Choose a class", bar = {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            s.error?.let { ErrorNote(it) }
            PrimaryButton(if (info.left) "Re-admit" else "Save class", onSave, Modifier.fillMaxWidth(), loading = s.saving, enabled = may)
        }
    }) {
        TCard(padding = RowsPadding, spacing = 0.dp) {
            ListRow(
                name,
                text = when {
                    !info.left -> "Was not on any class list."
                    info.leftOn == null -> info.last?.let { "Left from ${it.label}" }
                    else -> "Left on ${Formats.date(info.leftOn)}" + (info.days?.let { " ($it ${if (it == 1) "day" else "days"} ago)" } ?: "") + (info.last?.let { ", from ${it.label}" } ?: "")
                },
                picture = { IconTile(TkIcons.Person) },
            )
            info.oldFee?.let { ListDivider(); ListRow(it, text = "It stays in the fee history. If they pay it, receive it under Collect fee.", picture = { IconTile(TkIcons.Wallet, accent = Accent.Red) }) }
        }
        if (info.left) {
            SectionHeader("Admission number")
            TCard(Modifier.selectableGroup(), padding = RowsPadding, spacing = 0.dp) {
                val old = admissionNo ?: "the old one"
                listOf(
                    Triple("same", "Same number: $old", "Back soon (within ${info.limit} days)."),
                    Triple("new", "New number", "Back after a long time. The old number stays in the history."),
                ).forEachIndexed { i, (value, title, text) ->
                    if (i > 0) ListDivider(picture = false)
                    ListRow(
                        title, Modifier.selectable(d.number == value, enabled = may, role = Role.RadioButton) { onChange { it.copy(number = value) } }, text = text,
                        end = if (d.number == value) ({ Icon(TkIcons.Tick, null, Modifier.size(22.dp), tint = c.link) }) else null,
                    )
                }
            }
        }
        SectionHeader("Class")
        TCard(spacing = 14.dp) {
            Picker("Class *", s.classes.map { Pair<Long?, String>(it.id, it.name) }, d.classId, enabled = may) { id -> id?.let(onClass) }
            val sections = s.classes.firstOrNull { it.id == d.classId }?.sections.orEmpty()
            if (sections.isNotEmpty()) Picker("Section *", sections.map { Pair<Long?, String>(it.id, it.name) }, d.sectionId, enabled = may) { id -> onChange { it.copy(sectionId = id, roll = "") } }
            s.errors["section_id"]?.let { Mistake(it) }
            TextInput(
                d.roll, { v -> onChange { it.copy(roll = v.filter(Char::isDigit).take(4)) } }, "Roll no.",
                placeholder = s.keptRoll?.let { "Empty: the old one, $it" } ?: "Empty: next free number",
                error = s.errors["roll_no"], keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        TCard(spacing = 14.dp) {
            DateButton("Date", d.date) { v -> onChange { it.copy(date = v) } }
            s.errors["date"]?.let { Mistake(it) }
            TextInput(
                d.reason, { v -> onChange { it.copy(reason = v.take(255)) } }, "Reason *", placeholder = "e.g. Family moved back",
                error = s.errors["reason"], keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
    }
}

@Composable
private fun Mistake(text: String) = Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
