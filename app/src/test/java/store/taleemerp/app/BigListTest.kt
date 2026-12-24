package store.taleemerp.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.app.ui.admin.FeeActions
import store.taleemerp.app.ui.admin.ReceiptsScreen
import store.taleemerp.app.ui.admin.ReceiptsState
import store.taleemerp.app.ui.admin.StudentsScreen
import store.taleemerp.app.ui.chat.ChatListScreen
import store.taleemerp.app.ui.chat.ChatListUi
import store.taleemerp.app.ui.chat.ConversationScreen
import store.taleemerp.app.ui.chat.ConversationUi
import store.taleemerp.app.ui.chat.PendingMessage
import store.taleemerp.app.ui.parent.Paging
import store.taleemerp.app.ui.parent.uniqueKeys
import store.taleemerp.app.ui.school.MarksEntryScreen
import store.taleemerp.app.ui.school.MarksUi
import store.taleemerp.core.data.MarkEntry
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.network.ChatMessage
import store.taleemerp.core.network.ChatPerson
import store.taleemerp.core.network.ChatThread
import store.taleemerp.core.network.MarksExam
import store.taleemerp.core.network.MarksPaper
import store.taleemerp.core.network.MarksSheet
import store.taleemerp.core.network.MarksStudent
import store.taleemerp.core.network.PaymentRow
import store.taleemerp.core.network.PaymentStudent
import store.taleemerp.core.network.PaymentsPage
import store.taleemerp.core.network.StudentRow
import store.taleemerp.core.network.WebPage

/** Long lists: only what is on the screen is built, nothing is lost while scrolling, and pages load by themselves. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class BigListTest {
    @get:Rule
    val compose = createComposeRule()

    private val thousand = (1..1000).map { StudentRow(it.toLong(), "Student $it", "ADM-%04d".format(it), "Father $it", "Class 5 A", it) }
    private val list get() = compose.onNode(hasScrollToIndexAction())
    private fun builtCards() = compose.onAllNodesWithText("ADM-", substring = true, useUnmergedTree = true).fetchSemanticsNodes().size

    private fun show(content: @Composable () -> Unit) = compose.setContent { TaleemTheme(ThemeMode.Light) { Surface(Modifier.fillMaxSize()) { content() } } }

    @Composable
    private fun Students(rows: List<StudentRow>, paging: Paging = Paging(false), onMore: () -> Unit = {}, onOpen: (Long) -> Unit = {}) =
        StudentsScreen(Resource(rows), "", null, emptyList(), rows.size, paging.more, {}, {}, {}, onMore, onOpen, null, paging)

    @Test
    fun a_thousand_students_build_only_the_rows_on_the_screen() {
        var opened = 0L
        show { Students(thousand, onOpen = { opened = it }) }
        assertTrue("built ${builtCards()} of 1000 rows", builtCards() in 1..20)

        list.performScrollToIndex(700)
        assertTrue("built ${builtCards()} rows after scrolling", builtCards() in 1..20)
        compose.onNodeWithText("Student 700").assertIsDisplayed().performClick()
        assertEquals(700L, opened)

        list.performScrollToIndex(1000)
        compose.onNodeWithText("Student 1000").assertIsDisplayed()
        list.performScrollToIndex(0)
        compose.onNodeWithText("Student 1").assertIsDisplayed()
    }

    @Test
    fun the_next_page_is_fetched_ten_rows_before_the_end() {
        var asked = 0
        show { Students(thousand, Paging(more = true), onMore = { asked++ }) }
        compose.waitForIdle()
        assertEquals("not at the top", 0, asked)
        list.performScrollToIndex(900)
        compose.waitForIdle()
        assertEquals("not a hundred rows early", 0, asked)
        list.performScrollToIndex(988)
        compose.waitForIdle()
        assertEquals("once, near the end", 1, asked)
    }

    @Test
    fun after_a_failure_show_more_is_the_way_to_try_again() {
        var asked = 0
        var paging by mutableStateOf(Paging(more = true, failed = true))
        show { Students(thousand.take(30), paging, onMore = { asked++; paging = Paging(more = true, loading = true) }) }
        list.performScrollToNode(hasText("Show more"))
        compose.waitForIdle()
        assertEquals("a failed page is not asked for again by itself", 0, asked)
        compose.onNodeWithText("Show more").performClick()
        assertEquals(1, asked)
        compose.onNodeWithText("Loading…").assertIsDisplayed()
    }

    @Test
    fun rows_with_the_same_id_never_stop_the_app() {
        val twins = listOf(thousand[0], thousand[1], thousand[0].copy(name = "Twin"))
        assertEquals(3, uniqueKeys(twins, "s") { it.id }.toSet().size)
        assertEquals(2, uniqueKeys(listOf(1, 2), "x") { null }.toSet().size)
        show { Students(twins) }
        compose.onNodeWithText("Twin").assertIsDisplayed()
    }

    private val ahmed = ChatThread(1, ChatPerson(11, "Ahmed Raza"), ChatPerson(1, "Muhammad Raza"), ChatPerson(5, "Sana Malik"), with = "Sana Malik", canSend = true)

    @Test
    fun chats_with_the_same_id_never_stop_the_app() {
        val threads = listOf(ahmed, ahmed.copy(id = 2, with = "Imran Qureshi"), ahmed.copy(with = "Hina Shah"))
        show { ChatListScreen(ChatListUi(threads, loading = false), "parent", {}, {}, {}, {}, {}) }
        listOf("Sana Malik", "Imran Qureshi", "Hina Shah").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun messages_with_the_same_id_never_stop_the_app() {
        val sent = listOf(ChatMessage(1, 1, mine = true, body = "First"), ChatMessage(2, 5, body = "Second"), ChatMessage(1, 1, mine = true, body = "First again"))
        var ui by mutableStateOf(ConversationUi(1, ahmed, sent, loading = false, pending = listOf(PendingMessage("1", "On its way"), PendingMessage("1", "On its way too"))))
        show { ConversationScreen(ui, {}, {}, {}, {}) }
        listOf("First", "Second", "First again", "On its way", "On its way too").forEach { compose.onNodeWithText(it).assertIsDisplayed() }

        // The server sends the waiting message back twice as well, and an older page repeats a message.
        ui = ui.copy(messages = listOf(ChatMessage(2, 5, body = "Older")) + sent + listOf(ChatMessage(3, 1, mine = true, body = "Arrived"), ChatMessage(3, 1, mine = true, body = "Arrived twice")), pending = emptyList())
        listOf("Older", "Second", "First again", "Arrived", "Arrived twice").forEach { compose.onNodeWithText(it).assertIsDisplayed() }
    }

    @Test
    fun typed_marks_are_still_there_after_scrolling_away_and_back() {
        val sheet = MarksSheet(MarksExam(1, "First term"), MarksPaper(3, "Class 5", "English", 50.0), (1..60).map { MarksStudent(it.toLong(), "Student $it", it) })
        val typed = mutableMapOf<Long, String>()
        show { MarksEntryScreen(Resource(sheet), MarksUi(1, 3), null, {}, { id, v -> typed[id] = v }, { _, _ -> }, {}) }
        compose.onNodeWithContentDescription("Marks for Student 1").performTextInput("41")
        assertEquals("41", typed[1L])
        list.performScrollToNode(hasText("Student 60"))
        compose.onNodeWithContentDescription("Marks for Student 60").assertIsDisplayed()
        list.performScrollToIndex(0)
        compose.onNodeWithContentDescription("Marks for Student 1").assertTextEquals("41")
    }

    @Test
    fun plus_and_minus_change_a_mark_and_absent_takes_it_away() {
        val sheet = MarksSheet(MarksExam(1, "First term"), MarksPaper(3, "Class 5", "English", 50.0), listOf(MarksStudent(1, "Ahmed", 1, marks = 49.5), MarksStudent(2, "Bilal", 2)))
        var ui by mutableStateOf(MarksUi(1, 3))
        val sent = mutableListOf<String>()
        show {
            MarksEntryScreen(Resource(sheet), ui, null, {}, { id, v -> sent += v; ui = ui.copy(edits = ui.edits + (id to MarkEntry(v.toDoubleOrNull(), false))) }, { id, a -> ui = ui.copy(edits = ui.edits + (id to MarkEntry(null, a))) }, {})
        }
        compose.onNodeWithText("49.5 of 50").assertIsDisplayed() // the average of the one mark there is
        compose.onNodeWithContentDescription("Ahmed: one mark more").performClick()
        compose.onNodeWithContentDescription("Ahmed: one mark less").performClick()
        compose.onNodeWithContentDescription("Bilal: one mark more").performClick()
        assertEquals("never over the total", listOf("50", "49", "1"), sent)
        compose.onNodeWithText("25 of 50").assertIsDisplayed()
        compose.onNodeWithText("Save 2 marks").assertIsDisplayed()
        compose.onNodeWithContentDescription("Bilal is absent").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("49 of 50").assertIsDisplayed()
        compose.onNodeWithText("1 of 2 entered").assertIsDisplayed()
        compose.onNodeWithContentDescription("Bilal: one mark more").assertIsNotEnabled()
    }

    /** Tap, type, Next, type, Next… down a class of 40, also past the end of the screen. */
    @Test
    fun next_on_the_keyboard_goes_down_the_class() {
        val sheet = MarksSheet(MarksExam(1, "First term"), MarksPaper(3, "Class 5", "English", 50.0), (1..40).map { MarksStudent(it.toLong(), "Student $it", it) })
        var ui by mutableStateOf(MarksUi(1, 3))
        show { MarksEntryScreen(Resource(sheet), ui, null, {}, { id, v -> ui = ui.copy(edits = ui.edits + (id to MarkEntry(v.toDoubleOrNull(), false))) }, { _, _ -> }, {}) }
        compose.onNodeWithContentDescription("Marks for Student 1").performClick()
        (1..25).forEach { n ->
            val field = compose.onNodeWithContentDescription("Marks for Student $n")
            field.assertIsFocused().assertIsDisplayed()
            field.performTextInput("$n")
            field.performImeAction()
            compose.waitForIdle()
        }
        assertEquals((1L..25L).associateWith { it.toDouble() }, ui.edits.mapValues { it.value.marks })
        compose.onNodeWithText("Save 25 marks").assertIsDisplayed()
    }

    /** The way Voice Access and the test tool on the emulator put text into a field. */
    @Test
    fun a_mark_can_be_set_without_the_keyboard() {
        val sheet = MarksSheet(MarksExam(1, "First term"), MarksPaper(3, "Class 5", "English", 50.0), (1..3).map { MarksStudent(it.toLong(), "Student $it", it) })
        var ui by mutableStateOf(MarksUi(1, 3))
        show { MarksEntryScreen(Resource(sheet), ui, null, {}, { id, v -> ui = ui.copy(edits = ui.edits + (id to MarkEntry(v.toDoubleOrNull(), false))) }, { _, _ -> }, {}) }
        compose.onNodeWithContentDescription("Marks for Student 1").performTextReplacement("42")
        compose.onNodeWithContentDescription("Student 2: one mark more").performClick()
        compose.onNodeWithContentDescription("Marks for Student 1").assertTextEquals("42")
        compose.onNodeWithText("Save 2 marks").assertIsDisplayed()
    }

    @Test
    fun a_mark_the_school_sends_after_the_saved_copy_is_shown() {
        var sheet by mutableStateOf(MarksSheet(MarksExam(1, "First term"), MarksPaper(3, "Class 5", "English", 50.0), listOf(MarksStudent(1, "Ahmed", 1))))
        show { MarksEntryScreen(Resource(sheet), MarksUi(1, 3), null, {}, { _, _ -> }, { _, _ -> }, {}) }
        sheet = sheet.copy(students = listOf(MarksStudent(1, "Ahmed", 1, marks = 41.0)))
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Marks for Ahmed").assertTextEquals("41")
    }

    @Test
    fun a_thousand_receipts_stay_light_and_one_opens_as_a_page() {
        val rows = (1..1000).map { PaymentRow(it.toLong(), "RCP-$it", "RCP-$it", "2026-12-12", 100.0 * it, student = PaymentStudent(it.toLong(), "Student $it")) }
        show { ReceiptsScreen(ReceiptsState(page = PaymentsPage(WebPage(rows)), rows = rows), object : FeeActions {}) }
        assertTrue(compose.onAllNodesWithText("RCP-", substring = true, useUnmergedTree = true).fetchSemanticsNodes().size < 30)
        list.performScrollToNode(hasText("Student 900"))
        compose.onNodeWithText("Student 900").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Received from").assertIsDisplayed()
        compose.onNodeWithText("RCP-900").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Student 900").assertIsDisplayed() // back at the same place in the list
    }
}
