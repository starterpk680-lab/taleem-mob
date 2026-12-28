package store.taleemerp.app.ui.admin

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import store.taleemerp.app.AttachmentOpener
import store.taleemerp.app.ui.parent.Paging
import store.taleemerp.app.ui.parent.plusNew
import store.taleemerp.app.ui.teacher.SaveState
import store.taleemerp.core.data.AdminRepository
import store.taleemerp.core.data.NoticeDraft
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.designsystem.MonthAmount
import store.taleemerp.core.network.AdminDashboard
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.ClassOption
import store.taleemerp.core.network.FeesBoard
import store.taleemerp.core.network.ListOf
import store.taleemerp.core.network.NoticesBoard
import store.taleemerp.core.network.StaffRow
import store.taleemerp.core.network.StudentProfile
import store.taleemerp.core.network.StudentRow
import store.taleemerp.core.util.Formats

@Immutable
data class NoticeEditor(val draft: NoticeDraft, val save: SaveState = SaveState())

class AdminViewModel(
    private val repo: AdminRepository,
    private val opener: AttachmentOpener?,
    private val saver: store.taleemerp.core.data.OfflineSaver? = null,
    private val files: store.taleemerp.app.TeacherFiles? = null,
    writer: store.taleemerp.core.data.ApiWriter? = null,
) : ViewModel() {
    val dashboard = MutableStateFlow(Resource<AdminDashboard>())
    val staff = MutableStateFlow(Resource<ListOf<StaffRow>>())
    val fees = MutableStateFlow(Resource<FeesBoard>())
    val notices = MutableStateFlow(Resource<NoticesBoard>())
    val notice = MutableStateFlow<Told?>(null)
    private val jobs = mutableMapOf<String, Job>()
    private var noticeJob: Job? = null

    private fun <T> collect(name: String, target: MutableStateFlow<Resource<T>>, flow: Flow<Resource<T>>) {
        jobs[name]?.cancel()
        jobs[name] = viewModelScope.launch { flow.collect { target.value = it } }
    }

    private fun tell(message: String?, ok: Boolean = true) {
        notice.value = message?.let { Told(it, ok) }
        noticeJob?.cancel()
        noticeJob = viewModelScope.launch { delay(5_000); notice.value = null }
    }

    /** Collect fee, receipts and expenses (Phase 3). */
    val money = FeesController(viewModelScope, repo, opener, files)

    /* ------------------------------------------------------------ Staff attendance (Phase 4) */

    val staffDay = MutableStateFlow(StaffDayState())

    fun openStaffDay(date: String? = null) {
        val d = date ?: staffDay.value.date ?: Formats.today()
        staffDay.value = staffDay.value.copy(date = d, loading = true, error = null, message = null, key = StaffDayState.newKey())
        viewModelScope.launch {
            repo.staffAttendance(d)
                .onSuccess { p ->
                    // Not marked yet: everyone starts as present (the usual case); change only who is not.
                    val rows = p.staff.associate { it.id to if (it.status == null) it.copy(status = "present") else it }
                    staffDay.value = staffDay.value.copy(page = p, rows = rows, loading = false, changed = !p.marked)
                }
                .onFailure { e -> staffDay.value = staffDay.value.copy(loading = false, error = e.message) }
        }
    }

    fun staffShift(days: Long) {
        val cur = staffDay.value.date ?: return
        val next = Formats.addDays(cur, days.toInt())
        if (next > Formats.today()) return
        openStaffDay(next)
    }

    fun staffStatus(id: Long, status: String) {
        val s = staffDay.value
        val r = s.rows[id] ?: return
        // Changed marks are a new request: under the old key the school would only repeat its old answer.
        staffDay.value = s.copy(rows = s.rows + (id to r.copy(status = status)), changed = true, message = null, key = StaffDayState.newKey())
    }

    fun staffAll(status: String) {
        val s = staffDay.value
        staffDay.value = s.copy(rows = s.rows.mapValues { it.value.copy(status = status) }, changed = true, message = null, key = StaffDayState.newKey())
    }

    fun saveStaffDay() {
        val s = staffDay.value
        val d = s.date ?: return
        if (s.busy || s.rows.isEmpty()) return
        staffDay.value = s.copy(busy = true, error = null)
        viewModelScope.launch {
            repo.saveStaffAttendance(d, s.rows, s.key)
                .onSuccess { r -> staffDay.value = staffDay.value.copy(busy = false, changed = false, message = r.message, key = StaffDayState.newKey(), page = staffDay.value.page?.copy(marked = true)) }
                .onFailure { e -> staffDay.value = staffDay.value.copy(busy = false, error = (e as? store.taleemerp.core.network.ApiError.Validation)?.fields?.values?.firstOrNull() ?: e.message) }
        }
    }

    /* ------------------------------------------------------------ Admission */

    val admission = MutableStateFlow(AdmissionState())

    fun openAdmission() {
        if (admission.value.done != null) admission.value = AdmissionState()
        if (admission.value.draft.admissionDate.isBlank()) admission.value = admission.value.copy(draft = admission.value.draft.copy(admissionDate = Formats.today()))
        jobs["admission"]?.cancel()
        jobs["admission"] = viewModelScope.launch {
            repo.admissionForm().collect { r ->
                admission.value = admission.value.copy(form = r).let { s ->
                    // First class picked for convenience only when there is exactly one.
                    val f = r.data
                    if (f != null && s.draft.classId == null && f.classes.size == 1) s.withClass(f.classes[0].id) else s
                }
            }
        }
    }

    private fun AdmissionState.withClass(id: Long): AdmissionState {
        val f = form.data ?: return this
        val cls = f.classes.firstOrNull { it.id == id } ?: return this
        return copy(draft = draft.copy(classId = id, sectionId = cls.sections.singleOrNull()?.id ?: cls.sections.firstOrNull()?.id, fees = feesFor(f, id)), errors = errors - "section_id")
    }

    fun admissionClass(id: Long) { admission.value = admission.value.withClass(id) }

    fun editAdmission(change: (AdmissionDraft) -> AdmissionDraft) {
        admission.value = admission.value.copy(draft = change(admission.value.draft), error = null)
    }

    fun admissionPhoto(uri: android.net.Uri) = attachPhoto { files!!.photo(uri) }
    fun admissionCamera(file: java.io.File) = attachPhoto { files!!.cameraPhoto(file) }
    fun admissionCameraTarget() = files?.newCameraTarget()

    private fun attachPhoto(make: suspend () -> store.taleemerp.core.data.ApiWriter.Upload) {
        if (files == null) return
        viewModelScope.launch {
            runCatching { make() }
                .onSuccess { up -> admission.value.draft.photo?.let { files.forget(listOf(it)) }; editAdmission { it.copy(photo = up) }; admission.value = admission.value.copy(errors = admission.value.errors - "photo") }
                .onFailure { e -> admission.value = admission.value.copy(errors = admission.value.errors + ("photo" to (e.message ?: "This picture could not be used."))) }
        }
    }

    fun admit(confirmDuplicate: Boolean = false) {
        val s = admission.value
        val form = s.form.data ?: return
        if (s.busy) return
        // Quick checks before sending; the website checks everything again.
        val local = buildMap {
            if (s.draft.name.isBlank()) put("name", "Enter the student's name.")
            if (s.draft.sectionId == null) put("section_id", "Choose a class.")
            if (form.settings.requirePhoto && s.draft.photo == null) put("photo", "A photo is required for admission.")
        }
        if (local.isNotEmpty()) { admission.value = s.copy(errors = local, error = "Please fill in the marked fields.", duplicate = null); return }
        admission.value = s.copy(busy = true, errors = emptyMap(), error = null, duplicate = null)
        viewModelScope.launch {
            repo.admit(s.draft.fields(form, confirmDuplicate), s.draft.photo, s.key)
                .onSuccess { r ->
                    s.draft.photo?.let { files?.forget(listOf(it)) }
                    lastClass = s.draft.classId
                    admission.value = admission.value.copy(busy = false, done = r.student, draft = AdmissionDraft(), key = AdmissionState.newKey())
                    if (vmStudentsLoaded()) search()
                }
                .onFailure { e ->
                    val v = e as? store.taleemerp.core.network.ApiError.Validation
                    val left = v?.fields?.get("left_student")?.toLongOrNull()
                    val same = v?.fields?.get("duplicate")
                    val dup = same ?: v?.fields?.get("b_form_no")?.takeIf { left != null }
                    admission.value = admission.value.copy(
                        busy = false,
                        duplicate = dup,
                        leftStudent = left,
                        mayAdmitAnyway = same != null,
                        errors = v?.fields.orEmpty() - "duplicate" - "left_student",
                        error = if (dup != null) null else if (v != null) "Please check the marked fields." else e.message,
                    )
                }
        }
    }

    fun dismissDuplicate() { admission.value = admission.value.copy(duplicate = null) }

    /** From the alert: the record he already has, with the re-admit box open. */
    fun openAndReadmit(id: Long) {
        dismissDuplicate()
        askedAtAdmission = id
        openStudent(id)
        readmit.openWhenLoaded(id)
    }

    private var askedAtAdmission: Long? = null

    fun admitAnother() {
        val keepClass = lastClass
        admission.value = AdmissionState(form = admission.value.form, draft = AdmissionDraft(admissionDate = Formats.today())).let { if (keepClass != null) it.withClass(keepClass) else it }
    }

    private var lastClass: Long? = null

    private fun vmStudentsLoaded() = students.value.data != null

    fun loadDashboard() = collect("dash", dashboard, repo.dashboard())
    fun loadStaff() = collect("staff", staff, repo.staff())
    /** Fees received in each of the last six months, from the school's own report. */
    val feeMonths = MutableStateFlow(Resource<List<MonthAmount>>())

    /** [reports]: this person may see the school's reports. */
    fun loadFees(reports: Boolean = false) {
        collect("fees", fees, repo.fees())
        if (!reports) return
        val today = Formats.today()
        val (from, to) = sixMonths(today)
        collect("months", feeMonths, repo.feeReport(from, to).map { r -> Resource(r.data?.let { monthAmounts(it, today) }, r.loading, r.error, r.savedAt, r.fromCache) })
    }
    fun loadNotices() = collect("notices", notices, repo.notices())

    fun open(a: Attachment) {
        val o = opener ?: return
        viewModelScope.launch { o.open(a).onFailure { tell(it.message, ok = false) } }
    }

    /* ------------------------------------------------------------ Students */

    val query = MutableStateFlow("")
    val classFilter = MutableStateFlow<Long?>(null)
    val students = MutableStateFlow(Resource<List<StudentRow>>())
    val studentsTotal = MutableStateFlow(0)
    val classes = MutableStateFlow<List<ClassOption>>(emptyList())
    val studentsPaging = MutableStateFlow(Paging(more = false))
    private var nextPage: Int? = null
    private var searchJob: Job? = null
    private var moreJob: Job? = null

    fun search(q: String = query.value, classId: Long? = classFilter.value, debounce: Boolean = false) {
        query.value = q
        classFilter.value = classId
        searchJob?.cancel()
        moreJob?.cancel() // a page of the old search must not land in the new list
        searchJob = viewModelScope.launch {
            if (debounce) delay(350)
            repo.students(q, classId, 1).collect { r ->
                students.value = Resource(r.data?.data, r.loading, r.error, r.savedAt, r.fromCache)
                r.data?.let { p ->
                    studentsTotal.value = p.total
                    nextPage = p.nextPage
                    studentsPaging.value = Paging(more = p.nextPage != null, loading = r.loading)
                    if (p.classes.isNotEmpty()) classes.value = p.classes
                }
            }
        }
    }

    /** The next page. Asked for by itself near the end of the list; after a failure, by "Show more". */
    fun moreStudents() {
        val page = nextPage ?: return
        if (studentsPaging.value.loading) return
        studentsPaging.value = Paging(more = true, loading = true)
        moreJob = viewModelScope.launch {
            repo.students(query.value, classFilter.value, page).collect { r ->
                if (r.loading) return@collect
                val p = r.data
                if (p == null) { studentsPaging.value = Paging(more = true, failed = true); return@collect }
                students.value = students.value.copy(data = students.value.data.orEmpty().plusNew(p.data) { it.id })
                nextPage = p.nextPage
                studentsPaging.value = Paging(more = p.nextPage != null)
            }
        }
    }

    val profileFor = MutableStateFlow<Long?>(null)
    val profile = MutableStateFlow(Resource<StudentProfile>())

    /** Back to school after leaving. */
    val readmit = ReadmitController(viewModelScope, writer) { id, message ->
        tell(message)
        // He was typed in at New admission first: that form is done with.
        if (askedAtAdmission == id) {
            admission.value.draft.photo?.let { files?.forget(listOf(it)) }
            admission.value = AdmissionState(form = admission.value.form)
        }
        if (profileFor.value == id) openStudent(id)
        if (vmStudentsLoaded()) search()
    }

    fun openStudent(id: Long?) {
        if (id != profileFor.value) readmit.clear()
        if (id != askedAtAdmission) askedAtAdmission = null
        profileFor.value = id
        if (id == null) { jobs["profile"]?.cancel(); profile.value = Resource(); return }
        collect("profile", profile, repo.student(id).onEach { r ->
            // Whoever is in a class has a roll number; only without one there may be something to do.
            val p = r.data
            if (!r.loading && p != null) { if (p.rollNo == null) readmit.load(id) else readmit.clear() }
        })
    }

    /* ------------------------------------------------------------ Notices */

    val noticeEditor = MutableStateFlow<NoticeEditor?>(null)

    fun newNotice() {
        noticeEditor.value = NoticeEditor(NoticeDraft(publishOn = notices.value.data?.today?.takeIf { it.isNotBlank() } ?: Formats.today()))
    }

    fun updateNotice(change: (NoticeDraft) -> NoticeDraft) {
        noticeEditor.value = noticeEditor.value?.let { it.copy(draft = change(it.draft), save = SaveState()) }
    }

    fun closeNotice() {
        if (noticeEditor.value?.save?.saving != true) noticeEditor.value = null
    }

    fun postNotice() {
        val ed = noticeEditor.value ?: return
        val d = ed.draft
        val problem = when {
            d.title.isBlank() -> "Write a title."
            d.body.isBlank() -> "Write the notice."
            d.audience == "classes" && d.classIds.isEmpty() -> "Choose at least one class."
            else -> null
        }
        if (problem != null) { noticeEditor.value = ed.copy(save = ed.save.copy(error = problem)); return }
        val save = ed.save.copy(saving = true, error = null)
        noticeEditor.value = ed.copy(save = save)
        viewModelScope.launch {
            val req = repo.noticeRequest(d)
            val o = saver?.save("notice", "Notice · ${d.title.take(40)}", req, save.key) { repo.save(req, save.key) }
                ?: repo.save(req, save.key).fold({ store.taleemerp.core.data.SaveOutcome.Sent(it) }, { store.taleemerp.core.data.SaveOutcome.Failed(it) })
            when (o) {
                is store.taleemerp.core.data.SaveOutcome.Sent -> { noticeEditor.value = null; tell(o.value.message ?: "Notice posted."); loadNotices() }
                store.taleemerp.core.data.SaveOutcome.Queued -> { noticeEditor.value = null; tell(store.taleemerp.core.data.OfflineSaver.QUEUED) }
                is store.taleemerp.core.data.SaveOutcome.Failed -> noticeEditor.value = noticeEditor.value?.copy(save = save.copy(saving = false, error = o.error.message))
            }
        }
    }

    fun deleteNotice(id: Long) {
        viewModelScope.launch { repo.deleteNotice(id).onSuccess { r -> tell(r.message); loadNotices() }.onFailure { tell(it.message, ok = false) } }
    }
}
