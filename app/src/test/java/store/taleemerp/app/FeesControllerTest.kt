package store.taleemerp.app

import java.nio.file.Files
import java.util.Collections
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import store.taleemerp.app.ui.admin.FeesController
import store.taleemerp.core.data.AdminRepository
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.data.PortalRepository
import store.taleemerp.core.data.SnapshotStore
import store.taleemerp.core.network.ApiClient

/**
 * Money is taken once, whatever the connection does. The made-up school keeps the website's rules: an
 * invoice takes no more than is due, and a key it knows gets the answer it gave before.
 */
class FeesControllerTest {
    private enum class Line { Works, AnswerLost, NeverArrives }

    private class School : Dispatcher() {
        /** Student id to what is due; the invoice of student 1 is number 10. */
        val due = mutableMapOf(1L to 5000.0, 2L to 3000.0)
        val payments: MutableList<Pair<String, Double>> = Collections.synchronizedList(mutableListOf())
        val asked: MutableList<String> = Collections.synchronizedList(mutableListOf())
        private val answers = mutableMapOf<String, String>()
        @Volatile var line = Line.Works
        @Volatile var slow = 0L

        @Synchronized
        override fun dispatch(request: RecordedRequest): MockResponse {
            val path = request.path!!
            if (request.method == "GET") {
                val id = path.substringAfter("student=", "").toLongOrNull() ?: return json("""{"methods":{"cash":"Cash"},"recent":[]}""")
                val open = due.getValue(id).let { if (it > 0) """{"id":${id * 10},"title":"December","due_date":"2026-12-10","total":5000,"balance":$it}""" else "" }
                return json("""{"family":[{"id":$id,"name":"Student $id","invoices":[$open]}],"methods":{"cash":"Cash","jazzcash":"JazzCash"},"today":"2026-12-24"}""")
            }
            val key = request.getHeader("Idempotency-Key")!!
            asked += key
            if (line == Line.NeverArrives) return MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
            answers[key]?.let { return json(it, 201) }
            val lines = ApiClient.json.parseToJsonElement(request.body.readUtf8()).jsonObject.getValue("lines").jsonObject
            val (invoice, l) = lines.entries.single()
            val amount = (l as JsonObject).getValue("amount").jsonPrimitive.doubleOrNull!!
            val student = invoice.toLong() / 10
            if (amount > due.getValue(student)) return json("""{"message":"More than is due.","errors":{"lines.$invoice":["More than is due."]}}""", 422)
            due[student] = due.getValue(student) - amount
            payments += "Student $student" to amount
            answers[key] = """{"message":"Payment received","receipt":{"group":"RCP-${payments.size}","amount":$amount,"student_id":$student,"student":"Student $student","balance":${due[student]}}}"""
            if (line == Line.AnswerLost) return MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST)
            return json(answers.getValue(key), 201).setBodyDelay(slow, TimeUnit.MILLISECONDS)
        }

        private fun json(body: String, code: Int = 200) = MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)
    }

    private val school = School()
    private val server = MockWebServer().apply { dispatcher = school }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private lateinit var c: FeesController
    private val s get() = c.collect.value

    @Before
    fun open() {
        server.start()
        val url = server.url("/").toString()
        val http = OkHttpClient.Builder().retryOnConnectionFailure(false).build()
        c = FeesController(scope, AdminRepository(PortalRepository(ApiClient.raw(url, http), SnapshotStore(Files.createTempDirectory("snap").toFile())) { "school:1" }, ApiWriter(http, url, retryDelaysMs = emptyList())), null, null)
        c.collectShown = true
    }

    @After
    fun close() { scope.cancel(); server.shutdown() }

    private fun until(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!done()) { assertTrue("waited for: $what. Now: $s", System.currentTimeMillis() < end); Thread.sleep(5) }
    }

    private fun open(student: Long) { c.pick(student); until("the dues of $student") { s.studentId == student && s.page != null } }
    private fun answered() = until("an answer") { !s.busy && !s.loading }
    private fun type(amount: String) = amount.forEach { c.key(it.toString()) }

    @Test
    fun one_payment_however_often_it_is_asked_for() {
        school.slow = 300
        open(1)
        assertEquals("filled with what is due", 5000.0, s.total, 0.0)
        repeat(5) { c.receive() }
        assertTrue(s.busy)
        assertNull("nothing is said before the school has answered", s.done)
        until("the receipt") { s.done != null }
        repeat(3) { c.receive() }
        assertEquals(listOf("Student 1" to 5000.0), school.payments)
        assertEquals("RCP-1", s.done!!.group)
    }

    @Test
    fun the_same_payment_again_after_no_answer_is_counted_once() {
        open(1)
        school.line = Line.AnswerLost
        c.receive(); answered()
        assertNull(s.done)
        assertTrue(s.error!!, "only once" in s.error!!)
        school.line = Line.Works
        c.receive(); until("the receipt") { s.done != null }
        assertEquals(listOf("Student 1" to 5000.0), school.payments)
        assertEquals("both under one key", 1, school.asked.toSet().size)
    }

    @Test
    fun another_student_after_no_answer_is_a_payment_of_its_own() {
        open(1)
        school.line = Line.AnswerLost
        c.receive(); answered()
        school.line = Line.Works
        open(2)
        c.receive(); until("the receipt") { s.done != null }
        assertEquals("Student 2", s.done!!.student)
        assertEquals(listOf("Student 1" to 5000.0, "Student 2" to 3000.0), school.payments)
    }

    @Test
    fun a_changed_amount_after_no_answer_first_looks_whether_the_money_has_arrived() {
        open(1)
        type("2000")
        school.line = Line.AnswerLost
        c.receive(); answered()
        school.line = Line.Works
        c.key("delete")
        c.receive(); until("the new dues") { !s.busy && !s.loading && s.page != null && s.error != null }
        assertEquals("the second one was not sent", listOf("Student 1" to 2000.0), school.payments)
        assertTrue(s.error!!, "probably arrived" in s.error!!)
        assertEquals("what is due now", 3000.0, s.total, 0.0)
        assertNull(s.done)
    }

    @Test
    fun a_changed_amount_is_sent_when_the_first_never_arrived() {
        open(1)
        type("2000")
        school.line = Line.NeverArrives
        c.receive(); answered()
        school.line = Line.Works
        c.key("delete")
        c.receive(); until("the receipt") { s.done != null }
        assertEquals(listOf("Student 1" to 200.0), school.payments)
        assertEquals("a new key", 2, school.asked.toSet().size)
    }

    @Test
    fun a_refusal_shows_the_reason_and_nothing_is_received() {
        open(1)
        school.due[1] = 1000.0 // somebody else took a payment meanwhile
        c.receive(); answered()
        assertNull(s.done)
        assertEquals("More than is due.", s.errors["lines.10"])
        assertNull("the school did answer", s.unsure)
        assertTrue(school.payments.isEmpty())
    }

    @Test
    fun nothing_is_sent_without_a_transaction_id_or_with_too_much() {
        open(1)
        c.edit { it.copy(method = "jazzcash") }
        c.receive()
        assertFalse(s.busy)
        assertNotNull(s.errors["reference"])
        c.edit { it.copy(method = "cash") }
        type("6000")
        assertEquals(1000.0, s.over, 0.0)
        c.receive()
        assertFalse(s.busy)
        c.line(10, amount = "5500")
        c.receive()
        assertNotNull(s.errors["lines.10"])
        assertTrue(school.asked.isEmpty())
    }

    @Test
    fun an_answer_that_comes_after_leaving_is_told() {
        school.slow = 300
        open(1)
        c.receive()
        c.collectShown = false
        c.openCollect(2) // a payment on its way comes first
        assertEquals(1L, s.studentId)
        until("the message") { c.told.value != null }
        assertTrue(c.told.value!!.text, "received from Student 1" in c.told.value!!.text)
        assertNull("the next time it starts anew", s.studentId)
    }
}
