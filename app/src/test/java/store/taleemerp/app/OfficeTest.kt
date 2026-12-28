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
import java.util.concurrent.TimeUnit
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
import store.taleemerp.app.ui.office.GenerateFeesScreen
import store.taleemerp.app.ui.office.OfficeViewModel
import store.taleemerp.app.ui.office.PasswordRequestsScreen
import store.taleemerp.app.ui.office.SendSmsScreen
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.data.PortalRepository
import store.taleemerp.core.data.SnapshotStore
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.network.ApiClient

/** The office pages against a real (local) web server that answers like the website. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h1200dp-xhdpi")
class OfficeTest {
    @get:Rule
    val compose = createComposeRule()

    private class School : Dispatcher() {
        /** Answers by "METHOD path", newest last; the last one stays. */
        val answers = java.util.concurrent.ConcurrentHashMap<String, MutableList<Pair<Int, String>>>()
        val sent: MutableList<RecordedRequest> = Collections.synchronizedList(mutableListOf())
        val bodies: MutableList<String> = Collections.synchronizedList(mutableListOf())
        fun on(what: String, body: String, code: Int = 200) { answers.getOrPut(what) { Collections.synchronizedList(mutableListOf()) } += code to body }
        fun now(what: String, body: String, code: Int = 200) { answers.remove(what); on(what, body, code) }

        override fun dispatch(request: RecordedRequest): MockResponse {
            sent += request
            bodies += request.body.readUtf8()
            val list = answers["${request.method} " + request.path!!.removePrefix("/api/v1/admin/").substringBefore('?')] ?: return MockResponse().setResponseCode(404).setBody("""{"message":"Nothing here"}""")
            val (code, body) = if (list.size > 1) list.removeAt(0) else list[0]
            return MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)
        }
    }

    private val school = School()
    private val server = MockWebServer().apply { dispatcher = school }
    private val saved = Files.createTempDirectory("snap").toFile()
    private lateinit var vm: OfficeViewModel

    @Before
    fun open() {
        server.start()
        val url = server.url("/").toString()
        val http = OkHttpClient()
        vm = OfficeViewModel(PortalRepository(ApiClient.raw(url, http), SnapshotStore(saved)) { "school:1" }, ApiWriter(http, url, retryDelaysMs = emptyList()))
    }

    @After
    fun close() = server.shutdown()

    private fun until(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!done()) { assertTrue("waited for: $what", System.currentTimeMillis() < end); shadowOf(Looper.getMainLooper()).idleFor(20, TimeUnit.MILLISECONDS); Thread.sleep(5) }
    }

    private fun show(content: @Composable () -> Unit) = compose.setContent { TaleemTheme(ThemeMode.Light) { Surface(Modifier.fillMaxSize()) { content() } } }
    private fun shown(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun sent(method: String) = school.sent.zip(school.bodies).filter { it.first.method == method }

    @Test
    fun a_subject_is_changed_and_mistakes_stay_at_their_field() {
        school.on("GET subjects", """{"subjects":[{"id":2,"name":"English","code":"ENG","type":"theory","is_optional":false,"classes":5}],"types":{"theory":"Theory"},"can":{"create":true,"edit":true,"delete":true}}""")
        vm.loadSubjects()
        until("the list") { vm.subjects.value.data != null && !vm.subjects.value.loading }
        vm.openSubject(vm.subjects.value.data!!.subjects[0])
        vm.editSubject { it.copy(name = "") }
        vm.saveSubject()
        assertEquals(setOf("name"), vm.subject.value!!.errors.keys)
        assertTrue("nothing was sent", sent("PUT").isEmpty())

        school.on("PUT subjects/2", """{"message":"x","errors":{"code":["The code has already been taken."]}}""", 422)
        vm.editSubject { it.copy(name = "English 2", code = "URD") }
        vm.saveSubject()
        until("the refusal") { vm.subject.value?.save?.busy == false }
        assertEquals("The code has already been taken.", vm.subject.value!!.errors["code"])
        assertEquals("what was typed is still there", "English 2", vm.subject.value!!.name)

        school.now("PUT subjects/2", """{"message":"Subject saved."}""")
        vm.editSubject { it.copy(code = "ENG") }
        vm.saveSubject()
        until("saved") { vm.subject.value == null }
        assertEquals("Subject saved.", vm.notice.value?.text)

        // Used in a class: the website's words, and the subject is still open.
        school.on("DELETE subjects/2", """{"message":"x","errors":{"subject":["This subject is assigned to classes."]}}""", 422)
        vm.openSubject(vm.subjects.value.data!!.subjects[0])
        vm.deleteSubject()
        until("the refusal") { vm.subject.value?.save?.error != null }
        assertEquals("This subject is assigned to classes.", vm.subject.value!!.save.error)
    }

    @Test
    fun the_timetable_of_a_class_and_of_a_teacher() {
        val bell = """"periods":[{"id":9,"name":"2","starts_at":"08:40","ends_at":"09:20","is_break":false},{"id":7,"name":"3","starts_at":"09:20","ends_at":"10:00","is_break":false}],"days":{"1":"Monday","2":"Tuesday","5":"Friday"},"sections":[{"id":3,"label":"Class 1 – A"}],"teachers":[{"id":5,"name":"Sana"}]"""
        school.on("GET timetable", """{$bell,"filters":{"section":3,"teacher":null},"entries":[{"id":1,"day":2,"period_id":7,"subject":"Urdu","teacher":"Sana"},{"id":2,"day":2,"period_id":9,"subject":"English","teacher":"Imran","room":"4"},{"id":3,"day":1,"period_id":7,"subject":"Science"}]}""")
        vm.loadTimetable()
        until("the class") { vm.timetable.value.data != null && !vm.timetable.value.loading }
        val p = vm.timetable.value.data!!
        assertEquals(listOf(1, 2, 5), p.dayNumbers)
        assertEquals("in the order of the bell", listOf("English" to "Imran", "Urdu" to "Sana"), p.lessons(2).map { it.subject to it.teacher })
        school.now("GET timetable", """{$bell,"filters":{"section":null,"teacher":5},"entries":[{"id":1,"day":2,"period_id":7,"subject":"Urdu","teacher":"Sana","section":"Class 1 A"}]}""")
        vm.loadTimetable(teacher = 5)
        assertTrue("the choice stays on the screen meanwhile", vm.timetable.value.data != null)
        until("the teacher") { vm.timetable.value.data?.filters?.teacher == 5L }
        assertEquals("the class stands where the teacher did", "Class 1 A", vm.timetable.value.data!!.lessons(2).single().teacher)
        assertTrue(school.sent.last().path!!.endsWith("timetable?teacher=5"))
    }

    @Test
    fun invoices_are_searched_filtered_and_read_page_by_page() {
        fun page(n: Int, id: Int) = """{"items":{"data":[{"id":$id,"invoice_no":"INV-$id","total":3000,"balance":3000,"student":{"id":4,"name":"Ali"}}],"current_page":$n,"last_page":2,"total":2},"summary":{"count":2,"balance":6000},"classes":[]}"""
        school.on("GET fees/invoices", page(1, 1))
        school.on("GET fees/invoices", page(2, 2))
        vm.loadInvoices()
        until("the first page") { vm.invoices.value.rows.size == 1 && !vm.invoices.value.loading }
        vm.loadInvoices(more = true)
        until("the second page") { vm.invoices.value.rows.map { it.id } == listOf(1L, 2L) }
        vm.filterInvoices(status = 1)
        vm.filterInvoices(search = "Ali Khan")
        until("the search") { school.sent.last().path!!.contains("search=Ali+Khan") && !vm.invoices.value.loading }
        assertTrue(school.sent.last().path!!.contains("status=overdue"))

        school.on("GET fees/invoices/2", "{}", 503)
        vm.openInvoice(vm.invoices.value.rows.last())
        until("the problem") { vm.invoicePage.value.error != null }
        school.now("GET fees/invoices/2", """{"invoice":{"id":2,"items":[{"description":"Tuition","amount":3000,"net":3000}]},"payments":[]}""")
        vm.openInvoice(vm.invoice.value)
        until("the invoice") { vm.invoicePage.value.data?.invoice?.items?.size == 1 }
    }

    private fun openGenerate() {
        school.on("GET fees/generate", """{"session":{"id":1,"name":"2026-27"},"classes":[{"id":2,"name":"Class 2","sections":[]}],"defaults":{"period":"2026-12","issue_date":"2026-12-28","due_date":"2026-12-31"},"periodsDone":[]}""")
        vm.openGenerate()
        until("the form") { vm.generate.value.page != null }
    }

    @Test
    fun fees_are_made_only_after_a_question_and_never_twice() {
        openGenerate()
        show { val s by vm.generate.collectAsState(); GenerateFeesScreen(s, vm::shiftGenerate, vm::editGenerate, vm::makeFees, vm::openGenerate, {}) }
        assertTrue("[] means that no month is made yet", shown("Not made yet"))
        compose.onNodeWithText("Make the fee of December 2026").performClick()
        assertTrue("first the question", sent("POST").isEmpty())
        school.on("POST fees/generate", "{}", 503)
        compose.onNodeWithText("Make fees").performClick()
        until("the problem") { vm.generate.value.save.error != null }
        school.now("POST fees/generate", """{"message":"3 invoices created.","run":{"id":8,"status":"done","total":3,"processed":3,"created":3,"skipped":0}}""")
        vm.makeFees()
        until("made") { vm.generate.value.run != null }
        compose.waitForIdle()
        assertTrue(shown("3 invoices made"))
        val (a, b) = sent("POST")
        assertEquals("the same request again", a.first.getHeader("Idempotency-Key"), b.first.getHeader("Idempotency-Key"))
        assertTrue(b.second, "\"scope\":\"all\"" in b.second && "\"period\":\"2026-12\"" in b.second && "\"kind\":\"monthly\"" in b.second)
        // Another month is another request.
        vm.shiftGenerate(1)
        assertEquals("2027-01", vm.generate.value.period)
        assertNull(vm.generate.value.run)
        vm.makeFees()
        until("sent") { sent("POST").size == 3 }
        assertNotEquals(b.first.getHeader("Idempotency-Key"), sent("POST")[2].first.getHeader("Idempotency-Key"))
    }

    @Test
    fun a_big_school_is_followed_until_it_is_done() {
        openGenerate()
        school.on("POST fees/generate", """{"message":"Making invoices for 900 students.","run":{"id":8,"status":"pending","total":900}}""")
        school.on("GET fees/generate/runs/8", """{"id":8,"status":"running","total":900,"processed":400,"created":400}""")
        school.on("GET fees/generate/runs/8", """{"id":8,"status":"done","total":900,"processed":900,"created":900}""")
        vm.editGenerate { it.copy(classId = 2) }
        vm.makeFees()
        until("half way") { vm.generate.value.run?.processed == 400 }
        until("done") { vm.generate.value.run?.finished == true }
        assertTrue("\"class_id\":2" in sent("POST").single().second)
    }

    @Test
    fun an_sms_is_counted_shown_and_then_sent_once() {
        school.on("GET messages/compose", """{"classes":[{"id":2,"name":"Class 2","sections":[]},{"id":3,"name":"Class 3","sections":[]}],"templates":[],"sms":{"name":"Phone","cost":1.5},"hasFees":true}""")
        school.on("POST messages/preview", """{"count":2,"parts":4,"cost":6,"slow":null,"samples":[{"to":"0300-1112201","name":"Tariq","body":"Dear Tariq, school is closed."}],"unknown":[]}""")
        school.on("POST messages/send", """{"message":"2 SMS queued.","batch":4}""")
        vm.openSms()
        until("the form") { vm.sms.value.page != null }
        show { val s by vm.sms.collectAsState(); SendSmsScreen(s, vm::editSms, vm::checkSms, vm::sendSms, vm::closeSmsPreview, vm::openSms, {}, {}) }
        compose.onNodeWithText("Check and send").performClick()
        compose.waitForIdle()
        assertTrue(shown("Write the message."))
        vm.editSms { it.copy(body = "School is closed.", classes = setOf(3)) }
        compose.onNodeWithText("Check and send").performClick()
        until("the count") { vm.sms.value.preview != null }
        compose.waitForIdle()
        assertTrue(shown("Send to 2 people?") && shown("4 SMS") && shown("Dear Tariq"))
        assertEquals("nothing went out yet", 1, sent("POST").size)
        compose.onNodeWithText("Send now").performClick()
        until("sent") { vm.notice.value?.text == "2 SMS queued." }
        assertTrue(sent("POST").last().second, "\"class_ids\":[3]" in sent("POST").last().second && "\"channel\":\"sms\"" in sent("POST").last().second)
        assertEquals("the words are gone, so it can't be sent again by mistake", "", vm.sms.value.body)
        // Changed words must be counted again.
        vm.editSms { it.copy(body = "Again") }
        vm.checkSms()
        until("the count") { vm.sms.value.preview != null }
        vm.editSms { it.copy(body = "Again!") }
        assertNull(vm.sms.value.preview)
    }

    @Test
    fun a_school_without_sms_is_told_so() {
        school.on("GET messages/compose", """{"classes":[],"templates":[],"sms":null,"hasFees":false}""")
        vm.openSms()
        until("the form") { vm.sms.value.page != null }
        show { val s by vm.sms.collectAsState(); SendSmsScreen(s, vm::editSms, vm::checkSms, vm::sendSms, vm::closeSmsPreview, vm::openSms, {}, {}) }
        assertTrue(shown("SMS is not set up yet"))
        assertFalse("nothing pretends to send", shown("Check and send"))
    }

    @Test
    fun a_new_password_is_shown_once_and_kept_nowhere() {
        school.on("GET password-requests", """{"requests":[{"id":5,"name":"Sana Malik","role":"Teacher","login":"sana@al-noor","phone":"0301-2223334","asked_at":null,"locked":true}]}""")
        school.on("POST password-requests/5", """{"message":"x","credentials":{"name":"Sana Malik","login":"sana@al-noor","password":"blue-river-42","phone":"0301-2223334","url":"https://taleemerp.net/login","default":false}}""")
        vm.loadPasswords()
        until("the list") { vm.passwords.value.list?.size == 1 }
        show { val s by vm.passwords.collectAsState(); PasswordRequestsScreen(s, vm::loadPasswords, vm::newPassword, vm::dismissRequest, vm::forgetPassword) }
        compose.onNodeWithText("Make a new password").performClick()
        assertTrue("first the question", sent("POST").isEmpty())
        school.now("GET password-requests", """{"requests":[]}""")
        compose.onNodeWithText("Make it").performClick()
        until("the password") { vm.passwords.value.made != null }
        compose.waitForIdle()
        assertTrue(shown("blue-river-42") && shown("Send by WhatsApp"))
        assertNull("the school keeps no copy to repeat", sent("POST").single().first.getHeader("Idempotency-Key"))
        assertFalse("not in a log either", "blue-river-42" in vm.passwords.value.toString())
        compose.onNodeWithText("Done").performClick()
        compose.waitForIdle()
        assertNull(vm.passwords.value.made)
        assertFalse(shown("blue-river-42"))
        assertTrue("nothing on the phone", saved.walkTopDown().filter { it.isFile }.none { "blue-river-42" in it.readText() })
    }

    @Test
    fun a_refused_request_is_said_and_can_be_tried_again() {
        school.on("GET password-requests", """{"requests":[{"id":5,"name":"Sana Malik"}]}""")
        school.on("POST password-requests/5", """{"message":"You do not have permission to do this."}""", 403)
        vm.loadPasswords()
        until("the list") { vm.passwords.value.list != null }
        vm.newPassword(5)
        vm.newPassword(5) // a double tap
        until("the refusal") { vm.notice.value != null }
        assertFalse(vm.notice.value!!.ok)
        assertEquals(1, sent("POST").size)
        assertTrue(vm.passwords.value.busy.isEmpty())
    }
}
