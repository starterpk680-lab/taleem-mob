package store.taleemerp.app.ui.parent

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
import store.taleemerp.app.AttachmentOpener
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
import store.taleemerp.core.network.ListOf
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
) : ViewModel() {
    val children: StateFlow<List<Child>> = session.me.map { me -> me?.children.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, session.me.value?.children.orEmpty())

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
    val diaryNext = MutableStateFlow<String?>(null)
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

    private fun <T, R> run(key: String, flow: Flow<Resource<T>>, target: MutableStateFlow<Resource<R>>, map: (T) -> R) {
        jobs[key]?.cancel()
        jobs[key] = viewModelScope.launch {
            flow.collect { r -> target.value = Resource(r.data?.let(map), r.loading, r.error, r.savedAt, r.fromCache) }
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
            "diary" -> run(screen, repo.diary(child!!), diary) { p -> diaryNext.value = p.nextBefore; p.data }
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
        val before = diaryNext.value ?: return
        diaryNext.value = null
        jobs["diary-more"]?.cancel()
        jobs["diary-more"] = viewModelScope.launch {
            repo.diary(child, before).collect { r ->
                r.data?.takeIf { !r.loading }?.let { page ->
                    diary.value = diary.value.copy(data = diary.value.data.orEmpty() + page.data.filter { n -> diary.value.data.orEmpty().none { it.id == n.id } })
                    diaryNext.value = page.nextBefore
                }
            }
        }
    }

    fun shiftMonth(delta: Int) {
        val next = Formats.shiftMonth(month.value, delta)
        if (next > Formats.thisMonth()) return
        month.value = next
        load("attendance", force = true)
    }

    init {
        // Another child chosen: start the attendance calendar at this month again.
        viewModelScope.launch { childId.collect { month.value = Formats.thisMonth() } }
    }

    fun open(a: Attachment) {
        viewModelScope.launch { opener.open(a).onFailure { openError.value = it.message } }
    }
}
