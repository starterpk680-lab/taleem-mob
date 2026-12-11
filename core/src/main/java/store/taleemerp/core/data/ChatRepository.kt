package store.taleemerp.core.data

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import store.taleemerp.core.network.ChatContacts
import store.taleemerp.core.network.ChatSent
import store.taleemerp.core.network.ChatStarted
import store.taleemerp.core.network.ChatThreadPage
import store.taleemerp.core.network.ChatThreadsPage
import java.net.URLEncoder

/** Chats are live, so they are read straight from the school (no saved copy); sending is safe to retry. */
class ChatRepository(private val writer: ApiWriter) {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    suspend fun threads(all: Boolean = false, q: String = "") = writer.json(
        "GET", "api/v1/chat/threads?" + listOfNotNull("all=1".takeIf { all }, q.trim().takeIf { it.isNotEmpty() }?.let { "q=${enc(it)}" }).joinToString("&"), null, ChatThreadsPage.serializer(),
    )

    suspend fun contacts(q: String = "") = writer.json("GET", "api/v1/chat/contacts" + (q.trim().takeIf { it.isNotEmpty() }?.let { "?q=${enc(it)}" } ?: ""), null, ChatContacts.serializer())

    suspend fun start(studentId: Long, userId: Long) = writer.json(
        "POST", "api/v1/chat/threads", buildJsonObject { put("student_id", studentId); put("user_id", userId) }, ChatStarted.serializer(),
    )

    suspend fun thread(id: Long, after: Long? = null, before: Long? = null) = writer.json(
        "GET", "api/v1/chat/threads/$id" + (after?.let { "?after=$it" } ?: before?.let { "?before=$it" } ?: ""), null, ChatThreadPage.serializer(),
    )

    fun sendRequest(id: Long, body: String) = OutboxRequest("POST", "api/v1/chat/threads/$id/messages", json = buildJsonObject { put("body", body) }.toString())

    suspend fun send(req: OutboxRequest, key: String) = writer.send(req, ChatSent.serializer(), key)
}
