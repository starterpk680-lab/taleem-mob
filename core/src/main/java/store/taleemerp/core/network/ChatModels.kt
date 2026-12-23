package store.taleemerp.core.network

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ChatPerson(val id: Long, val name: String? = null)

@Serializable
data class ChatThread(
    val id: Long,
    val student: ChatPerson,
    val parent: ChatPerson,
    val teacher: ChatPerson,
    /** The other person (null when an owner is only reading someone else's chat). */
    val with: String? = null,
    @SerialName("last_message_at") val lastMessageAt: String? = null,
    @SerialName("last_preview") val lastPreview: String? = null,
    val unread: Int = 0,
    @SerialName("can_send") val canSend: Boolean = false,
    val mine: Boolean = true,
) {
    val title: String get() = with ?: "${parent.name.orEmpty()} ↔ ${teacher.name.orEmpty()}"
}

@Serializable
data class ChatMessage(
    val id: Long,
    @SerialName("sender_id") val senderId: Long,
    val mine: Boolean = false,
    val body: String,
    val at: String? = null,
)

@Immutable
@Serializable
data class ChatThreadsPage(
    val data: List<ChatThread> = emptyList(),
    val next: Int? = null,
    @SerialName("unread_total") val unreadTotal: Int = 0,
    @SerialName("can_start") val canStart: Boolean = false,
    @SerialName("can_monitor") val canMonitor: Boolean = false,
    @SerialName("school_can_read") val schoolCanRead: Boolean = false,
)

@Immutable
@Serializable
data class ChatThreadPage(
    val thread: ChatThread,
    val messages: List<ChatMessage> = emptyList(),
    @SerialName("has_older") val hasOlder: Boolean = false,
)

@Serializable
data class ChatContactPerson(@SerialName("user_id") val userId: Long, val name: String? = null, val role: String? = null)

@Serializable
data class ChatContactStudent(val id: Long, val name: String, @SerialName("class") val className: String? = null)

@Immutable
@Serializable
data class ChatContact(val student: ChatContactStudent, val people: List<ChatContactPerson> = emptyList())

@Immutable
@Serializable
data class ChatContacts(val data: List<ChatContact> = emptyList())

@Serializable
data class ChatStarted(val thread: ChatThread)

@Serializable
data class ChatSent(val message: ChatMessage)
