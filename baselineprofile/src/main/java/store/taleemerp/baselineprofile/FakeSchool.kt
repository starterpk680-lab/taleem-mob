package store.taleemerp.baselineprofile

import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import java.net.InetAddress
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * A made-up school with 1,000 students, answering like the website's API on the emulator's own
 * address. Nothing here is real, and nothing here goes into the app.
 */
class FakeSchool {
    enum class Who { Owner, Teacher, Parent }

    /** Who signs in with whatever is typed. */
    @Volatile var who = Who.Owner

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
            path == "auth/login" -> json("""{"token":"test-token","school":{"slug":"test-school","name":"Test School"},"user":${user()}}""")
            path == "me" -> json(if (who == Who.Owner) ME else me())
            who == Who.Teacher -> teacher(path, request.method == "POST")
            who == Who.Parent -> parent(path)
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

    /* ------------------------------------------------------------ Teacher and parent */

    private fun user() = when (who) {
        Who.Owner -> """{"id":1,"name":"Test Owner","user_type":"staff","is_owner":true,"role_label":"Owner"}"""
        Who.Teacher -> """{"id":2,"name":"Test Teacher","user_type":"staff","role_label":"Teacher"}"""
        Who.Parent -> """{"id":3,"name":"Test Parent","user_type":"parent","role_label":"Parent"}"""
    }

    private fun me() = """{"user":${user()},"school":{"slug":"test-school","name":"Test School","type":"school","city":"Lahore","modules":["fees","attendance","exams","communication","homework","portal"]},
        "permissions":[${if (who == Who.Teacher) """"attendance.mark","timetable.view","homework.create","diary.create","students.view","marks.enter"""" else """"portal.access""""}],
        "children":[${if (who == Who.Parent) """{"id":1,"name":"Ahmed Raza","class":"Class 5 – A"},{"id":2,"name":"Sara Raza","class":"Class 2 – B"}""" else ""}],
        "subscription":{"status":"active","can_write":true}}"""

    private val today get() = LocalDate.now(ZoneId.of("Asia/Karachi"))

    /** Five lessons around this moment, so one of them always runs: start and end of each. */
    private fun lessons(): List<Pair<String, String>> {
        val now = LocalTime.now(ZoneId.of("Asia/Karachi")).toSecondOfDay() / 60
        val first = (now - 100).coerceIn(0, 24 * 60 - 230)
        fun clock(m: Int) = "%02d:%02d".format(m / 60, m % 60)
        return listOf(0, 40, 80, 140, 180).map { clock(first + it) to clock(first + it + 40) }
    }

    private val subjects = listOf("English", "Mathematics", "Urdu", "General Science", "Islamiyat")

    private fun teacher(path: String, save: Boolean): MockResponse = when {
        save -> json("""{"message":"Saved."}""").setBodyDelay(300, java.util.concurrent.TimeUnit.MILLISECONDS)
        path == "teacher/home" -> json("""{"date":"$today","working_day":true,"periods":[${lessons().mapIndexed { i, (a, b) -> """{"period_id":$i,"period":"${i + 1}","starts":"$a","ends":"$b","subject":"${subjects[i]}","class":"Class ${i + 1} A","section_id":${i + 1},"room":"$i"}""" }.joinToString(",")}],
            "registers":[{"section_id":1,"label":"Class 1 A","strength":34},{"section_id":2,"label":"Class 2 A","strength":30,"sheet":{"present":28,"absent":2}}],"hand_ins_waiting":3,"diary_today":0,"can":{"attendance":true,"diary":true,"homework":true}}""")
        path == "teacher/options" -> json("""{"today":"$today","homework_classes":[{"id":1,"name":"Class 1","sections":[{"id":1,"name":"A"},{"id":2,"name":"B"}]}],"diary_classes":[{"id":1,"name":"Class 1"}],"subjects":[{"id":1,"name":"Urdu"}],"submission_types":[{"value":"none","label":"No hand-in"},{"value":"photo","label":"Photo of the work"}]}""")
        path == "teacher/homework" -> json("""{"data":[${(1..14).joinToString(",") { """{"id":$it,"title":"Essay $it","class_id":1,"class":"Class ${it % 3 + 1}","section":"A","subject":"${subjects[it % 5]}","due_on":"${today.plusDays(8L - it).let { d -> if (it == 1) today else d }}","submission_type":"any","waiting":${it % 2},"handed_in":${it + 3},"can_manage":true}""" }}]}""")
        path.endsWith("/check") -> json("""{"homework":{"id":1,"title":"Essay 1","class":"Class 1","section":"A","subject":"Urdu","due_on":"$today","submission_type":"any"},"canCheck":true,"submissionCounts":{"waiting":1,"total":1},
            "students":[${(1..34).joinToString(",") { """{"id":$it,"name":"Student $it","roll_no":$it${if (it == 1) ""","submission":{"id":31,"status":"submitted","body":"My school is big.","by":"Father 1"}""" else ""}}""" }}]}""")
        path == "teacher/exams" -> json("""{"exams":[{"id":1,"name":"First term","papers":[{"id":3,"class":"Class 5","subject":"English","date":"$today","total_marks":50,"entered":20,"students":34},{"id":4,"class":"Class 6","subject":"English","total_marks":50,"entered":30,"students":30}]},
            {"id":2,"name":"Monthly test","published":true,"papers":[{"id":5,"class":"Class 5","subject":"English","total_marks":25,"entered":34,"students":34}]}]}""")
        path.endsWith("/marks") -> json("""{"exam":{"id":1,"name":"First term"},"paper":{"id":3,"class":"Class 5","subject":"English","total_marks":50,"pass_marks":20},
            "students":[${(1..34).joinToString(",") { """{"id":$it,"name":"Student $it","roll_no":$it,"section":"${if (it <= 17) "A" else "B"}"${if (it in 3..22) ""","marks":${20 + it}""" else ""}}""" }}]}""")
        path == "notifications" -> json("""{"data":[],"unread":0}""")
        else -> MockResponse().setResponseCode(404).setBody("""{"message":"Not in the test school"}""")
    }

    private fun parent(path: String): MockResponse {
        val child = path.removePrefix("portal/children/").substringBefore('/').toIntOrNull() ?: 0
        val name = if (child == 2) "Sara Raza" else "Ahmed Raza"
        fun day(d: Int) = lessons().mapIndexed { i, (a, b) -> """{"day":$d,"period_id":$i,"period":"${i + 1}","time":"$a–$b","subject":"${subjects[(i + d + child) % 5]}","teacher":"Teacher ${i + 1}"}""" }.joinToString(",")
        fun homework(from: Int, to: Int, past: Boolean) = (from..to).joinToString(",") { """{"id":$it,"title":"Essay $it","description":"Write it neatly, essay $it","subject":"${subjects[it % 5]}","assigned_on":"${today.minusDays(3)}","due_on":"${if (past) today.minusDays(it.toLong()) else today.plusDays(it.toLong())}","submission_type":"${if (it == 2) "any" else "none"}"${if (past) ""","check":"done"""" else ""}}""" }
        val invoices = """{"id":2,"invoice_no":"INV-2","title":"December fee","due_date":"${today.minusDays(5)}","total":5000,"paid":0,"balance":5000,"status":"overdue","items":[{"name":"Tuition fee","amount":4500},{"name":"Computer lab","amount":500}]}"""
        fun marks(n: Int) = """"obtained":${n * 5},"total":500,"percentage":$n,"grade":"A","result":"pass","position_class":3,"subjects":[${subjects.joinToString(",") { """{"subject":"$it","total":100,"obtained":$n,"grade":"A","pass":true}""" }}]"""
        return when (path.substringAfterLast('/')) {
            "summary" -> json("""{"child":{"id":$child,"name":"$name","admission_no":"ADM-$child","class":"Class 5 – A"},"modules":{"fees":true,"exams":true,"homework":true,"notices":true},"today":"$today",
                "summary":{"attendance":{"present":18,"absent":1,"leave":1,"total":20,"percent":90,"today":"present"},"fees":{"balance":5000,"overdue":5000,"next_due":"${today.minusDays(5)}"},"result":{"exam":"First term","percentage":81,"grade":"A","position":3}},
                "timetable_today":[${day(1)}],"homework_due":[${homework(1, 3, false)}],"homework_due_count":3,"diary":[{"id":1,"date":"$today","subject":"Urdu","body":"Read page 12.","teacher":"Teacher 1"}],"notices":[{"id":1,"title":"Winter vacation","body":"School is closed for a week.","publish_on":"$today"}]}""")
            "attendance" -> json("""{"month":"${today.toString().take(7)}","days":{${(1..today.dayOfMonth).joinToString(",") { """"${today.withDayOfMonth(it)}":{"status":"${if (it % 9 == 4) "absent" else "present"}"}""" }}},"monthTotals":{"present":18,"absent":2,"total":20,"percent":90},"sessionTotals":{"present":140,"absent":6,"leave":4,"total":150,"percent":93.3},"session":"2026-27","today":"$today"}""")
            "homework" -> json("""{"today":"$today","upcoming":[${homework(1, 3, false)}],"past":[${homework(4, 15, true)}]}""")
            "fees" -> json("""{"totals":{"balance":5000,"overdue":5000,"next_due":"${today.minusDays(5)}","last_paid":{"paid_on":"${today.minusDays(40)}","amount":5000}},"invoices":[$invoices],"receipts":[${(1..8).joinToString(",") { """{"group":"RCP-$it","receipt_no":"RCP-$it","paid_on":"${today.minusDays(30L * it)}","amount":5000,"method":"Cash"}""" }}]}""")
            "results" -> json("""{"data":[{"exam_id":1,"exam":"First term","session":"2026-27",${marks(81)}},{"exam_id":2,"exam":"Monthly test","session":"2026-27",${marks(61)}}]}""")
            "timetable" -> json("""{"data":[${(1..6).joinToString(",") { day(it) }}]}""")
            "notifications" -> json("""{"data":[],"unread":0}""")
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
