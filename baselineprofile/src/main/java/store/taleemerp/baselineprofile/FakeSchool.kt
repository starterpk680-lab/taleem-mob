package store.taleemerp.baselineprofile

import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import java.net.InetAddress

/**
 * A made-up school with 1,000 students, answering like the website's API on the emulator's own
 * address. Nothing here is real, and nothing here goes into the app.
 */
class FakeSchool {
    private val server = MockWebServer()

    fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse = answer(request)
        }
        server.start(InetAddress.getByName("127.0.0.1"), PORT)
    }

    fun stop() = server.shutdown()

    private fun json(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)

    private fun answer(request: RecordedRequest): MockResponse {
        val url = request.requestUrl ?: return MockResponse().setResponseCode(400)
        val path = url.encodedPath.removePrefix("/api/v1/")
        return when {
            path == "auth/login" -> json("""{"token":"test-token","school":{"slug":"test-school","name":"Test School"},"user":{"id":1,"name":"Test Owner","user_type":"staff","role_label":"Owner"}}""")
            path == "me" -> json(ME)
            path == "admin/dashboard" -> json(DASHBOARD)
            path == "admin/students" -> json(students(url.queryParameter("page")?.toIntOrNull() ?: 1))
            path.matches(Regex("admin/students/\\d+")) -> json(student(path.substringAfterLast('/').toInt()))
            path == "teacher/home" -> json(REGISTERS)
            path.matches(Regex("teacher/attendance/\\d+")) -> json(REGISTER)
            path == "admin/reports/fee-collection" -> json(MONTHS)
            path == "admin/fees/payments" -> json(PAYMENTS)
            path == "admin/fees" -> json(FEES)
            path == "admin/fees/collect/search" -> json("""{"students":[${(1..8).joinToString(",") { """{"id":$it,"name":"${name(it)}","admission_no":"${admission(it)}","class":"Class 5 A","balance":2500}""" }}]}""")
            path == "admin/fees/collect" && request.method == "POST" -> json("""{"message":"Payment received","receipt":{"group":"RCP-000900","amount":2500,"student_id":3,"student":"Student 3","paid_on":"2026-12-23","balance":0,"pdf_url":"http://127.0.0.1:$PORT/receipt.pdf"}}""").setResponseCode(201).setBodyDelay(700, java.util.concurrent.TimeUnit.MILLISECONDS)
            path == "admin/fees/collect" -> json(collect(url.queryParameter("student")?.toIntOrNull()))
            path == "admin/expenses" -> json("""{"items":{"data":[{"id":1,"spent_on":"2026-12-22","amount":4500,"category":"Electricity","payee":"K-Electric","status":"pending","by":"Test Clerk"}],"current_page":1,"last_page":1,"total":1},"totals":{"approved":0,"pending":4500},"approval":true,"can":{"create":true,"approve":true}}""")
            path == "notifications" -> json("""{"data":[],"unread":0}""")
            else -> MockResponse().setResponseCode(404).setBody("""{"message":"Not in the test school"}""")
        }
    }

    private fun name(i: Int) = "Student $i"
    private fun admission(i: Int) = "ADM-%04d".format(i)

    private fun students(page: Int): String {
        val rows = ((page - 1) * PAGE + 1..page * PAGE).joinToString(",") {
            """{"id":$it,"name":"${name(it)}","admission_no":"${admission(it)}","father_name":"Father $it","class":"Class ${it % 10 + 1} A","roll_no":${it % 40 + 1}}"""
        }
        return """{"data":[$rows],"next_page":${if (page * PAGE < TOTAL) page + 1 else "null"},"total":$TOTAL,"classes":[{"id":1,"name":"Class 1"},{"id":2,"name":"Class 2"},{"id":3,"name":"Class 3"}]}"""
    }

    private fun student(id: Int) = """{"id":$id,"name":"${name(id)}","admission_no":"${admission(id)}","father_name":"Father $id","gender":"male","date_of_birth":"2015-04-02",
        "admission_date":"2024-03-01","class":"Class 5 A","roll_no":7,"guardians":[{"name":"Father $id","relation":"father","phone":"03001234567","primary":true}],
        "attendance":{"present":20,"absent":1,"late":1,"leave":0,"total":22,"percent":95.5},"fees":{"balance":2500,"overdue":0,"next_due":"2026-12-28"},
        "open_invoices":[{"invoice_no":"INV-1","title":"December fee","due_date":"2026-12-28","balance":2500}],"result":{"exam":"First term","percentage":81,"grade":"A"}}"""

    private fun collect(student: Int?) = if (student == null) """{"methods":{"cash":"Cash","bank":"Bank"},"today":"2026-12-23","recent":[]}"""
    else """{"family":[{"id":$student,"name":"${name(student)}","admission_no":"${admission(student)}","class":"Class 5 A","status":"active",
        "invoices":[{"id":11,"invoice_no":"INV-11","title":"December fee","due_date":"2026-12-28","total":2500,"paid":0,"balance":2500}]}],
        "guardian":{"name":"Father $student","relation":"father"},"methods":{"cash":"Cash","bank":"Bank"},"today":"2026-12-23","recent":[],"can":{"discount":true,"message":true}}"""

    companion object {
        /** Same port as API_BASE_URL of the app's "benchmark" build. */
        const val PORT = 8099
        private const val PAGE = 25
        private const val TOTAL = 1000

        private const val ME = """{"user":{"id":1,"name":"Test Owner","user_type":"staff","is_owner":true,"role_label":"Owner"},
            "school":{"slug":"test-school","name":"Test School","type":"school","city":"Lahore","modules":["fees","attendance","exams","communication","homework","events","library"]},
            "permissions":[],"branches":{"active_id":1,"items":[{"id":1,"name":"Main campus","is_main":true}]},"subscription":{"status":"active","can_write":true}}"""

        private const val DASHBOARD = """{"date":"2026-12-23","stats":{"students":1000,"admissions_month":12,"staff":46},
            "attendance":{"sections":30,"taken":28,"present":930,"absent":45,"leave":10,"percent":94.6,"pending":[{"id":1,"label":"Class 4 B"},{"id":2,"label":"Class 9 A"}],"staff":{"present":44,"total":46}},
            "fees":{"today":48500,"month":1250000,"outstanding":380000,"overdueStudents":64,"expensesMonth":210000,"pendingExpenses":1},
            "can":{"students":true,"staff":true,"attendance":true,"mark_attendance":true,"fees":true,"notices":true,"post_notice":true}}"""

        private val REGISTERS = """{"date":"2026-12-23","registers":[${(1..12).joinToString(",") { """{"section_id":$it,"label":"Class $it A","strength":34}""" }}],"can":{"attendance":true}}"""

        private val REGISTER = """{"date":"2026-12-23","working_day":true,"section":{"id":1,"label":"Class 1 A"},"can_mark":true,"allow_late":true,
            "students":[${(1..34).joinToString(",") { """{"id":$it,"name":"Student $it","roll_no":$it,"father_name":"Father $it"}""" }}]}"""

        private val MONTHS = """{"report":{"key":"fee-collection","title":"Fee collection"},"result":{"columns":[],"rows":[${listOf("Jul" to 980000, "Aug" to 1040000, "Sep" to 1115000, "Oct" to 1090000, "Nov" to 1180000, "Dec" to 1250000).joinToString(",") { """{"period":"${it.first} 2026","receipts":300,"amount":${it.second}}""" }}]}}"""

        private val PAYMENTS = """{"items":{"data":[${(1..30).joinToString(",") { """{"id":$it,"receipt_no":"RCP-$it","receipt_group":"RCP-$it","paid_on":"2026-12-23","amount":3500,"discount":0,"method":"Cash","status":"valid","student":{"id":$it,"name":"Student $it","admission_no":"ADM-$it"},"by":"Test Clerk"}""" }}],"current_page":1,"last_page":1,"total":30},
            "totals":{"amount":105000,"discount":0,"count":30},"can":{"reverse":true}}"""

        private val FEES = """{"summary":{"today":48500,"month":1250000,"outstanding":380000,"overdueStudents":64},
            "today":[${(1..12).joinToString(",") { """{"receipt_no":"RCP-$it","student":"Student $it","amount":3500,"method":"Cash","at":"2026-12-23T09:00:00+05:00"}""" }}],
            "overdue":[${(1..40).joinToString(",") { """{"student_id":$it,"name":"Student $it","admission_no":"ADM-$it","class":"Class 5 A","balance":2500,"oldest_due":"2026-12-10","invoices":1,"guardian":"Father $it","phone":"03001234567"}""" }}]}"""
    }
}
