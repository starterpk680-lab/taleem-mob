package store.taleemerp.app.ui.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File
import store.taleemerp.app.ui.school.DateButton
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.FieldLabel
import store.taleemerp.core.designsystem.FormPage
import store.taleemerp.core.designsystem.GroupLabel
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.Selector
import store.taleemerp.core.designsystem.SkeletonForm
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TextInput
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.ticking
import store.taleemerp.core.network.AdmissionForm
import store.taleemerp.core.network.AdmittedStudent
import store.taleemerp.core.util.Formats

/** One fee of the new student (filled from the class fee structure; can be changed). */
data class FeeLine(val headId: Long, val name: String, val monthly: Boolean, val charge: Boolean, val amount: String)

/** What the person has typed so far. */
@Immutable
data class AdmissionDraft(
    val name: String = "",
    val gender: String = "male",
    val dob: String = "",
    val bForm: String = "",
    val classId: Long? = null,
    val sectionId: Long? = null,
    val rollNo: String = "",
    val admissionDate: String = "",
    val fatherName: String = "",
    val fatherPhone: String = "",
    val fatherNa: Boolean = false,
    val motherName: String = "",
    val motherPhone: String = "",
    val motherNa: Boolean = false,
    val guardianName: String = "",
    val guardianRelation: String = "",
    val guardianPhone: String = "",
    val address: String = "",
    val fees: List<FeeLine> = emptyList(),
    val photo: ApiWriter.Upload? = null,
) {
    val needsGuardian get() = fatherNa || motherNa

    /** The website's admission fields (nested ones as father[name], fees[0][amount] …). */
    fun fields(form: AdmissionForm, confirmDuplicate: Boolean): Map<String, String?> {
        val m = linkedMapOf<String, String?>()
        fun put(k: String, v: String?) { if (!v.isNullOrBlank()) m[k] = v.trim() }
        put("name", name); put("gender", gender); put("date_of_birth", dob); put("b_form_no", bForm)
        put("admission_date", admissionDate); put("session_id", form.session?.id?.toString())
        put("section_id", sectionId?.toString()); put("roll_no", rollNo); put("address", address)
        if (fatherNa) m["father[not_available]"] = "1" else { put("father[name]", fatherName); put("father[phone]", fatherPhone) }
        if (motherNa) m["mother[not_available]"] = "1" else { put("mother[name]", motherName); put("mother[phone]", motherPhone) }
        if (needsGuardian) { put("guardian[name]", guardianName); put("guardian[relation_detail]", guardianRelation); put("guardian[phone]", guardianPhone) }
        fees.filter { it.charge }.forEachIndexed { i, f ->
            m["fees[$i][fee_head_id]"] = f.headId.toString()
            m["fees[$i][amount]"] = f.amount.ifBlank { "0" }
        }
        if (confirmDuplicate) m["confirm_duplicate"] = "1"
        return m
    }
}

@Immutable
data class AdmissionState(
    val form: Resource<AdmissionForm> = Resource(),
    val draft: AdmissionDraft = AdmissionDraft(),
    val busy: Boolean = false,
    val errors: Map<String, String> = emptyMap(),
    val error: String? = null,
    /** "Same name and father already admitted": asks before admitting anyway. */
    val duplicate: String? = null,
    /** That child left the school: his own record can be opened and re-admitted instead. */
    val leftStudent: Long? = null,
    /** False when the B-Form number already belongs to somebody: then there is no "another child". */
    val mayAdmitAnyway: Boolean = true,
    val done: AdmittedStudent? = null,
    val key: String = newKey(),
) {
    companion object { fun newKey() = "adm-" + java.util.UUID.randomUUID().toString().replace("-", "").take(24) }
}

/** Fees for a class: its fee structure, ticked where it has an amount. */
fun feesFor(form: AdmissionForm, classId: Long?): List<FeeLine> {
    val defaults = classId?.let(form::defaultsFor).orEmpty()
    return form.feeHeads.map { h ->
        val a = defaults[h.id]
        FeeLine(h.id, h.name, h.frequency == "monthly", a != null && a > 0, a?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "")
    }
}

/** A new student: who, which class, the family and the fees, on one page. */
@Composable
fun AdmissionScreen(
    s: AdmissionState,
    onChange: ((AdmissionDraft) -> AdmissionDraft) -> Unit,
    onClass: (Long) -> Unit,
    onGallery: (Uri) -> Unit,
    cameraTarget: () -> Pair<File, Uri>?,
    onCamera: (File) -> Unit,
    onSubmit: () -> Unit,
    onAdmitAnyway: () -> Unit,
    onDismissDuplicate: () -> Unit,
    onRetry: () -> Unit,
    onOpenProfile: (Long) -> Unit,
    onAnother: () -> Unit,
    onReadmit: (Long) -> Unit = {},
) {
    val form = s.form.data
    // What stands in the way of admitting somebody: the title and what to do about it.
    val stop = when {
        s.done != null -> null
        form == null -> if (s.form.loading) null else "Couldn't open the form" to (s.form.error ?: "Check the internet connection.")
        form.session == null -> "No current session" to "Set up this year's academic session on the website first (Academics → Sessions)."
        form.classes.isEmpty() -> "No classes yet" to "Add classes and sections on the website first (Academics → Classes & sections)."
        form.full -> "Student limit reached" to "Your plan allows ${form.usage?.limit} students. Upgrade the plan on the website to admit more."
        else -> null
    }
    val ready = form != null && s.done == null && stop == null
    FormPage("New admission", bar = when {
        ready -> ({ PrimaryButton("Admit student", onSubmit, Modifier.weight(1f), loading = s.busy, enabled = !s.busy) })
        s.done != null -> ({ PrimaryButton("Admit another student", onAnother, Modifier.weight(1f)) })
        else -> null
    }) {
        when {
            s.done != null -> Admitted(s.done, onOpenProfile)
            stop != null -> EmptyState(
                TkIcons.AddPerson, stop.first, stop.second, Modifier.padding(top = 40.dp),
                action = if (form == null) ({ PrimaryButton("Try again", onRetry, Modifier.padding(horizontal = 24.dp)) }) else null,
            )
            form == null -> SkeletonForm()
            else -> AdmissionFields(s, form, onChange, onClass, onGallery, cameraTarget, onCamera)
        }
    }
    s.duplicate?.let { msg ->
        val left = s.leftStudent
        if (left != null) ConfirmBox(
            "This student was here before", msg, "Open and re-admit", onConfirm = { onReadmit(left) }, onDismiss = onDismissDuplicate, danger = false, cancel = "Go back",
            content = if (s.mayAdmitAnyway) ({ SoftButton(onClick = onAdmitAnyway, modifier = Modifier.fillMaxWidth()) { Text("Another child: admit as new") } }) else null,
        ) else ConfirmBox("Already admitted?", msg, "Admit anyway", onConfirm = onAdmitAnyway, onDismiss = onDismissDuplicate, danger = false, cancel = "Go back")
    }
}

@Composable
private fun AdmissionFields(
    s: AdmissionState,
    form: AdmissionForm,
    onChange: ((AdmissionDraft) -> AdmissionDraft) -> Unit,
    onClass: (Long) -> Unit,
    onGallery: (Uri) -> Unit,
    cameraTarget: () -> Pair<File, Uri>?,
    onCamera: (File) -> Unit,
) {
    val d = s.draft
    val e = s.errors
    val c = LocalTaleemColors.current
    val phone = KeyboardOptions(keyboardType = KeyboardType.Phone)
    val words = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
    Section("Student", form.session?.let { "Session ${it.name}" }) {
        PhotoPicker(d.photo, required = form.settings.requirePhoto, error = e["photo"], onGallery, cameraTarget, onCamera)
        TextInput(d.name, { v -> onChange { it.copy(name = v.take(120)) } }, "Full name *", error = e["name"], keyboardOptions = words)
        FieldLabel("Gender *")
        val genders = listOf("male", "female")
        Selector(listOf("Boy", "Girl"), genders.indexOf(d.gender).coerceAtLeast(0), { i -> onChange { it.copy(gender = genders[i]) } })
        OptionalDate("Date of birth", d.dob, e["date_of_birth"]) { v -> onChange { it.copy(dob = v) } }
        TextInput(d.bForm, { v -> onChange { it.copy(bForm = v.filter(Char::isDigit).take(13)) } }, if (form.settings.requireBForm) "B-Form number *" else "B-Form number", placeholder = "13 digits", error = e["b_form_no"], keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
    }

    // Class
    Section("Class") {
        FieldLabel("Class *")
        store.taleemerp.core.designsystem.ChipRow(form.classes.map { it.id }, d.classId, { id -> form.classes.first { it.id == id }.name }, onClass)
        val cls = form.classes.firstOrNull { it.id == d.classId }
        if (cls != null && cls.sections.size > 1) {
            FieldLabel("Section *")
            store.taleemerp.core.designsystem.ChipRow(cls.sections.map { it.id }, d.sectionId, { id -> cls.sections.first { it.id == id }.name }, { id -> onChange { it.copy(sectionId = id) } })
        }
        (e["section_id"] ?: e["session_id"])?.let { FieldError(it) }
        TextInput(d.rollNo, { v -> onChange { it.copy(rollNo = v.filter(Char::isDigit).take(4)) } }, "Roll no.", placeholder = "Empty: next free number", error = e["roll_no"], keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        DateButton("Admission date", d.admissionDate) { v -> onChange { it.copy(admissionDate = v) } }
        e["admission_date"]?.let { FieldError(it) }
    }

    // Family
    Section("Family") {
        Person("Father", d.fatherNa, { na -> onChange { it.copy(fatherNa = na) } }, d.fatherName, { v -> onChange { it.copy(fatherName = v.take(120)) } }, d.fatherPhone, { v -> onChange { it.copy(fatherPhone = v.take(20)) } }, e["father.name"], e["father.phone"])
        Person("Mother", d.motherNa, { na -> onChange { it.copy(motherNa = na) } }, d.motherName, { v -> onChange { it.copy(motherName = v.take(120)) } }, d.motherPhone, { v -> onChange { it.copy(motherPhone = v.take(20)) } }, e["mother.name"], e["mother.phone"])
        if (d.needsGuardian) {
            GroupLabel("Guardian", Modifier.padding(top = 4.dp))
            TextInput(d.guardianName, { v -> onChange { it.copy(guardianName = v.take(120)) } }, "Guardian's name *", error = e["guardian.name"], keyboardOptions = words)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextInput(d.guardianRelation, { v -> onChange { it.copy(guardianRelation = v.take(40)) } }, "Relation *", Modifier.weight(1f), placeholder = "e.g. Uncle", error = e["guardian.relation_detail"], keyboardOptions = words)
                TextInput(d.guardianPhone, { v -> onChange { it.copy(guardianPhone = v.take(20)) } }, "Mobile *", Modifier.weight(1.2f), placeholder = "03xx xxxxxxx", error = e["guardian.phone"], keyboardOptions = phone)
            }
        }
        TextInput(d.address, { v -> onChange { it.copy(address = v.take(500)) } }, "Home address", error = e["address"], singleLine = false)
    }

    // Fees
    if (d.fees.isNotEmpty()) {
        Section("Fees", "From the class fee structure. Change an amount for this student if needed.") {
            d.fees.forEachIndexed { i, f ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Checkbox(f.charge, ticking { on -> onChange { it.copy(fees = it.fees.mapIndexed { j, x -> if (j == i) x.copy(charge = on) else x }) } })
                    Column(Modifier.weight(1f)) {
                        Text(f.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                        if (f.monthly) Text("Every month", style = MaterialTheme.typography.bodySmall, color = c.subtle)
                    }
                    TextInput(
                        f.amount, { v -> onChange { it.copy(fees = it.fees.mapIndexed { j, x -> if (j == i) x.copy(amount = v.filter { ch -> ch.isDigit() || ch == '.' }.take(9), charge = true) else x }) } },
                        "", Modifier.weight(0.9f), prefix = "Rs", error = e["fees.$i.amount"], keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            }
            Text("Discounts and other fee changes are on the website (student profile → Fees).", style = MaterialTheme.typography.bodySmall, color = c.subtle)
        }
    }
    s.error?.let { ErrorNote(it) }
}

@Composable
private fun Section(title: String, note: String? = null, content: @Composable () -> Unit) {
    SectionHeader(title)
    TCard(spacing = 14.dp) {
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = LocalTaleemColors.current.subtle) }
        content()
    }
}

@Composable
private fun FieldError(text: String) = Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

@Composable
private fun OptionalDate(label: String, value: String, error: String?, onPick: (String) -> Unit) {
    if (value.isBlank()) {
        SoftButton(onClick = { onPick(Formats.shiftMonth(Formats.thisMonth(), -60) + "-01") }, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Text("Add ${label.replaceFirstChar { it.lowercase() }} (optional)") }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { DateButton(label, value, onPick) }
            TextButton(onClick = { onPick("") }) { Text("Clear") }
        }
    }
    error?.let { FieldError(it) }
}

@Composable
private fun Person(
    who: String, na: Boolean, onNa: (Boolean) -> Unit,
    name: String, onName: (String) -> Unit, phone: String, onPhone: (String) -> Unit,
    nameError: String?, phoneError: String?,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GroupLabel(who, Modifier.weight(1f))
        Text("Not available", style = MaterialTheme.typography.bodySmall, color = LocalTaleemColors.current.subtle)
        Spacer(Modifier.size(6.dp))
        Switch(na, ticking(onNa))
    }
    if (!na) {
        TextInput(name, onName, "$who's name *", error = nameError, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words))
        TextInput(phone, onPhone, "$who's mobile", placeholder = "03xx xxxxxxx", error = phoneError, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
    }
}

@Composable
private fun PhotoPicker(photo: ApiWriter.Upload?, required: Boolean, error: String?, onGallery: (Uri) -> Unit, cameraTarget: () -> Pair<File, Uri>?, onCamera: (File) -> Unit) {
    var cameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = cameraPath
        cameraPath = null
        if (path != null) { if (ok) onCamera(File(path)) else store.taleemerp.app.Discard.file(File(path)) }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(onGallery) }
    val c = LocalTaleemColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier.size(76.dp).clip(CircleShape).background(c.track).border(1.dp, if (error != null) c.danger else c.border, CircleShape)
                .clickable { cameraTarget()?.let { (f, u) -> cameraPath = f.absolutePath; camera.launch(u) } },
            contentAlignment = Alignment.Center,
        ) {
            if (photo != null) AsyncImage(model = photo.file, contentDescription = "Student photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else Icon(TkIcons.Camera, null, tint = c.subtle)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            FieldLabel(if (required) "Photo *" else "Photo (optional)")
            // Stacked, so the buttons never squeeze on small phones or with large text.
            SoftButton(onClick = { cameraTarget()?.let { (f, u) -> cameraPath = f.absolutePath; camera.launch(u) } }, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
                Icon(TkIcons.Camera, null, Modifier.size(16.dp)); Text("  Take photo", maxLines = 1)
            }
            SoftButton(onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
                Icon(TkIcons.Photo, null, Modifier.size(16.dp)); Text("  From gallery", maxLines = 1)
            }
        }
    }
    error?.let { FieldError(it) }
}

@Composable
private fun Admitted(st: AdmittedStudent, onOpenProfile: (Long) -> Unit) {
    val c = LocalTaleemColors.current
    Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(84.dp).clip(CircleShape).background(c.soft), contentAlignment = Alignment.Center) { Icon(TkIcons.Tick, null, tint = c.link, modifier = Modifier.size(46.dp)) }
        Text("${st.name} is admitted", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    }
    TCard(spacing = 0.dp) {
        Fact("Admission no.", st.admissionNo ?: "Not given yet")
        Fact("Class", st.className ?: "Not given yet")
        Fact("Roll no.", st.rollNo?.toString() ?: "Not given yet")
    }
    SoftButton(onClick = { onOpenProfile(st.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Text("Open profile") }
    Text("Parent sign-in, documents and fee discounts are on the student's profile.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = c.subtle)
}
