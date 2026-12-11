package store.taleemerp.app.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import store.taleemerp.app.AttachmentOpener
import store.taleemerp.app.ui.teacher.SaveState
import store.taleemerp.core.data.AdminRepository
import store.taleemerp.core.data.NoticeDraft
import store.taleemerp.core.data.Resource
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

data class NoticeEditor(val draft: NoticeDraft, val save: SaveState = SaveState())

class AdminViewModel(
    private val repo: AdminRepository,
    private val opener: AttachmentOpener?,
    private val saver: store.taleemerp.core.data.OfflineSaver? = null,
) : ViewModel() {
    val dashboard = MutableStateFlow(Resource<AdminDashboard>())
    val staff = MutableStateFlow(Resource<ListOf<StaffRow>>())
    val fees = MutableStateFlow(Resource<FeesBoard>())
    val notices = MutableStateFlow(Resource<NoticesBoard>())
    val notice = MutableStateFlow<String?>(null)
    private val jobs = mutableMapOf<String, Job>()
    private var noticeJob: Job? = null

    private fun <T> collect(name: String, target: MutableStateFlow<Resource<T>>, flow: Flow<Resource<T>>) {
        jobs[name]?.cancel()
        jobs[name] = viewModelScope.launch { flow.collect { target.value = it } }
    }

    private fun tell(message: String?) {
        notice.value = message
        noticeJob?.cancel()
        noticeJob = viewModelScope.launch { delay(5_000); notice.value = null }
    }

    fun loadDashboard() = collect("dash", dashboard, repo.dashboard())
    fun loadStaff() = collect("staff", staff, repo.staff())
    fun loadFees() = collect("fees", fees, repo.fees())
    fun loadNotices() = collect("notices", notices, repo.notices())

    fun open(a: Attachment) {
        val o = opener ?: return
        viewModelScope.launch { o.open(a).onFailure { tell(it.message) } }
    }

    /* ------------------------------------------------------------ Students */

    val query = MutableStateFlow("")
    val classFilter = MutableStateFlow<Long?>(null)
    val students = MutableStateFlow(Resource<List<StudentRow>>())
    val studentsTotal = MutableStateFlow(0)
    val classes = MutableStateFlow<List<ClassOption>>(emptyList())
    val studentsMore = MutableStateFlow(false)
    private var nextPage: Int? = null
    private var searchJob: Job? = null

    fun search(q: String = query.value, classId: Long? = classFilter.value, debounce: Boolean = false) {
        query.value = q
        classFilter.value = classId
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounce) delay(350)
            repo.students(q, classId, 1).collect { r ->
                students.value = Resource(r.data?.data, r.loading, r.error, r.savedAt, r.fromCache)
                r.data?.let { p -> studentsTotal.value = p.total; nextPage = p.nextPage; studentsMore.value = p.nextPage != null; if (p.classes.isNotEmpty()) classes.value = p.classes }
            }
        }
    }

    fun moreStudents() {
        val page = nextPage ?: return
        nextPage = null
        studentsMore.value = false
        viewModelScope.launch {
            repo.students(query.value, classFilter.value, page).collect { r ->
                if (r.loading) return@collect
                r.data?.let { p ->
                    val have = students.value.data.orEmpty()
                    students.value = students.value.copy(data = have + p.data.filter { n -> have.none { it.id == n.id } })
                    nextPage = p.nextPage
                    studentsMore.value = p.nextPage != null
                }
            }
        }
    }

    val profileFor = MutableStateFlow<Long?>(null)
    val profile = MutableStateFlow(Resource<StudentProfile>())

    fun openStudent(id: Long?) {
        profileFor.value = id
        if (id == null) { jobs["profile"]?.cancel(); profile.value = Resource(); return }
        collect("profile", profile, repo.student(id))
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
        viewModelScope.launch { repo.deleteNotice(id).onSuccess { r -> tell(r.message); loadNotices() }.onFailure { tell(it.message) } }
    }
}
