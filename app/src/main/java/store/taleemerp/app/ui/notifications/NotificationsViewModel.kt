package store.taleemerp.app.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import store.taleemerp.app.push.PushManager
import store.taleemerp.app.ui.parent.Paging
import store.taleemerp.app.ui.parent.plusNew
import store.taleemerp.core.data.PortalRepository
import store.taleemerp.core.data.Resource
import store.taleemerp.core.data.SessionRepository
import store.taleemerp.core.network.NotificationItem
import store.taleemerp.core.network.ReadRequest
import store.taleemerp.core.network.TaleemApi
import store.taleemerp.core.network.apiCall

/**
 * The notifications list (same as the website bell), the unread count for
 * the menu badge, and keeping this phone registered for pushes.
 */
class NotificationsViewModel(
    private val session: SessionRepository,
    private val repo: PortalRepository,
    private val api: TaleemApi,
    private val push: PushManager?,
    pushArrived: Flow<String>,
) : ViewModel() {
    val list = MutableStateFlow(Resource<List<NotificationItem>>())
    val unread = MutableStateFlow(0)
    val paging = MutableStateFlow(Paging(more = false))
    private var next: Long? = null
    private var job: Job? = null
    private var moreJob: Job? = null

    init {
        // Each school account: make sure its server has this phone's address.
        viewModelScope.launch {
            session.me.filterNotNull().map { it.school.slug to it.push }.distinctUntilChanged().collect { (_, p) ->
                if (p.available && !p.registered) session.markPushStale()
                push?.sync()
                load()
            }
        }
        viewModelScope.launch { pushArrived.collect { load() } }
    }

    fun load() {
        job?.cancel()
        moreJob?.cancel()
        job = viewModelScope.launch {
            repo.notifications().collect { r ->
                list.value = Resource(r.data?.data, r.loading, r.error, r.savedAt, r.fromCache)
                r.data?.let { unread.value = it.unread; next = it.nextBeforeId; paging.value = Paging(more = it.nextBeforeId != null, loading = r.loading) }
            }
        }
    }

    fun loadMore() {
        val before = next ?: return
        if (paging.value.loading) return
        paging.value = Paging(more = true, loading = true)
        moreJob = viewModelScope.launch {
            repo.notifications(before).collect { r ->
                if (r.loading) return@collect
                val page = r.data
                if (page == null) { paging.value = Paging(more = true, failed = true); return@collect }
                list.value = list.value.copy(data = list.value.data.orEmpty().plusNew(page.data) { it.id })
                next = page.nextBeforeId
                paging.value = Paging(more = page.nextBeforeId != null)
            }
        }
    }

    /** Marks one (or, with null, all) as read; the list updates at once. */
    fun markRead(id: Long?) {
        val items = list.value.data.orEmpty()
        if (id != null && items.firstOrNull { it.id == id }?.read != false) return
        list.value = list.value.copy(data = items.map { if (id == null || it.id == id) it.copy(read = true) else it })
        unread.value = if (id == null) 0 else (unread.value - 1).coerceAtLeast(0)
        viewModelScope.launch {
            apiCall { api.markRead(ReadRequest(id?.let { listOf(it) })) }.getOrNull()?.let { unread.value = it.unread }
        }
    }
}
