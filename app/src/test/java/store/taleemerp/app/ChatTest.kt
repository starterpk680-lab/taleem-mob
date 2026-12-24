package store.taleemerp.app

import android.os.Looper
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.app.ui.chat.ChatLine
import store.taleemerp.app.ui.chat.ChatViewModel
import store.taleemerp.app.ui.chat.ConversationScreen
import store.taleemerp.app.ui.chat.ConversationUi
import store.taleemerp.app.ui.chat.PendingMessage
import store.taleemerp.app.ui.chat.chatLines
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.data.ChatRepository
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.network.ChatMessage
import store.taleemerp.core.network.ChatPerson
import store.taleemerp.core.network.ChatThread

/** What was typed in a chat is never lost, and the messages stay where the person reads them. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class ChatTest {
    @get:Rule
    val compose = createComposeRule()

    private class School : Dispatcher() {
        @Volatile var gate = CountDownLatch(0)
        @Volatile var slowSearch = CountDownLatch(0)
        @Volatile var refuse = false
        @Volatile var arrived = false
        val sent: MutableList<String> = Collections.synchronizedList(mutableListOf())

        override fun dispatch(request: RecordedRequest): MockResponse {
            val path = request.path!!
            fun thread(id: Int, with: String) = """{"id":$id,"student":{"id":11,"name":"Ahmed"},"parent":{"id":1,"name":"Raza"},"teacher":{"id":5,"name":"$with"},"with":"$with","can_send":true}"""
            if (request.method == "GET") return json(
                when {
                    path.contains("threads/1?after") -> """{"thread":${thread(1, "Sana")},"messages":[${if (arrived) """{"id":8,"sender_id":1,"mine":true,"body":"Ji"}""" else ""}],"has_older":false}"""
                    path.contains("threads/1") -> """{"thread":${thread(1, "Sana")},"messages":[{"id":7,"sender_id":5,"body":"Salam"}],"has_older":false}"""
                    path.contains("threads/2") -> """{"thread":${thread(2, "Imran")},"messages":[],"has_older":false}"""
                    path.contains("q=sa") -> { slowSearch.await(10, TimeUnit.SECONDS); """{"data":[${thread(1, "Old answer")}]}""" }
                    path.contains("q=im") -> """{"data":[${thread(2, "Imran")}]}"""
                    else -> """{"data":[${thread(1, "Sana")},${thread(2, "Imran")}],"unread_total":0}"""
                },
            )
            sent += request.body.readUtf8()
            gate.await(10, TimeUnit.SECONDS)
            return if (refuse) json("""{"message":"This chat is closed."}""", 422) else json("""{"message":{"id":8,"sender_id":1,"mine":true,"body":"Ji"}}""")
        }

        private fun json(body: String, code: Int = 200) = MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)
    }

    private val school = School()
    private val server = MockWebServer().apply { dispatcher = school }
    private lateinit var vm: ChatViewModel

    @Before
    fun open() {
        server.start()
        vm = ChatViewModel(ChatRepository(ApiWriter(OkHttpClient(), server.url("/").toString(), retryDelaysMs = emptyList())))
    }

    @After
    fun close() { school.gate.countDown(); school.slowSearch.countDown(); vm.stopWatching(); server.shutdown() }

    private fun until(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!done()) { assertTrue("waited for: $what", System.currentTimeMillis() < end); shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(5) }
    }

    private fun open(id: Long) { vm.open(id); until("chat $id") { vm.conversation.value?.let { it.id == id && !it.loading } == true } }

    @Test
    fun what_was_typed_is_there_again_when_the_chat_is_opened_again() {
        open(1)
        vm.setDraft("Ahmed is ill")
        vm.close()
        open(2)
        assertEquals("another chat has its own field", "", vm.conversation.value!!.draft)
        vm.close()
        open(1)
        assertEquals("Ahmed is ill", vm.conversation.value!!.draft)
    }

    @Test
    fun a_message_stands_in_the_chat_at_once_and_the_field_is_free_for_the_next() {
        open(1)
        school.gate = CountDownLatch(1)
        vm.setDraft("Ji")
        vm.send()
        assertEquals("", vm.conversation.value!!.draft)
        assertEquals(listOf("Ji"), vm.conversation.value!!.pending.map { it.body })
        vm.setDraft("Thank")
        until("the message is on its way") { school.sent.size == 1 }
        school.gate.countDown()
        until("the answer") { vm.conversation.value!!.pending.isEmpty() }
        assertEquals(listOf(7L, 8L), vm.conversation.value!!.messages.map { it.id })
        assertEquals("what was typed meanwhile stays", "Thank", vm.conversation.value!!.draft)
    }

    @Test
    fun a_refused_message_goes_back_into_the_field_also_after_leaving() {
        open(1)
        school.refuse = true
        vm.setDraft("Ji")
        vm.send()
        until("the refusal") { vm.conversation.value!!.error != null }
        assertEquals("Ji", vm.conversation.value!!.draft)
        assertEquals(0, vm.conversation.value!!.pending.size)

        school.gate = CountDownLatch(1)
        vm.send()
        until("on its way") { school.sent.size == 2 }
        vm.close()
        school.gate.countDown()
        until("it is kept") { shadowOf(Looper.getMainLooper()).idle(); open(1); vm.conversation.value!!.draft == "Ji" }
        vm.close()
        assertNull(vm.conversation.value)
    }

    @Test
    fun a_message_that_was_sent_by_itself_later_stands_in_the_chat_once() {
        open(1)
        vm.conversation.value = vm.conversation.value!!.copy(pending = listOf(PendingMessage("k", "Ji")))
        school.arrived = true
        shadowOf(Looper.getMainLooper()).idleFor(5_100, TimeUnit.MILLISECONDS)
        until("it has arrived") { vm.conversation.value!!.messages.size == 2 }
        assertEquals(0, vm.conversation.value!!.pending.size)
    }

    @Test
    fun the_answer_to_an_old_search_does_not_stand_under_a_new_one() {
        school.slowSearch = CountDownLatch(1)
        vm.search("sa")
        shadowOf(Looper.getMainLooper()).idleFor(400, TimeUnit.MILLISECONDS)
        vm.search("im")
        shadowOf(Looper.getMainLooper()).idleFor(400, TimeUnit.MILLISECONDS)
        until("the new answer") { vm.list.value.threads.map { it.with } == listOf("Imran") }
        school.slowSearch.countDown()
        Thread.sleep(200)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(listOf("Imran"), vm.list.value.threads.map { it.with })
    }

    /* ------------------------------------------------------------ on the screen */

    private val sana = ChatThread(1, ChatPerson(11, "Ahmed"), ChatPerson(1, "Raza"), ChatPerson(5, "Sana"), with = "Sana", canSend = true)
    private fun messages(from: Long, to: Long) = (from..to).map { ChatMessage(it, 5, body = "Message $it") }

    private fun show(content: @Composable () -> Unit) = compose.setContent { TaleemTheme(ThemeMode.Light) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } } }

    @Test
    fun it_opens_at_the_newest_message_and_older_ones_do_not_move_it() {
        var ui by mutableStateOf(ConversationUi(1, sana, messages(40, 80), loading = false, hasOlder = true))
        show { ConversationScreen(ui, {}, {}, {}) }
        compose.onNodeWithText("Message 80").assertIsDisplayed()

        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Message 50"))
        compose.onNodeWithText("Message 50").assertIsDisplayed()
        ui = ui.copy(messages = messages(1, 39) + ui.messages, hasOlder = false)
        compose.waitForIdle()
        compose.onNodeWithText("Message 50").assertIsDisplayed()

        // Somebody writes while the person reads further up: they stay there. Their own message brings them down.
        ui = ui.copy(messages = ui.messages + ChatMessage(81, 5, body = "Message 81"))
        compose.waitForIdle()
        compose.onNodeWithText("Message 50").assertIsDisplayed()
        ui = ui.copy(pending = listOf(PendingMessage("k", "My answer", sending = true)))
        compose.waitForIdle()
        compose.onNodeWithText("My answer").assertIsDisplayed()
    }

    @Test
    fun lines_are_grouped_by_day_and_person() {
        val lines = chatLines(
            listOf(
                ChatMessage(1, 5, body = "a", at = "2026-12-22T10:00:00+05:00"), ChatMessage(2, 5, body = "b", at = "2026-12-22T10:01:00+05:00"),
                ChatMessage(3, 1, mine = true, body = "c", at = "2026-12-23T10:00:00+05:00"),
            ),
            listOf(PendingMessage("k", "d")),
        ).asReversed()
        val said = lines.map { l -> when (l) { is ChatLine.Day -> l.day; is ChatLine.Message -> l.message.body + (if (l.first) " first" else "") + (if (l.last) " last" else "") } }
        assertEquals(listOf("2026-12-22", "a first", "b last", "2026-12-23", "c first", "d last"), said)
        assertEquals("every line has its own key", lines.size, lines.map { it.key }.toSet().size)
    }
}
