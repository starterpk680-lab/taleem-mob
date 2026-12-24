package store.taleemerp.app.ui.teacher

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import store.taleemerp.app.AttachmentOpener
import store.taleemerp.app.TeacherFiles
import store.taleemerp.app.ui.parent.Paging
import store.taleemerp.app.ui.parent.plusNew
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.data.DiaryDraft
import store.taleemerp.core.data.HomeworkDraft
import store.taleemerp.core.data.OfflineSaver
import store.taleemerp.core.data.OutboxRequest
import store.taleemerp.core.data.Resource
import store.taleemerp.core.data.SaveOutcome
import store.taleemerp.core.data.SubmissionDrafts
import store.taleemerp.core.data.TeacherRepository
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.CheckData
import store.taleemerp.core.network.CheckStudent
import store.taleemerp.core.network.RegisterSheet
import store.taleemerp.core.network.SaveResult
import store.taleemerp.core.network.TeacherDiary
import store.taleemerp.core.network.TeacherHome
import store.taleemerp.core.network.TeacherHomework
import store.taleemerp.core.network.TeacherOptions
import store.taleemerp.core.util.Formats

/** Something being saved: shows progress and errors; the key makes retries safe and changes when the content changes. */
data class SaveState(val saving: Boolean = false, val error: String? = null, val key: String = SubmissionDrafts.newKey())

@Immutable
data class DiaryEditor(val draft: DiaryDraft, val photos: List<ApiWriter.Upload> = emptyList(), val busy: Boolean = false, val save: SaveState = SaveState())

@Immutable
data class HomeworkEditor(val draft: HomeworkDraft, val files: List<ApiWriter.Upload> = emptyList(), val busy: Boolean = false, val save: SaveState = SaveState())

@Immutable
data class ReviewUi(val student: CheckStudent, val feedback: String = "", val save: SaveState = SaveState())

/** The list with the ticks that were set on this phone. */
internal fun CheckData.with(ticks: Map<Long, String?>): CheckData = copy(students = students.map { s -> if (ticks.containsKey(s.id)) s.copy(status = ticks[s.id]) else s })

class TeacherViewModel(
    private val repo: TeacherRepository,
    private val opener: AttachmentOpener?,
    private val files: TeacherFiles?,
    private val saver: OfflineSaver? = null,
) : ViewModel() {
    /** Sends now; with no signal keeps it on the phone and sends it later by itself. */
    private suspend fun persist(kind: String, title: String, req: OutboxRequest, key: String): SaveOutcome<SaveResult> =
        saver?.save(kind, title, req, key) { repo.save(req, key) }
            ?: repo.save(req, key).fold({ SaveOutcome.Sent(it) }, { SaveOutcome.Failed(it) })

    val home = MutableStateFlow(Resource<TeacherHome>())
    val options = MutableStateFlow(Resource<TeacherOptions>())

    /** Short "saved" message shown at the top of the current screen. */
    val notice = MutableStateFlow<Told?>(null)
    private var noticeJob: Job? = null
    private val jobs = mutableMapOf<String, Job>()

    private fun <T> collect(name: String, target: MutableStateFlow<Resource<T>>, flow: kotlinx.coroutines.flow.Flow<Resource<T>>, onFresh: (T) -> Unit = {}) {
        jobs[name]?.cancel()
        jobs[name] = viewModelScope.launch {
            flow.collect { r ->
                target.value = r
                if (!r.loading && r.error == null) r.data?.let(onFresh)
            }
        }
    }

    private fun tell(message: String?, ok: Boolean = true) {
        notice.value = message?.let { Told(it, ok) }
        noticeJob?.cancel()
        noticeJob = viewModelScope.launch { delay(5_000); notice.value = null }
    }

    fun loadHome() = collect("home", home, repo.home())

    fun cameraTarget(): Pair<File, Uri>? = files?.newCameraTarget()

    fun loadOptions() {
        if (options.value.data == null || options.value.error != null) collect("options", options, repo.options())
    }

    fun open(a: Attachment) {
        val o = opener ?: return
        viewModelScope.launch { o.open(a).onFailure { tell(it.message, ok = false) } }
    }

    /* ------------------------------------------------------------ Attendance */

    val sectionId = MutableStateFlow<Long?>(null)
    val register = MutableStateFlow(Resource<RegisterSheet>())
    val marks = MutableStateFlow<Map<Long, String>>(emptyMap())
    val reason = MutableStateFlow("")
    val attendanceSave = MutableStateFlow(SaveState())
    private var marksEdited = false

    fun openRegister(section: Long?) {
        sectionId.value = section
        marks.value = emptyMap()
        marksEdited = false
        reason.value = ""
        attendanceSave.value = SaveState()
        if (section == null) return
        collect("register", register, repo.register(section)) { sheet ->
            // Fill from the server unless the teacher already started marking.
            if (!marksEdited) marks.value = sheet.students.mapNotNull { s -> s.status?.let { s.id to it } }.toMap()
        }
    }

    fun mark(student: Long, status: String) {
        marksEdited = true
        marks.value = marks.value + (student to status)
        attendanceSave.value = SaveState()
    }

    /** Everyone not yet marked becomes present. */
    fun markRestPresent() {
        val sheet = register.value.data ?: return
        marksEdited = true
        marks.value = sheet.students.associate { it.id to (marks.value[it.id] ?: "present") }
        attendanceSave.value = SaveState()
    }

    fun saveAttendance() {
        val sheet = register.value.data ?: return
        val section = sectionId.value ?: return
        val left = sheet.students.count { it.id !in marks.value }
        if (left > 0) {
            attendanceSave.value = attendanceSave.value.copy(error = "Mark every student before saving ($left left).")
            return
        }
        if (sheet.needsReason && reason.value.isBlank()) {
            attendanceSave.value = attendanceSave.value.copy(error = "Give a reason for changing submitted attendance.")
            return
        }
        val state = attendanceSave.value.copy(saving = true, error = null)
        attendanceSave.value = state
        viewModelScope.launch {
            val title = "Attendance · ${sheet.section.label} · ${Formats.date(sheet.date)}"
            when (val o = persist("attendance", title, repo.attendanceRequest(section, sheet.date, marks.value, reason.value), state.key)) {
                is SaveOutcome.Sent -> {
                    attendanceSave.value = SaveState()
                    marksEdited = false
                    tell(o.value.message ?: "Attendance saved.")
                    openRegister(section)
                    loadHome()
                }
                SaveOutcome.Queued -> { attendanceSave.value = state.copy(saving = false); tell(OfflineSaver.QUEUED) }
                is SaveOutcome.Failed -> attendanceSave.value = state.copy(saving = false, error = o.error.message)
            }
        }
    }

    /* ------------------------------------------------------------ Diary */

    val diary = MutableStateFlow(Resource<List<TeacherDiary>>())
    val diaryPaging = MutableStateFlow(Paging(more = false))
    private var diaryNext: Long? = null
    val diaryEditor = MutableStateFlow<DiaryEditor?>(null)

    fun loadDiary() {
        jobs["diary"]?.cancel()
        jobs["diary-more"]?.cancel()
        jobs["diary"] = viewModelScope.launch {
            repo.diary().collect { r ->
                diary.value = Resource(r.data?.data, r.loading, r.error, r.savedAt, r.fromCache)
                r.data?.let { diaryNext = it.nextBeforeId; diaryPaging.value = Paging(more = it.nextBeforeId != null, loading = r.loading) }
            }
        }
    }

    fun moreDiary() {
        val before = diaryNext ?: return
        if (diaryPaging.value.loading) return
        diaryPaging.value = Paging(more = true, loading = true)
        jobs["diary-more"] = viewModelScope.launch {
            repo.diary(before).collect { r ->
                if (r.loading) return@collect
                val page = r.data
                if (page == null) { diaryPaging.value = Paging(more = true, failed = true); return@collect }
                diary.value = diary.value.copy(data = diary.value.data.orEmpty().plusNew(page.data) { it.id })
                diaryNext = page.nextBeforeId
                diaryPaging.value = Paging(more = page.nextBeforeId != null)
            }
        }
    }

    fun newDiary() {
        loadOptions()
        val classes = options.value.data?.diaryClasses.orEmpty()
        diaryEditor.value = DiaryEditor(DiaryDraft(classId = classes.singleOrNull()?.id, sectionId = classes.singleOrNull()?.sections?.singleOrNull()?.id, date = Formats.today()))
    }

    fun editDiary(d: TeacherDiary) {
        loadOptions()
        diaryEditor.value = DiaryEditor(DiaryDraft(d.id, d.classId, d.sectionId, d.subjectId, d.date, d.title.orEmpty(), d.body, d.status == "published"))
    }

    fun updateDiary(change: (DiaryDraft) -> DiaryDraft) {
        diaryEditor.value = diaryEditor.value?.let { it.copy(draft = change(it.draft), save = SaveState()) }
    }

    fun closeDiary() {
        diaryEditor.value?.let { if (!it.save.saving) { files?.forget(it.photos); diaryEditor.value = null } }
    }

    fun addDiaryPhotos(uris: List<Uri>) = addTo(diaryEditor, uris.map { u -> suspend { files!!.photo(u) } }, 3, { it.photos }, { e, l -> e.copy(photos = l, busy = false) }, { e, b -> e.copy(busy = b) }) { e, err -> e.copy(busy = false, save = e.save.copy(error = err)) }

    fun addDiaryCamera(f: File) = addTo(diaryEditor, listOf(suspend { files!!.cameraPhoto(f) }), 3, { it.photos }, { e, l -> e.copy(photos = l, busy = false) }, { e, b -> e.copy(busy = b) }) { e, err -> e.copy(busy = false, save = e.save.copy(error = err)) }

    fun removeDiaryPhoto(p: ApiWriter.Upload) {
        store.taleemerp.app.Discard.file(p.file)
        diaryEditor.value = diaryEditor.value?.let { it.copy(photos = it.photos - p, save = SaveState()) }
    }

    fun saveDiary(publish: Boolean) {
        val ed = diaryEditor.value ?: return
        val d = ed.draft.copy(publish = publish)
        val problem = when {
            d.classId == null -> "Choose the class."
            d.body.isBlank() -> "Write what was done in class or the work for today."
            else -> null
        }
        if (problem != null) {
            diaryEditor.value = ed.copy(save = ed.save.copy(error = problem))
            return
        }
        val save = ed.save.copy(saving = true, error = null)
        diaryEditor.value = ed.copy(draft = d, save = save)
        viewModelScope.launch {
            when (val o = persist("diary", "Diary · ${d.title.ifBlank { d.body }.take(40)}", repo.diaryRequest(d, ed.photos), save.key)) {
                is SaveOutcome.Sent -> {
                    files?.forget(ed.photos)
                    diaryEditor.value = null
                    tell(o.value.message ?: "Saved.")
                    loadDiary()
                    loadHome()
                }
                SaveOutcome.Queued -> { files?.forget(ed.photos); diaryEditor.value = null; tell(OfflineSaver.QUEUED) }
                is SaveOutcome.Failed -> diaryEditor.value = diaryEditor.value?.copy(save = save.copy(saving = false, error = o.error.message))
            }
        }
    }

    fun deleteDiary(id: Long) {
        viewModelScope.launch {
            repo.deleteDiary(id).onSuccess { r -> tell(r.message ?: "Removed."); loadDiary() }.onFailure { e -> tell(e.message, ok = false) }
        }
    }

    /* ------------------------------------------------------------ Homework */

    val homework = MutableStateFlow(Resource<List<TeacherHomework>>())
    val homeworkEditor = MutableStateFlow<HomeworkEditor?>(null)
    val checkFor = MutableStateFlow<Long?>(null)
    val check = MutableStateFlow(Resource<CheckData>())
    val checkMarks = MutableStateFlow<Map<Long, String?>>(emptyMap())
    val checkSave = MutableStateFlow(SaveState())
    val review = MutableStateFlow<ReviewUi?>(null)

    fun loadHomework() {
        jobs["homework"]?.cancel()
        jobs["homework"] = viewModelScope.launch {
            repo.homework().collect { r -> homework.value = Resource(r.data?.data, r.loading, r.error, r.savedAt, r.fromCache) }
        }
    }

    fun newHomework() {
        loadOptions()
        val classes = options.value.data?.homeworkClasses.orEmpty()
        val today = Formats.today()
        homeworkEditor.value = HomeworkEditor(HomeworkDraft(classId = classes.singleOrNull()?.id, sectionId = classes.singleOrNull()?.sections?.singleOrNull()?.id, assignedOn = today, dueOn = Formats.addDays(today, 1)))
    }

    fun editHomework(h: TeacherHomework) {
        loadOptions()
        homeworkEditor.value = HomeworkEditor(HomeworkDraft(h.id, h.classId, h.sectionId, h.subjectId, h.title, h.description.orEmpty(), h.assignedOn ?: Formats.today(), h.dueOn, h.submissionType, h.allowResubmit))
    }

    fun updateHomework(change: (HomeworkDraft) -> HomeworkDraft) {
        homeworkEditor.value = homeworkEditor.value?.let { it.copy(draft = change(it.draft), save = SaveState()) }
    }

    fun closeHomework() {
        homeworkEditor.value?.let { if (!it.save.saving) { files?.forget(it.files); homeworkEditor.value = null } }
    }

    fun addHomeworkPhotos(uris: List<Uri>) = addTo(homeworkEditor, uris.map { u -> suspend { files!!.photo(u) } }, 3, { it.files }, { e, l -> e.copy(files = l, busy = false) }, { e, b -> e.copy(busy = b) }) { e, err -> e.copy(busy = false, save = e.save.copy(error = err)) }

    fun addHomeworkCamera(f: File) = addTo(homeworkEditor, listOf(suspend { files!!.cameraPhoto(f) }), 3, { it.files }, { e, l -> e.copy(files = l, busy = false) }, { e, b -> e.copy(busy = b) }) { e, err -> e.copy(busy = false, save = e.save.copy(error = err)) }

    fun addHomeworkPdf(uri: Uri) = addTo(homeworkEditor, listOf(suspend { files!!.pdf(uri) }), 3, { it.files }, { e, l -> e.copy(files = l, busy = false) }, { e, b -> e.copy(busy = b) }) { e, err -> e.copy(busy = false, save = e.save.copy(error = err)) }

    fun removeHomeworkFile(f: ApiWriter.Upload) {
        store.taleemerp.app.Discard.file(f.file)
        homeworkEditor.value = homeworkEditor.value?.let { it.copy(files = it.files - f, save = SaveState()) }
    }

    fun saveHomework() {
        val ed = homeworkEditor.value ?: return
        val h = ed.draft
        val problem = when {
            h.classId == null -> "Choose the class."
            h.title.isBlank() -> "Write what the homework is."
            h.dueOn < h.assignedOn -> "The due date cannot be before today."
            else -> null
        }
        if (problem != null) {
            homeworkEditor.value = ed.copy(save = ed.save.copy(error = problem))
            return
        }
        val save = ed.save.copy(saving = true, error = null)
        homeworkEditor.value = ed.copy(save = save)
        viewModelScope.launch {
            when (val o = persist("homework", "Homework · ${h.title.take(40)}", repo.homeworkRequest(h, ed.files), save.key)) {
                is SaveOutcome.Sent -> {
                    files?.forget(ed.files)
                    homeworkEditor.value = null
                    tell(o.value.message ?: "Saved.")
                    loadHomework()
                    loadHome()
                }
                SaveOutcome.Queued -> { files?.forget(ed.files); homeworkEditor.value = null; tell(OfflineSaver.QUEUED) }
                is SaveOutcome.Failed -> homeworkEditor.value = homeworkEditor.value?.copy(save = save.copy(saving = false, error = o.error.message))
            }
        }
    }

    fun deleteHomework(id: Long) {
        viewModelScope.launch {
            repo.deleteHomework(id).onSuccess { r -> tell(r.message ?: "Removed."); if (checkFor.value == id) checkFor.value = null; loadHomework() }.onFailure { e -> tell(e.message, ok = false) }
        }
    }

    fun openCheck(id: Long?) {
        checkFor.value = id
        checkMarks.value = emptyMap()
        checkSave.value = SaveState()
        review.value = null
        if (id != null) collect("check", check, repo.check(id))
    }

    fun setCheck(student: Long, status: String?) {
        if (checkSave.value.saving) return
        checkMarks.value = checkMarks.value + (student to status)
        checkSave.value = SaveState()
    }

    fun saveChecks() {
        val id = checkFor.value ?: return
        if (checkMarks.value.isEmpty()) return
        if (checkSave.value.saving) return
        val sent = checkMarks.value
        val state = checkSave.value.copy(saving = true, error = null)
        checkSave.value = state
        viewModelScope.launch {
            val title = "Homework checks · ${check.value.data?.homework?.title?.take(40) ?: "homework"}"
            val o = persist("checks", title, repo.checksRequest(id, sent), state.key)
            // The answer may come after the teacher went back or opened other homework: that stays as it is.
            val here = checkFor.value == id
            when (o) {
                is SaveOutcome.Sent -> { if (here) openCheck(id); tell(o.value.message); loadHomework() }
                SaveOutcome.Queued -> {
                    if (here) { check.value = check.value.let { r -> r.copy(data = r.data?.with(sent)) }; checkSave.value = SaveState(); checkMarks.value = emptyMap() }
                    tell(OfflineSaver.QUEUED)
                }
                is SaveOutcome.Failed -> if (here) checkSave.value = state.copy(saving = false, error = o.error.message) else tell("Homework marks were not saved: ${o.error.message}", ok = false)
            }
        }
    }

    /** The open homework again from the school; ticks that are not saved yet stay. */
    fun refreshCheck() { checkFor.value?.let { collect("check", check, repo.check(it)) } }

    fun openReview(s: CheckStudent?) {
        review.value = s?.let { ReviewUi(it) }
    }

    fun setFeedback(text: String) {
        review.value = review.value?.let { it.copy(feedback = text.take(1000), save = SaveState()) }
    }

    fun decide(complete: Boolean) {
        val r = review.value ?: return
        val sub = r.student.submission ?: return
        if (!complete && r.feedback.isBlank()) {
            review.value = r.copy(save = r.save.copy(error = "Write what needs to be corrected."))
            return
        }
        val state = r.save.copy(saving = true, error = null)
        review.value = r.copy(save = state)
        viewModelScope.launch {
            val title = (if (complete) "Checked: " else "Returned: ") + r.student.name
            when (val o = persist("review", title, repo.reviewRequest(sub.id, complete, r.feedback), state.key)) {
                is SaveOutcome.Sent -> { review.value = null; tell(o.value.message); refreshCheck(); loadHomework(); loadHome() }
                SaveOutcome.Queued -> { review.value = null; tell(OfflineSaver.QUEUED) }
                is SaveOutcome.Failed -> review.value = review.value?.copy(save = state.copy(saving = false, error = o.error.message))
            }
        }
    }

    /* ------------------------------------------------------------ helpers */

    private fun <E> addTo(
        target: MutableStateFlow<E?>,
        imports: List<suspend () -> ApiWriter.Upload>,
        max: Int,
        current: (E) -> List<ApiWriter.Upload>,
        withList: (E, List<ApiWriter.Upload>) -> E,
        withBusy: (E, Boolean) -> E,
        withError: (E, String) -> E,
    ) {
        val ed = target.value ?: return
        if (files == null || imports.isEmpty()) return
        val room = max - current(ed).size
        if (room <= 0) {
            target.value = withError(ed, "You can attach up to $max files.")
            return
        }
        target.value = withBusy(ed, true)
        viewModelScope.launch {
            val added = mutableListOf<ApiWriter.Upload>()
            var error: String? = null
            for (imp in imports.take(room)) {
                try {
                    added += imp()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    error = e.message ?: "This file could not be added."
                }
            }
            val now = target.value ?: run { files.forget(added); return@launch }
            var next = withList(now, current(now) + added)
            if (imports.size > room) error = "Only $max files can be attached. The extra ones were left out."
            error?.let { next = withError(next, it) }
            target.value = next
        }
    }
}
