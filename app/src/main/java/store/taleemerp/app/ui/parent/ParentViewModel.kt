package store.taleemerp.app.ui.parent

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import android.net.Uri
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import store.taleemerp.app.AttachmentOpener
import store.taleemerp.app.HandInFiles
import store.taleemerp.core.data.DraftFile
import store.taleemerp.core.data.SubmissionDraft
import store.taleemerp.core.data.SubmissionDrafts
import store.taleemerp.core.data.SubmissionUploader
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.HomeworkItem
import store.taleemerp.core.network.Submission
import store.taleemerp.core.util.HandInRules
import java.io.File
import store.taleemerp.core.data.AccountStore
import store.taleemerp.core.data.PortalRepository
import store.taleemerp.core.data.Resource
import store.taleemerp.core.data.SessionRepository
import store.taleemerp.core.network.AttendanceMonth
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.Child
import store.taleemerp.core.network.DiaryItem
import store.taleemerp.core.network.ExamResult
import store.taleemerp.core.network.FeesPage
import store.taleemerp.core.network.HomeworkPage
import store.taleemerp.core.network.NoticeItem
import store.taleemerp.core.network.Period
import store.taleemerp.core.network.PortalSummary
import store.taleemerp.core.util.Formats

/**
 * Data for the parent / student screens. Each screen loads on first view
 * (saved copy first, then a quiet refresh) and reloads when the selected
 * child changes.
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ParentViewModel(
    session: SessionRepository,
    private val store: AccountStore,
    private val repo: PortalRepository,
    private val opener: AttachmentOpener,
    private val drafts: SubmissionDrafts? = null,
    private val uploader: SubmissionUploader? = null,
    private val files: HandInFiles? = null,
    private val saver: store.taleemerp.core.data.OfflineSaver? = null,
) : ViewModel() {
    val children: StateFlow<List<Child>> = session.me.map { me -> me?.children.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, session.me.value?.children.orEmpty())

    /** The school has linked no child to this account. */
    val noChild: StateFlow<Boolean> = session.me.map { it != null && it.children.isEmpty() }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val activeKey = store.activeKeyFlow.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The chosen child (remembered per school account), defaulting to the first. */
    val childId: StateFlow<Long?> = activeKey.flatMapLatest { key -> if (key == null) flowOf(null) else store.selectedChild(key) }
        .let { saved -> combine(saved, children) { id, list -> list.firstOrNull { it.id == id }?.id ?: list.firstOrNull()?.id } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, children.value.firstOrNull()?.id)

    fun selectChild(id: Long) {
        viewModelScope.launch { activeKey.value?.let { store.setSelectedChild(it, id) } }
    }

    val summary = MutableStateFlow(Resource<PortalSummary>())
    val diary = MutableStateFlow(Resource<List<DiaryItem>>())
    val diaryPaging = MutableStateFlow(Paging(more = false))
    private var diaryNext: String? = null
    val homework = MutableStateFlow(Resource<HomeworkPage>())
    val attendance = MutableStateFlow(Resource<AttendanceMonth>())
    val month = MutableStateFlow(Formats.thisMonth())
    val results = MutableStateFlow(Resource<List<ExamResult>>())
    val fees = MutableStateFlow(Resource<FeesPage>())
    val timetable = MutableStateFlow(Resource<List<Period>>())
    val notices = MutableStateFlow(Resource<List<NoticeItem>>())
    val openError = MutableStateFlow<String?>(null)

    private val jobs = mutableMapOf<String, Job>()
    private var loadedFor = mutableMapOf<String, Long?>()

    private fun <T, R> run(key: String, flow: Flow<Resource<T>>, target: MutableStateFlow<Resource<R>>, after: (Resource<T>) -> Unit = {}, map: (T) -> R) {
        jobs[key]?.cancel()
        jobs[key] = viewModelScope.launch {
            flow.collect { r -> target.value = Resource(r.data?.let(map), r.loading, r.error, r.savedAt, r.fromCache); after(r) }
        }
    }

    /** Loads a screen once per child; [force] refreshes (pull to refresh). */
    fun load(screen: String, force: Boolean = false) {
        val child = childId.value
        if (!force && loadedFor[screen] == child && loadedFor.containsKey(screen)) return
        loadedFor[screen] = child
        if (screen != "notices" && child == null) return
        when (screen) {
            "home" -> run(screen, repo.summary(child!!), summary) { it }
            "diary" -> {
                jobs["diary-more"]?.cancel() // older entries of another child must not land in this list
                run(screen, repo.diary(child!!), diary, after = { r -> r.data?.let { diaryNext = it.nextBefore; diaryPaging.value = Paging(more = it.nextBefore != null, loading = r.loading) } }) { it.data }
            }
            "homework" -> run(screen, repo.homework(child!!), homework) { it }
            "attendance" -> run(screen, repo.attendance(child!!, month.value), attendance) { it }
            "results" -> run(screen, repo.results(child!!), results) { it.data }
            "fees" -> run(screen, repo.fees(child!!), fees) { it }
            "timetable" -> run(screen, repo.timetable(child!!), timetable) { it.data }
            "notices" -> run(screen, repo.notices(), notices) { it.data }
        }
    }

    /** Older diary entries (pages of 30). */
    fun loadMoreDiary() {
        val child = childId.value ?: return
        val before = diaryNext ?: return
        if (diaryPaging.value.loading) return
        diaryPaging.value = Paging(more = true, loading = true)
        jobs["diary-more"]?.cancel()
        jobs["diary-more"] = viewModelScope.launch {
            repo.diary(child, before).collect { r ->
                if (r.loading) return@collect
                val page = r.data
                if (page == null) { diaryPaging.value = Paging(more = true, failed = true); return@collect }
                diary.value = diary.value.copy(data = diary.value.data.orEmpty().plusNew(page.data) { it.id })
                diaryNext = page.nextBefore
                diaryPaging.value = Paging(more = page.nextBefore != null)
            }
        }
    }

    fun shiftMonth(delta: Int) {
        val next = Formats.shiftMonth(month.value, delta)
        if (next > Formats.thisMonth()) return
        month.value = next
        load("attendance", force = true)
    }

    /* ------------------------------------------------------------ Hand-in */

    /** The hand-in sheet that is open (null when closed). */
    val handIn = MutableStateFlow<HandInUi?>(null)

    /** Homework of the selected child with unsent work saved on this phone. */
    val pendingDrafts = MutableStateFlow<Set<Long>>(emptySet())

    /** Hand-ins kept on the phone for lack of signal; Android sends them by itself. */
    val waiting: StateFlow<Set<Long>> = (saver?.outbox?.items ?: flowOf(emptyList()))
        .combine(activeKey) { items, k -> k to items }
        .combine(childId) { (k, items), c -> items.filter { it.account == k && it.ref?.startsWith("handin:$c:") == true && !it.refused }.mapNotNull { it.ref?.substringAfterLast(':')?.toLongOrNull() }.toSet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val draftLock = Mutex()
    private var bodySave: Job? = null

    fun refreshPending() {
        val d = drafts ?: return
        viewModelScope.launch {
            val account = store.active()?.key ?: return@launch
            val child = childId.value ?: return@launch
            pendingDrafts.value = d.pending(account, child)
        }
    }

    fun startHandIn(h: HomeworkItem) {
        val d = drafts ?: return
        val child = childId.value ?: return
        viewModelScope.launch {
            val account = store.active()?.key ?: return@launch
            val draft = d.read(account, child, h.id) ?: SubmissionDraft(child, h.id)
            handIn.value = HandInUi(h, draft)
        }
    }

    fun closeHandIn() {
        val ui = handIn.value ?: return
        if (ui.sending) return
        handIn.value = null
        viewModelScope.launch {
            bodySave?.join()
            val account = store.active()?.key ?: return@launch
            if (ui.draft.isEmpty) drafts?.delete(account, ui.draft.childId, ui.draft.homeworkId)
            refreshPending()
        }
    }

    /** Changes the open draft, saves it on the phone, and starts a new retry key (the content changed). */
    private suspend fun change(block: suspend (SubmissionDraft) -> SubmissionDraft) = draftLock.withLock {
        val ui = handIn.value ?: return@withLock
        val account = store.active()?.key ?: return@withLock
        val next = block(ui.draft).copy(key = SubmissionDrafts.newKey())
        val saved = drafts?.write(account, next) ?: next
        handIn.value = handIn.value?.takeIf { it.homework.id == saved.homeworkId }?.copy(draft = saved, error = null)
    }

    fun setBody(text: String) {
        val ui = handIn.value ?: return
        handIn.value = ui.copy(draft = ui.draft.copy(body = text.take(5000)), error = null)
        bodySave?.cancel()
        bodySave = viewModelScope.launch {
            delay(400)
            change { it.copy(body = handIn.value?.draft?.body ?: it.body) }
        }
    }

    private fun addFiles(importer: suspend (account: String, child: Long, homework: Long) -> List<DraftFile>) {
        val ui = handIn.value ?: return
        val room = SubmissionDrafts.MAX_FILES - ui.draft.files.size
        if (room <= 0) {
            handIn.value = ui.copy(error = "You can attach up to ${SubmissionDrafts.MAX_FILES} files.")
            return
        }
        handIn.value = ui.copy(busy = true, error = null)
        viewModelScope.launch {
            val account = store.active()?.key
            val added = if (account == null) Result.success(emptyList()) else runCatching { importer(account, ui.draft.childId, ui.draft.homeworkId) }
            val list = added.getOrNull()
            if (list == null) {
                handIn.value = handIn.value?.copy(busy = false, error = added.exceptionOrNull()?.message ?: "This file could not be added.")
                return@launch
            }
            val keep = list.take(room)
            for (extra in list.drop(room)) drafts?.removeFile(extra)
            change { d -> d.copy(files = d.files + keep) }
            handIn.value = handIn.value?.copy(busy = false, error = if (list.size > room) "Only ${SubmissionDrafts.MAX_FILES} files can be sent. The extra ones were left out." else null)
        }
    }

    fun addPhotos(uris: List<Uri>) {
        val f = files ?: return
        if (uris.isEmpty()) return
        addFiles { a, c, h -> uris.map { f.importPhoto(a, c, h, it) } }
    }

    fun addCameraPhoto(file: File) {
        val f = files ?: return
        addFiles { a, c, h -> listOf(f.importCameraPhoto(a, c, h, file)) }
    }

    fun addPdf(uri: Uri) {
        val f = files ?: return
        addFiles { a, c, h -> listOf(f.importPdf(a, c, h, uri)) }
    }

    fun removeFile(file: DraftFile) {
        viewModelScope.launch {
            change { d -> d.copy(files = d.files - file) }
            drafts?.removeFile(file)
        }
    }

    /** New camera photo target (kept by the screen across Android stopping the app). */
    fun cameraTarget(): Pair<File, Uri>? = files?.newCameraTarget()

    fun send() {
        val ui = handIn.value ?: return
        val up = uploader ?: return
        if (ui.sending || ui.busy) return
        HandInRules.problem(ui.homework.submissionType, ui.draft.body, ui.draft.files)?.let {
            handIn.value = ui.copy(error = it)
            return
        }
        handIn.value = ui.copy(sending = true, progress = 0f, error = null)
        viewModelScope.launch {
            bodySave?.join()
            val draft = handIn.value?.draft ?: return@launch
            val result = up.send(draft) { p -> handIn.value = handIn.value?.copy(progress = p) }
            val sub = result.getOrNull()
            if (sub != null) {
                    store.active()?.key?.let { k -> drafts?.delete(k, draft.childId, draft.homeworkId) }
                    handIn.value = handIn.value?.copy(sending = false, progress = 1f, sent = sub)
                    // Show the new status at once, then refresh quietly.
                    homework.value = homework.value.copy(data = homework.value.data?.let { p ->
                        p.copy(upcoming = p.upcoming.map { if (it.id == draft.homeworkId) it.copy(submission = sub) else it }, past = p.past.map { if (it.id == draft.homeworkId) it.copy(submission = sub) else it })
                    })
                    refreshPending()
                    load("homework", force = true)
                    load("home", force = true)
            } else {
                    val e = result.exceptionOrNull()
                    val offline = e is ApiError.Offline || e is ApiError.Timeout
                    val sv = saver
                    if (offline && sv != null) {
                        val account = store.active()?.key
                        // Kept in the outbox (files copied) with the same key, so it can never arrive twice.
                        sv.save("handin", "Hand-in · ${ui.homework.title.take(40)}", up.request(draft), draft.key, "handin:${draft.childId}:${draft.homeworkId}") { Result.failure<Unit>(e) }
                        account?.let { drafts?.delete(it, draft.childId, draft.homeworkId) }
                        handIn.value = handIn.value?.copy(sending = false, progress = 0f, queued = true)
                        refreshPending()
                        return@launch
                    }
                    handIn.value = handIn.value?.copy(sending = false, progress = 0f, error = if (offline) "Not sent: the connection is too weak. Your work is saved on this phone — tap Send again when you have signal." else e?.message)
                    refreshPending()
            }
        }
    }

    fun open(a: Attachment) {
        viewModelScope.launch { opener.open(a).onFailure { openError.value = it.message } }
    }

    // Last in the class: this starts at once, and may use everything above (StartOrderTest).
    init {
        viewModelScope.launch { childId.collect { refreshPending() } }
        // Another child chosen: start the attendance calendar at this month again.
        viewModelScope.launch { childId.collect { month.value = Formats.thisMonth() } }
    }
}

/** State of the hand-in sheet. */
@Immutable
data class HandInUi(
    val homework: HomeworkItem,
    val draft: SubmissionDraft,
    val busy: Boolean = false,
    val sending: Boolean = false,
    val progress: Float = 0f,
    val error: String? = null,
    val sent: Submission? = null,
    /** No signal: kept on the phone and sent later by itself. */
    val queued: Boolean = false,
)
