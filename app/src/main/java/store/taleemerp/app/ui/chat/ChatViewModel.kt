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
    /** The school has more chats than it sent. */
    val more: Boolean = false,
)

/** A message that is not at the school yet: on its way ([sending]), or typed without signal and sent by itself later. */
@Immutable
data class PendingMessage(val key: String, val body: String, val sending: Boolean = false)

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
    val loadingOlder: Boolean = false,
    val olderFailed: Boolean = false,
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

    /** What was typed in a chat and not sent, for when the person comes back to it. */
    private val drafts = mutableMapOf<Long, String>()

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
                // The answer to an older search must not stand under a newer one.
                if (list.value.all != l.all || list.value.query != l.query) return
                list.value = list.value.copy(threads = p.data, loading = false, error = null, canStart = p.canStart, canMonitor = p.canMonitor, schoolCanRead = p.schoolCanRead, off = false, more = p.next != null)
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
        conversation.value = ConversationUi(id, thread = list.value.threads.firstOrNull { it.id == id }, draft = drafts[id].orEmpty())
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
                    conversation.value = conversation.value?.let { cur ->
                        // Opened without signal: now it is there after all.
                        val late = cur.thread == null
                        if (cur.id != id || (p.messages.isEmpty() && !late)) cur
                        else cur.copy(
                            messages = cur.messages.plusNew(p.messages) { it.id },
                            // Typed without signal and sent by itself meanwhile: it stands in the chat once, not twice.
                            pending = cur.pending.filter { w -> w.sending || p.messages.none { it.mine && it.body == w.body } },
                            thread = p.thread, hasOlder = if (late) p.hasOlder else cur.hasOlder, error = if (late) null else cur.error,
                        )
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
        if (c.loadingOlder) return
        conversation.value = c.copy(loadingOlder = true, olderFailed = false)
        viewModelScope.launch {
            val r = repo.thread(c.id, before = first)
            conversation.value = conversation.value?.takeIf { it.id == c.id }?.let { cur ->
                r.fold(
                    { p -> cur.copy(messages = p.messages.plusNew(cur.messages) { m -> m.id }, hasOlder = p.hasOlder, loadingOlder = false) },
                    { cur.copy(loadingOlder = false, olderFailed = true) },
                )
            }
        }
    }

    fun setDraft(text: String) {
        val c = conversation.value ?: return
        val t = text.take(2000)
        drafts[c.id] = t
        conversation.value = c.copy(draft = t, error = null)
    }

    /** The message stands in the chat at once and the field is free again; if the school refuses it, the words come back. */
    fun send() {
        val c = conversation.value ?: return
        val body = c.draft.trim()
        if (body.isEmpty() || c.sending) return
        val key = SubmissionDrafts.newKey()
        drafts.remove(c.id)
        conversation.value = c.copy(sending = true, error = null, draft = "", pending = c.pending + PendingMessage(key, body, sending = true))
        viewModelScope.launch {
            val req = repo.sendRequest(c.id, body)
            val title = "Message to ${c.thread?.with ?: "teacher"}"
            val outcome = saver?.save("chat", title, req, key) { repo.send(req, key) }
                ?: repo.send(req, key).fold({ SaveOutcome.Sent(it) }, { SaveOutcome.Failed(it) })
            // Refused: the words go back in front of what was typed meanwhile, also when the chat was left.
            if (outcome is SaveOutcome.Failed) drafts[c.id] = listOf(body, drafts[c.id].orEmpty()).filter { it.isNotBlank() }.joinToString("\n")
            conversation.value = conversation.value?.takeIf { it.id == c.id }?.let { cur ->
                val others = cur.pending.filterNot { it.key == key }
                when (outcome) {
                    // The 5-second check may have brought this message already; the same row twice would stop the app.
                    is SaveOutcome.Sent -> cur.copy(sending = false, pending = others, messages = cur.messages.plusNew(listOf(outcome.value.message)) { it.id })
                    SaveOutcome.Queued -> cur.copy(sending = false, pending = others + PendingMessage(key, body))
                    is SaveOutcome.Failed -> cur.copy(sending = false, pending = others, draft = drafts[c.id].orEmpty(), error = outcome.error.message)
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
