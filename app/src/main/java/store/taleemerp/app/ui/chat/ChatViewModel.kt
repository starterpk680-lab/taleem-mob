package store.taleemerp.app.ui.chat

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import store.taleemerp.app.ui.parent.plusNew
import store.taleemerp.core.data.ChatRepository
import store.taleemerp.core.data.OfflineSaver
import store.taleemerp.core.data.SaveOutcome
import store.taleemerp.core.data.SubmissionDrafts
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.ChatContact
import store.taleemerp.core.network.ChatMessage
import store.taleemerp.core.network.ChatThread

@Immutable
data class ChatListUi(
    val threads: List<ChatThread> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val canStart: Boolean = false,
    val canMonitor: Boolean = false,
    val schoolCanRead: Boolean = false,
    val all: Boolean = false,
    val query: String = "",
    /** The school switched chat off meanwhile. */
    val off: Boolean = false,
)

/** A message typed without signal: kept on the phone and sent by itself later. */
data class PendingMessage(val key: String, val body: String)

@Immutable
data class ConversationUi(
    val id: Long,
    val thread: ChatThread? = null,
    val messages: List<ChatMessage> = emptyList(),
    val hasOlder: Boolean = false,
    val loading: Boolean = true,
    val error: String? = null,
    val draft: String = "",
    val sending: Boolean = false,
    val pending: List<PendingMessage> = emptyList(),
)

@Immutable
data class NewChatUi(val query: String = "", val contacts: List<ChatContact>? = null, val error: String? = null, val busy: Boolean = false)

class ChatViewModel(private val repo: ChatRepository, private val saver: OfflineSaver? = null) : ViewModel() {
    val list = MutableStateFlow(ChatListUi())
    val conversation = MutableStateFlow<ConversationUi?>(null)
    val newChat = MutableStateFlow<NewChatUi?>(null)
    val unread = MutableStateFlow(0)

    private var listJob: Job? = null
    private var pollJob: Job? = null
    private var searchJob: Job? = null
    private var contactsJob: Job? = null

    /** Called while the Messages screen is visible: refresh the list now and every 20 seconds. */
    fun startWatching() {
        if (listJob?.isActive == true) return
        listJob = viewModelScope.launch {
            while (isActive) {
                loadList()
                delay(20_000)
            }
        }
        conversation.value?.let { watch(it.id) }
    }

    fun stopWatching() {
        listJob?.cancel()
        pollJob?.cancel()
    }

    private suspend fun loadList() {
        val l = list.value
        repo.threads(l.all, l.query)
            .onSuccess { p ->
                list.value = list.value.copy(threads = p.data, loading = false, error = null, canStart = p.canStart, canMonitor = p.canMonitor, schoolCanRead = p.schoolCanRead, off = false)
                unread.value = p.unreadTotal
            }
            .onFailure { e -> list.value = list.value.copy(loading = false, error = e.message, off = (e as? ApiError.Forbidden)?.message?.contains("switched off") == true) }
    }

    fun refresh() = viewModelScope.launch { list.value = list.value.copy(loading = true); loadList() }

    fun setAll(all: Boolean) {
        list.value = list.value.copy(all = all, loading = true)
        refresh()
    }

    fun search(q: String) {
        list.value = list.value.copy(query = q.take(60))
        searchJob?.cancel()
        searchJob = viewModelScope.launch { delay(350); loadList() }
    }

    /* ------------------------------------------------------------ one conversation */

    fun open(id: Long) {
        conversation.value = ConversationUi(id, thread = list.value.threads.firstOrNull { it.id == id })
        viewModelScope.launch {
            repo.thread(id)
                .onSuccess { p ->
                    conversation.value = conversation.value?.takeIf { it.id == id }?.copy(thread = p.thread, messages = p.messages, hasOlder = p.hasOlder, loading = false, error = null)
                    val wasUnread = list.value.threads.firstOrNull { it.id == id }?.unread ?: 0
                    list.value = list.value.copy(threads = list.value.threads.map { if (it.id == id) it.copy(unread = 0) else it })
                    unread.value = (unread.value - wasUnread).coerceAtLeast(0)
                }
                .onFailure { e -> conversation.value = conversation.value?.takeIf { it.id == id }?.copy(loading = false, error = e.message) }
        }
        watch(id)
    }

    /** New messages every 5 seconds while the chat is open. */
    private fun watch(id: Long) {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive) {
                delay(5_000)
                val c = conversation.value?.takeIf { it.id == id && !it.loading } ?: continue
                val last = c.messages.lastOrNull()?.id ?: 0
                repo.thread(id, after = last).onSuccess { p ->
                    if (p.messages.isNotEmpty()) {
                        conversation.value = conversation.value?.takeIf { it.id == id }?.let { cur ->
                            cur.copy(messages = cur.messages.plusNew(p.messages) { it.id }, thread = p.thread)
                        }
                    }
                }
            }
        }
    }

    fun close() {
        pollJob?.cancel()
        conversation.value = null
        refresh()
    }

    fun loadOlder() {
        val c = conversation.value ?: return
        val first = c.messages.firstOrNull()?.id ?: return
        viewModelScope.launch {
            repo.thread(c.id, before = first).onSuccess { p ->
                conversation.value = conversation.value?.takeIf { it.id == c.id }?.let { it.copy(messages = p.messages.plusNew(it.messages) { m -> m.id }, hasOlder = p.hasOlder) }
            }
        }
    }

    fun setDraft(text: String) {
        conversation.value = conversation.value?.copy(draft = text.take(2000), error = null)
    }

    fun send() {
        val c = conversation.value ?: return
        val body = c.draft.trim()
        if (body.isEmpty() || c.sending) return
        val key = SubmissionDrafts.newKey()
        conversation.value = c.copy(sending = true, error = null)
        viewModelScope.launch {
            val req = repo.sendRequest(c.id, body)
            val title = "Message to ${c.thread?.with ?: "teacher"}"
            val outcome = saver?.save("chat", title, req, key) { repo.send(req, key) }
                ?: repo.send(req, key).fold({ SaveOutcome.Sent(it) }, { SaveOutcome.Failed(it) })
            conversation.value = conversation.value?.takeIf { it.id == c.id }?.let { cur ->
                when (outcome) {
                    // The 5-second check may have brought this message already; the same row twice would stop the app.
                    is SaveOutcome.Sent -> cur.copy(sending = false, draft = "", messages = cur.messages.plusNew(listOf(outcome.value.message)) { it.id })
                    SaveOutcome.Queued -> cur.copy(sending = false, draft = "", pending = cur.pending + PendingMessage(key, body))
                    is SaveOutcome.Failed -> cur.copy(sending = false, error = outcome.error.message)
                }
            }
        }
    }

    /* ------------------------------------------------------------ new chat */

    fun openNewChat() {
        newChat.value = NewChatUi()
        loadContacts("")
    }

    fun searchContacts(q: String) {
        newChat.value = newChat.value?.copy(query = q.take(60))
        loadContacts(q)
    }

    private fun loadContacts(q: String) {
        contactsJob?.cancel()
        contactsJob = viewModelScope.launch {
            if (q.isNotEmpty()) delay(350)
            repo.contacts(q)
                .onSuccess { r -> newChat.value = newChat.value?.copy(contacts = r.data, error = null) }
                .onFailure { e -> newChat.value = newChat.value?.copy(error = e.message, contacts = emptyList()) }
        }
    }

    fun closeNewChat() {
        newChat.value = null
    }

    fun start(studentId: Long, userId: Long) {
        newChat.value = newChat.value?.copy(busy = true, error = null)
        viewModelScope.launch {
            repo.start(studentId, userId)
                .onSuccess { r -> newChat.value = null; open(r.thread.id) }
                .onFailure { e -> newChat.value = newChat.value?.copy(busy = false, error = e.message) }
        }
    }
}
