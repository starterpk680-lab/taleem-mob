package store.taleemerp.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.app.ui.admin.AdminNoticesScreen
import store.taleemerp.app.ui.admin.CollectFeeScreen
import store.taleemerp.app.ui.admin.CollectState
import store.taleemerp.app.ui.admin.ExpensesScreen
import store.taleemerp.app.ui.admin.ExpensesState
import store.taleemerp.app.ui.admin.FeeActions
import store.taleemerp.app.ui.admin.FeesBoardScreen
import store.taleemerp.app.ui.admin.ReceiptsScreen
import store.taleemerp.app.ui.admin.ReceiptsState
import store.taleemerp.app.ui.admin.StaffAttendanceScreen
import store.taleemerp.app.ui.admin.StaffDayState
import store.taleemerp.app.ui.admin.StaffScreen
import store.taleemerp.app.ui.admin.StudentsScreen
import store.taleemerp.app.ui.notifications.NotificationsContent
import store.taleemerp.app.ui.parent.DiaryScreen
import store.taleemerp.app.ui.parent.FeesScreen
import store.taleemerp.app.ui.parent.NoticesScreen
import store.taleemerp.app.ui.school.AdminExamsScreen
import store.taleemerp.app.ui.school.CertificatesScreen
import store.taleemerp.app.ui.school.ChildLibraryScreen
import store.taleemerp.app.ui.school.ClassesScreen
import store.taleemerp.app.ui.school.ExamResultsScreen
import store.taleemerp.app.ui.school.InventoryScreen
import store.taleemerp.app.ui.school.LeaveScreen
import store.taleemerp.app.ui.school.LibraryDeskScreen
import store.taleemerp.app.ui.school.MarksEntryScreen
import store.taleemerp.app.ui.school.MarksUi
import store.taleemerp.app.ui.school.ReportScreen
import store.taleemerp.app.ui.school.ReportsScreen
import store.taleemerp.app.ui.school.ResultsState
import store.taleemerp.app.ui.teacher.RegisterPicker
import store.taleemerp.app.ui.teacher.RegisterScreen
import store.taleemerp.app.ui.teacher.SaveState
import store.taleemerp.app.ui.teacher.TeacherDiaryScreen
import store.taleemerp.app.ui.teacher.TeacherHomeworkScreen
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.network.*

/**
 * Every list screen with many rows, on a tall screen so the whole list is in the picture. Used to prove
 * that a change to how lists are drawn does not change how they look (compare the images pixel by pixel).
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h1500dp-xhdpi")
class ListScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun shot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            TaleemTheme(if (dark) ThemeMode.Dark else ThemeMode.Light) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
            }
        }
        compose.assertAmountsWhole(name)
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    private val names = listOf("Ahmed Raza", "Ayesha Siddiqa Chaudhry", "Bilal Khan", "Fatima Noor", "Hamza Ali", "Hira Batool", "Muhammad Abdullah Siddiqui", "Sara Ali")
    private fun name(i: Int) = names[i % names.size]
    private val noFees = object : FeeActions {}
    private val students = (1..14).map { StudentRow(it.toLong(), name(it), "ADM-%04d".format(it), if (it % 4 == 0) null else "Muhammad ${name(it + 1)}", "Class ${it % 5 + 1} A", it) }

    @Composable
    private fun Students(res: Resource<List<StudentRow>>, more: Boolean = false, query: String = "", total: Int = 412) =
        StudentsScreen(res, query, null, listOf(ClassOption(1, "Class 1"), ClassOption(2, "Class 2")), total, more, {}, {}, {}, {}, {}, {})

    @Test fun students() = shot("L01_students_many") { Students(Resource(students.take(10)), more = true) }
    @Test fun studentsDark() = shot("L02_students_dark", dark = true) { Students(Resource(students)) }
    @Test fun studentsLoading() = shot("L03_students_loading") { Students(Resource(loading = true)) }
    @Test fun studentsNone() = shot("L04_students_none") { Students(Resource(emptyList()), query = "zz", total = 0) }
    @Test fun studentsError() = shot("L05_students_error") { Students(Resource(error = "No internet connection.")) }
    @Test fun studentsSaved() = shot("L06_students_saved_copy") { Students(Resource(students.take(5), error = "No internet connection.", savedAt = 0, fromCache = true)) }
    @Test @Config(qualifiers = "w1280dp-h1000dp-land-mdpi") fun studentsTablet() = shot("L07_students_tablet") { Students(Resource(students)) }

    @Test fun staff() = shot("L10_staff") {
        StaffScreen(Resource((1..8).map { StaffRow(it.toLong(), name(it), designation = "Teacher", department = if (it % 2 == 0) "Science" else null, phone = if (it % 3 == 0) null else "0300-11122%02d".format(it), today = listOf("present", "absent", "late", null)[it % 4]) }), {})
    }

    @Test fun staffDay() = shot("L11_staff_attendance") {
        val rows = (1..12).map { StaffDay(it.toLong(), name(it), designation = if (it % 3 == 0) null else "Teacher", isTeacher = it % 2 == 0, status = listOf("present", "absent", "late", "half_day", "leave")[it % 5], checkIn = if (it % 2 == 0) "07:5${it % 10}" else null) }
        StaffAttendanceScreen(StaffDayState(date = "2026-12-12", page = StaffAttendancePage("2026-12-12", "2026-12-12", true, rows, marked = true, canMark = true), rows = rows.associateBy { it.id }, message = "Attendance saved."), {}, { _, _ -> }, {}, {}, {})
    }

    @Test fun feesBoard() = shot("L12_fees_board") {
        FeesBoardScreen(
            Resource(FeesBoard(FeesSummary(48500.0, 1235000.0, 386750.0), (1..6).map { TodayReceipt("RCP-22%02d".format(it), name(it), 2500.0 * it, "Cash") }, (1..4).map { OverdueFamily(it.toLong(), name(it), "ADM-$it", "Class $it B", 5000.0 * it, "2026-10-10", 2, "Imran Khan", "0333-444556$it") })),
            "Al-Noor Public School", {}, listOf("collect" to "Collect", "receipts" to "Receipts"), {}, {},
        )
    }

    private val receipts = (1..13).map { PaymentRow(it.toLong(), "RCP-%06d".format(it), "RCP-%06d".format(it), "2026-12-12", 1250.5 * it, 0.0, "Cash", status = if (it == 3) "reversed" else "valid", reverseReason = if (it == 3) "Wrong student" else null, student = PaymentStudent(it.toLong(), name(it))) }
    private val receiptsPage = ReceiptsState(page = PaymentsPage(WebPage(receipts, 1, 3, 90), PaymentTotals(72000.0, 500.0, 13), ReverseCan(true)), rows = receipts)
    @Test fun receipts() = shot("L13_receipts") { ReceiptsScreen(receiptsPage, noFees) }
    @Test fun receiptsDark() = shot("L14_receipts_dark", dark = true) { ReceiptsScreen(receiptsPage, noFees) }
    @Test fun receiptsOne() = shot("L15_receipts_one_row") { ReceiptsScreen(receiptsPage.copy(page = receiptsPage.page!!.copy(items = WebPage(receipts.take(1))), rows = receipts.take(1)), noFees) }
    @Test fun receiptsNone() = shot("L16_receipts_none") { ReceiptsScreen(ReceiptsState(page = PaymentsPage()), noFees) }

    @Test fun expenses() = shot("L17_expenses") {
        val rows = (1..9).map { ExpenseRow(it.toLong(), "2026-12-%02d".format(it), 900.0 * it, listOf("Stationery", "Electricity", "Transport")[it % 3], "Shop $it", "Cash", description = if (it % 2 == 0) "Bill for the month" else null, status = listOf("approved", "pending", "rejected")[it % 3], by = "Sana Riaz") }
        ExpensesScreen(ExpensesState(page = ExpensesPage(WebPage(rows, 1, 2, 40), ExpenseTotals(15000.0, 8200.0), listOf(CategoryTotal("Transport", 9000.0), CategoryTotal("Stationery", 6000.0)), can = ExpenseCan(create = true, approve = true)), rows = rows), noFees)
    }

    @Test fun findStudent() = shot("L18_find_student") {
        CollectFeeScreen(CollectState(query = "ra", results = (1..7).map { FeeSearchStudent(it.toLong(), name(it), "ADM-$it", "Muhammad Raza", "Class $it A", if (it % 2 == 0) 0.0 else 3000.0) }), noFees, {}, {})
    }
    @Test fun receivedToday() = shot("L19_received_today") {
        CollectFeeScreen(CollectState(home = CollectPage(recent = (1..7).map { RecentReceipt("RCP-$it", "RCP-$it", name(it), 1500.0 * it, if (it == 2) "reversed" else "valid", "2026-12-10T08:00:00+00:00") })), noFees, {}, {})
    }

    @Test fun adminNotices() = shot("L20_admin_notices") {
        AdminNoticesScreen(Resource(NoticesBoard((1..5).map { AdminNotice(it.toLong(), "Notice number $it", "The school will stay closed. Please collect the books before the holidays.", "everyone", "Everyone", if (it == 2) listOf("Class 5", "Class 6") else emptyList(), it == 1, "2026-12-0$it", state = if (it == 4) "expired" else "live", author = "Ayesha Khan") }, today = "2026-12-10", can = NoticeCan(create = true, delete = true))), store.taleemerp.core.designsystem.Told("Notice posted."), {}, {}, {}, {})
    }
    @Test fun parentNotices() = shot("L21_parent_notices") {
        NoticesScreen(Resource((1..7).map { NoticeItem(it.toLong(), "Notice number $it", if (it == 3) null else "The school will remain closed from 22 December to 31 December.", "2026-12-0$it", it == 1, if (it == 2) Attachment("dates.pdf", "https://x/dates.pdf") else null) }), {}, {})
    }
    @Test fun parentDiary() = shot("L22_parent_diary") {
        DiaryScreen(Resource((1..8).map { DiaryItem(it.toLong(), "2026-12-0${9 - it / 3}", "Mathematics", if (it % 2 == 0) "Fractions" else null, "Exercise $it done in class. Revise at home.", "Imran Qureshi") }), true, {}, {}, {}, { Text("Header") })
    }
    @Test fun parentFees() = shot("L23_parent_fees") {
        FeesScreen(Resource(FeesPage(FeeTotals(3750.0, 3750.0, "2026-12-10", LastPaid("2026-11-08", 3750.0)), (1..6).map { Invoice(it.toLong(), "INV-$it", "Monthly fee $it", "2026-0$it", "2026-0$it-10", 3750.0, 0.0, 3750.0, listOf("paid", "overdue", "partial", "unpaid")[it % 4]) }, (1..6).map { Receipt("RCP-$it", "RCP-$it", "2026-0$it-08", 3750.0, "JazzCash") })), {}, {})
    }
    @Test fun notifications() = shot("L24_notifications") {
        NotificationsContent(Resource((1..12).map { NotificationItem(it.toLong(), listOf("homework", "diary", "notice", "fees")[it % 4], "Notification $it", if (it % 3 == 0) null else "Question 6 is wrong. Please redo it.", read = it > 4, createdAt = "2026-12-01T09:55:00+00:00") }), true, null, {}, {}, {}, {})
    }

    @Test fun libraryDesk() = shot("L30_library_desk") {
        LibraryDeskScreen(Resource(LibraryPage(LaravelPage((1..5).map { LibraryBookRow(it.toLong(), "Book title $it", "Author $it", "A-$it", 5, 2, if (it == 3) 0 else 3) }), (1..4).map { LibraryIssueRow(it.toLong(), "Borrowed book $it", name(it), "student", "2026-12-01", "2026-12-1$it", it == 2, if (it == 2) 20.0 else 0.0) }, LibraryStats(120, 300, 4, 1), LibraryCan(true))), "", null, {}, {}, {}, {})
    }
    @Test fun childLibrary() = shot("L31_child_library") {
        ChildLibraryScreen(Resource(ChildLibrary(data = (1..6).map { ChildBook(it.toLong(), "Book title $it", if (it % 2 == 0) "Author $it" else null, "2026-12-01", "2026-12-1$it", if (it > 3) "2026-12-0$it" else null, it == 2, if (it == 2) 20.0 else 0.0) })), {}, {})
    }
    @Test fun certificates() = shot("L32_certificates") { CertificatesScreen(Resource(CertificatesPage(LaravelPage((1..9).map { CertificateRow(it.toLong(), "C-$it", "Character certificate", name(it), "2026-12-0$it") }))), {}) }
    @Test fun inventory() = shot("L33_inventory") { InventoryScreen(Resource(InventoryPage((1..12).map { InventoryRow(it.toLong(), "Item $it", if (it % 4 == 0) null else "Category ${it % 3}", "pcs", if (it % 2 == 0) "Store room" else null, 5.0, it * 1.5, it == 2) }, 1)), {}) }
    @Test fun classes() = shot("L34_classes") { ClassesScreen(Resource(ClassesPage((1..8).map { c -> ClassRow(c.toLong(), "Class $c", sections = listOf(SectionRow(c * 10L, "A", "$c", 40, name(c)), SectionRow(c * 10L + 1, "B"))) })), {}) }
    @Test fun adminExams() = shot("L35_admin_exams") { AdminExamsScreen(Resource(AdminExamsPage((1..7).map { AdminExamRow(it.toLong(), "Exam $it", "Monthly test", "2026-12-0$it", "2026-12-0$it", if (it % 2 == 0) "2026-12-09" else null, 5, 40, 200) })), {}, {}) }
    @Test fun reports() = shot("L36_reports") { ReportsScreen(Resource(ReportsIndex((1..3).map { g -> ReportGroup("g$g", "Group $g", (1..3).map { ReportLink("g$g-$it", "Report $it", if (it == 2) null else "What this report shows, in one line.") }) })), {}, {}) }
    @Test fun report() = shot("L37_report_long") {
        val cols = listOf(ReportColumn("name", "Student"), ReportColumn("date", "Due since", "date"), ReportColumn("amount", "Balance", "money"), ReportColumn("percent", "Paid", "percent"))
        val rows = (1..20).map { buildJsonObject { put("name", JsonPrimitive(name(it))); put("date", JsonPrimitive("2026-11-%02d".format(it))); put("amount", JsonPrimitive(1250 * it)); put("percent", JsonPrimitive(it * 2.5)) } }
        ReportScreen(Resource(ReportPage(ReportMeta("defaulters", "Defaulters", "Students with unpaid fees."), ReportResult(cols, rows, buildJsonObject { put("name", JsonPrimitive("Total")); put("amount", JsonPrimitive(262500)) }, "Fees past the due date only."))), {}, {})
    }
    @Test fun examResults() = shot("L38_exam_results") {
        val rows = (1..14).map { ResultRow(it.toLong(), it.toLong(), name(it), "ADM-$it", it, "A", 190.0 - it * 8, 200.0, 95.0 - it * 4, "A", listOf("pass", "fail", "incomplete")[it % 3], if (it % 3 == 1) 2 else 0, it) }
        ExamResultsScreen(ResultsState(examId = 1, page = ExamResultsPage(ResultExam(1, "Mid-term 2026", true), listOf(IdName(1, "Class 3")), 1, rows, ResultSummary(14, 9, 5, 0, 61.0, 91.0), ResultCan(calculate = true, publish = true))), {}, {}, {}, {}, {})
    }
    @Test fun marks() = shot("L39_marks_entry") {
        val sheet = MarksSheet(MarksExam(1, "First term"), MarksPaper(3, "Class 5", "English", 50.0, 20.0, "2026-12-02"), (1..8).map { MarksStudent(it.toLong(), name(it), it, "A", if (it % 3 == 0) null else 30.0 + it, it % 5 == 0) })
        MarksEntryScreen(Resource(sheet), MarksUi(1, 3), null, {}, {}, { _, _ -> }, { _, _ -> }, {})
    }
    @Test fun leaveApprover() = shot("L40_leave_approver") {
        LeaveScreen(Resource(LeavePage((1..6).map { LeaveItem(it.toLong(), LeaveEmployee(it.toLong(), name(it)), "Casual leave", "2026-12-1$it", "2026-12-1$it", 1.0, reason = "Family work", status = if (it < 3) "pending" else "approved", decidedBy = "Ayesha Khan") }, 2, can = LeaveCan(approve = true))), store.taleemerp.core.designsystem.Told("Leave approved."), {}, {}, { _, _, _ -> }, {})
    }

    private val roster = RegisterSheet("2026-12-10", section = IdLabel(1, "Class 5 A"), students = (1..14).map { RosterStudent(it.toLong(), name(it), it, if (it % 3 == 0) null else "Muhammad Raza") })
    private val taken = (1L..10L).associateWith { listOf("present", "present", "absent", "late", "leave")[(it % 5).toInt()] }
    @Test fun register() = shot("L41_register") { RegisterScreen(Resource(roster), taken, "", SaveState(), null, true, {}, {}, { _, _ -> }, {}, {}, {}) }
    @Test fun registerReason() = shot("L42_register_reason") { RegisterScreen(Resource(roster.copy(students = roster.students.take(6), needsReason = true, sheet = SheetCounts(4, 1, 1, 0, locked = true))), taken, "Came late", SaveState(), store.taleemerp.core.designsystem.Told("Attendance saved."), false, {}, {}, { _, _ -> }, {}, {}, {}) }
    @Test fun registerPicker() = shot("L43_register_picker") {
        RegisterPicker(Resource(TeacherHome("2026-12-10", registers = (1..4).map { Register(it.toLong(), "Class $it A", 30 + it, if (it == 2) SheetCounts(28, 2) else null) }, can = TeacherCan(attendance = true))), {}, {})
    }
    @Test fun teacherHomework() = shot("L44_teacher_homework") {
        TeacherHomeworkScreen(Resource((1..8).map { TeacherHomework(it.toLong(), "Exercise $it, questions 1 to 10", null, 1, className = "Class 5", section = "A", subject = "Maths", dueOn = "2026-12-1$it", submissionType = if (it % 2 == 0) "any" else "none", done = it, waiting = it % 3, handedIn = it) }), true, null, {}, {}, {})
    }
    @Test fun teacherDiary() = shot("L45_teacher_diary") {
        TeacherDiaryScreen(Resource((1..5).map { TeacherDiary(it.toLong(), 1, className = "Class 5", section = "A", subject = "Maths", date = "2026-12-0$it", title = if (it % 2 == 0) "Fractions" else null, body = "Exercise 3.$it done in class. Revise page 3$it at home.", status = listOf("published", "draft", "scheduled")[it % 3], author = "Imran Qureshi", canManage = it % 2 == 1) }), true, true, store.taleemerp.core.designsystem.Told("Saved."), {}, {}, {}, {}, {}, {})
    }
}
