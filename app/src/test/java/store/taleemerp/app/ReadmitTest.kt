package store.taleemerp.app

import android.os.Looper
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.nio.file.Files
import java.util.Collections
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import store.taleemerp.app.ui.admin.AdminViewModel
import store.taleemerp.app.ui.admin.AdmissionScreen
import store.taleemerp.app.ui.admin.AdmissionState
import store.taleemerp.app.ui.admin.ReadmitCard
import store.taleemerp.app.ui.admin.ReadmitState
import store.taleemerp.core.data.AdminRepository
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.data.PortalRepository
import store.taleemerp.core.data.SnapshotStore
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.network.ApiClient

/** A student who left comes back: soon, late, with a taken roll number, without the permission, without internet. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h900dp-xhdpi")
class ReadmitTest {
    @get:Rule
    val compose = createComposeRule()

    private class School : Dispatcher() {
        @Volatile var left = true
        @Volatile var suggested = "same"
        @Volatile var refusal: String? = null
        @Volatile var forbidden = false
        @Volatile var down = false
        val asked: MutableList<String> = Collections.synchronizedList(mutableListOf())
        val keys: MutableList<String> = Collections.synchronizedList(mutableListOf())
        val sent: MutableList<String> = Collections.synchronizedList(mutableListOf())

        override fun dispatch(request: RecordedRequest): MockResponse {
            val path = request.path!!.substringBefore('?')
            if (request.method == "POST") {
                if (path.endsWith("/students")) return json(
                    """{"message":"x","errors":{"duplicate":["Ali (admission no. ANS-7) left the school on 10 Jun 2020."],"left_student":["7"]}}""", 422,
                )
                keys += request.getHeader("Idempotency-Key").orEmpty()
                sent += request.body.readUtf8()
                if (down) return json("{}", 503)
                refusal?.let { return json(it, 422) }
                left = false
                return json("""{"message":"Ali is back in Class 3 A, roll 1."}""")
            }
            if (path.endsWith("/readmit")) {
                asked += path
                if (forbidden) return json("""{"message":"No."}""", 403)
                if (down) return json("{}", 503)
                if (!left) return json("""{"readmit":null,"classes":[]}""")
                return json(
                    """{"readmit":{"left":true,"left_on":"2020-06-10","days":10,"limit":30,"suggested":"$suggested","last":{"label":"Class 3 A","class_id":2,"section_id":3,"roll_no":1,"this_session":true},"owes":true,"balance":5000},
                        "classes":[{"id":2,"name":"Class 3","level":3,"sections":[{"id":3,"name":"A","capacity":null},{"id":4,"name":"B","capacity":null}]},{"id":5,"name":"Class 4","level":4,"sections":[{"id":6,"name":"A","capacity":null}]}]}""",
                )
            }
            if (path.endsWith("/students/new")) return json("""{"session":{"id":1,"name":"2026-27"},"classes":[{"id":2,"name":"Class 3","level":3,"sections":[{"id":3,"name":"A","capacity":null}]}],"feeHeads":[],"classDefaults":[],"settings":{"admission_prefix":"ANS-","require_b_form":false,"require_photo":false}}""")
            if (path.endsWith("/students/8")) return json("""{"id":8,"name":"Sara","class":"Class 3 A","roll_no":2}""")
            if (path.endsWith("/students/7")) return json(if (left) """{"id":7,"name":"Ali","admission_no":"ANS-7","class":"Left the school","roll_no":null}""" else """{"id":7,"name":"Ali","admission_no":"ANS-7","class":"Class 3 A","roll_no":1}""")
            return json("""{"data":[],"next_page":null,"total":0}""")
        }

        private fun json(body: String, code: Int = 200) = MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)
    }

    private val school = School()
    private val server = MockWebServer().apply { dispatcher = school }
    private lateinit var vm: AdminViewModel
    private val now get() = vm.readmit.state.value

    @Before
    fun open() {
        server.start()
        val url = server.url("/").toString()
        val http = OkHttpClient()
        val writer = ApiWriter(http, url, retryDelaysMs = emptyList())
        vm = AdminViewModel(AdminRepository(PortalRepository(ApiClient.raw(url, http), SnapshotStore(Files.createTempDirectory("snap").toFile())) { "school:1" }, writer), null, writer = writer)
        vm.readmit.allowed = true
    }

    @After
    fun close() = server.shutdown()

    private fun until(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!done()) { assertTrue("waited for: $what", System.currentTimeMillis() < end); shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(5) }
    }

    private fun openAli() { vm.openStudent(7); until("what can be done") { now.info != null }; vm.readmit.open() }
    private fun show(content: @Composable () -> Unit) = compose.setContent { TaleemTheme(ThemeMode.Light) { Surface(Modifier.fillMaxSize()) { content() } } }
    private fun shown(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().size

    @Test
    fun back_soon_keeps_the_number_the_seat_and_the_roll() {
        openAli()
        assertEquals("same", now.draft.number)
        assertEquals(listOf<Long?>(2, 3), listOf(now.draft.classId, now.draft.sectionId))
        assertEquals("the old roll number is still his", 1, now.keptRoll)
        vm.readmit.edit { it.copy(sectionId = 4) }
        assertNull("not in another section", now.keptRoll)
        vm.readmit.edit { it.copy(sectionId = 3, reason = "Family moved back") }
        vm.readmit.save()
        until("the page is fresh") { vm.profile.value.data?.rollNo == 1 }
        assertFalse(now.open)
        assertNull("nothing is left to do", now.info)
        assertEquals("Ali is back in Class 3 A, roll 1.", vm.notice.value?.text)
        assertEquals(1, school.sent.size)
        listOf("\"section_id\":3", "\"number\":\"same\"", "\"reason\":\"Family moved back\"").forEach { assertTrue(it, it in school.sent[0]) }
        assertFalse("empty: the school gives it", "roll_no" in school.sent[0])
    }

    @Test
    fun back_late_is_offered_a_new_number_and_the_school_may_choose() {
        school.suggested = "new"
        openAli()
        assertEquals("new", now.draft.number)
        assertNull("a new number starts with a new roll number", now.keptRoll)
        vm.readmit.chooseClass(5)
        assertEquals("the only section is chosen", 6L, now.draft.sectionId)
        vm.readmit.chooseClass(2)
        assertNull("two sections: ask", now.draft.sectionId)
        vm.readmit.edit { it.copy(number = "same", reason = "Came back") }
        vm.readmit.save()
        assertEquals(setOf("section_id"), now.errors.keys)
        assertTrue("nothing was sent", school.sent.isEmpty())
    }

    @Test
    fun mistakes_are_said_at_their_place_and_what_was_typed_stays() {
        openAli()
        vm.readmit.save()
        assertEquals(setOf("reason"), now.errors.keys)
        vm.readmit.edit { it.copy(reason = "Came back", date = "2020-06-01") }
        vm.readmit.save()
        assertEquals("before he left", setOf("date"), now.errors.keys)

        school.refusal = """{"message":"x","errors":{"roll_no":["Roll number 2 is already used in this section."]}}"""
        vm.readmit.edit { it.copy(date = "2020-06-20", roll = "2") }
        vm.readmit.save()
        until("the refusal") { !now.saving }
        assertEquals("Roll number 2 is already used in this section.", now.errors["roll_no"])
        assertNull(now.error)
        assertTrue(now.open)

        // Not about one answer: said above the button.
        school.refusal = """{"message":"x","errors":{"students":["Your plan allows 150 students."]}}"""
        vm.readmit.edit { it.copy(roll = "3") }
        vm.readmit.save()
        until("the refusal") { !now.saving }
        assertEquals("Your plan allows 150 students.", now.error)
        assertEquals("Came back", now.draft.reason)
        assertNotEquals("changed answers are a new request", school.keys[0], school.keys[1])
    }

    @Test
    fun without_a_connection_nothing_is_lost_and_the_same_request_is_sent_again() {
        openAli()
        vm.readmit.edit { it.copy(reason = "Came back") }
        school.down = true
        vm.readmit.save()
        until("the problem") { now.error != null }
        assertTrue(now.open)
        assertFalse(now.saving)
        school.down = false
        vm.readmit.save()
        until("he is back") { vm.profile.value.data?.rollNo == 1 }
        assertEquals("never twice", school.keys[0], school.keys[1])
    }

    @Test
    fun a_page_that_could_not_ask_offers_to_try_again() {
        school.down = true
        vm.openStudent(7)
        until("the problem") { now.loadError != null }
        show { val s by vm.readmit.state.collectAsState(); ReadmitCard(s, vm.readmit::open) { vm.readmit.load(7) } }
        school.down = false
        compose.onNodeWithText("Try again").performClick()
        until("the answer") { now.info != null }
        compose.waitForIdle()
        compose.onNodeWithText("Left the school on 10 Jun 2020").assertExists()
        assertEquals(1, shown("Old unpaid fee"))
        compose.onNodeWithText("Re-admit").performClick()
        assertTrue(now.open)
    }

    @Test
    fun only_people_who_may_are_offered_it() {
        vm.readmit.allowed = false
        vm.openStudent(7)
        until("the student") { vm.profile.value.data?.name == "Ali" && !vm.profile.value.loading }
        assertTrue("not even asked", school.asked.isEmpty())
        // The school has the last word.
        vm.readmit.allowed = true
        school.forbidden = true
        vm.openStudent(7)
        until("the refusal") { school.asked.size == 1 }
        Thread.sleep(100)
        shadowOf(Looper.getMainLooper()).idle()
        assertNull(now.info)
        assertNull("no card at all", now.loadError)
    }

    @Test
    fun someone_who_is_here_has_nothing_to_do() {
        vm.openStudent(8)
        until("the student") { vm.profile.value.data?.name == "Sara" && !vm.profile.value.loading }
        assertTrue(school.asked.isEmpty())
        assertNull(now.info)
    }

    @Test
    fun new_admission_of_someone_who_left_opens_his_record_and_the_box() {
        vm.openAdmission()
        until("the form") { vm.admission.value.form.data != null }
        vm.editAdmission { it.copy(name = "Ali", sectionId = 3, fatherName = "Akbar") }
        vm.admit()
        until("the alert") { vm.admission.value.duplicate != null }
        assertEquals(7L, vm.admission.value.leftStudent)
        assertTrue("no field is called left_student", vm.admission.value.errors.isEmpty())
        vm.openAndReadmit(7)
        until("the box") { now.open }
        assertEquals(7L, vm.profileFor.value)
        vm.readmit.edit { it.copy(reason = "Came back") }
        vm.readmit.save()
        until("he is back") { vm.profile.value.data?.rollNo == 1 }
        assertEquals("the form he was typed in is done with", "", vm.admission.value.draft.name)
    }

    @Test
    fun the_alert_offers_the_record_or_another_child() {
        var opened = 0L
        var anyway = 0
        show { AdmissionScreen(AdmissionState(duplicate = "Ali left the school.", leftStudent = 7), {}, {}, {}, { null }, {}, {}, { anyway++ }, {}, {}, {}, {}, { opened = it }) }
        compose.onNodeWithText("Open and re-admit").performClick()
        compose.onNodeWithText("Another child: admit as new").performClick()
        assertEquals(7L, opened)
        assertEquals(1, anyway)
        assertEquals(0, shown("Admit anyway"))
    }

    @Test
    fun a_student_still_here_or_of_another_branch_is_not_offered() {
        show { AdmissionScreen(AdmissionState(duplicate = "Ali is already admitted."), {}, {}, {}, { null }, {}, {}, {}, {}, {}, {}, {}) }
        assertEquals(1, shown("Admit anyway"))
        assertEquals(0, shown("re-admit"))
    }

    @Test
    fun nothing_is_shown_when_there_is_nothing_to_do() {
        show { ReadmitCard(ReadmitState(7), {}, {}) }
        assertEquals(0, shown("Re-admit"))
    }
}
