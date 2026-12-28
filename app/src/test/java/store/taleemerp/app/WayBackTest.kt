package store.taleemerp.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.app.navigation.NavItem
import store.taleemerp.app.ui.admin.AdminNoticesScreen
import store.taleemerp.app.ui.admin.AdmissionScreen
import store.taleemerp.app.ui.admin.AdmissionState
import store.taleemerp.app.ui.admin.CollectFeeScreen
import store.taleemerp.app.ui.admin.CollectState
import store.taleemerp.app.ui.admin.ExpensesScreen
import store.taleemerp.app.ui.admin.ExpensesState
import store.taleemerp.app.ui.admin.FeeActions
import store.taleemerp.app.ui.admin.FeesBoardScreen
import store.taleemerp.app.ui.admin.NoticeEditor
import store.taleemerp.app.ui.admin.NoticeForm
import store.taleemerp.app.ui.admin.ReceiptsScreen
import store.taleemerp.app.ui.admin.ReceiptsState
import store.taleemerp.app.ui.admin.StaffAttendanceScreen
import store.taleemerp.app.ui.admin.StaffDayState
import store.taleemerp.app.ui.admin.StaffScreen
import store.taleemerp.app.ui.admin.StudentScreen
import store.taleemerp.app.ui.admin.StudentsScreen
import store.taleemerp.app.ui.chat.ChatListScreen
import store.taleemerp.app.ui.chat.ChatListUi
import store.taleemerp.app.ui.chat.ConversationScreen
import store.taleemerp.app.ui.chat.ConversationUi
import store.taleemerp.app.ui.home.AllTools
import store.taleemerp.app.ui.home.HomeUi
import store.taleemerp.app.ui.home.OnWebsite
import store.taleemerp.app.ui.motion.OpenOver
import store.taleemerp.app.ui.notifications.NotificationsContent
import store.taleemerp.app.ui.parent.AttendanceScreen
import store.taleemerp.app.ui.parent.DiaryScreen
import store.taleemerp.app.ui.parent.FeesScreen
import store.taleemerp.app.ui.parent.HomeworkScreen
import store.taleemerp.app.ui.parent.NoticesScreen
import store.taleemerp.app.ui.parent.ResultsScreen
import store.taleemerp.app.ui.parent.TimetableScreen
import store.taleemerp.app.ui.password.ChangePasswordForm
import store.taleemerp.app.ui.password.PasswordState
import store.taleemerp.app.ui.profile.ProfileActions
import store.taleemerp.app.ui.profile.ProfileContent
import store.taleemerp.app.ui.school.AdminExamsScreen
import store.taleemerp.app.ui.school.CalendarScreen
import store.taleemerp.app.ui.school.CertificatesScreen
import store.taleemerp.app.ui.school.ChildLibraryScreen
import store.taleemerp.app.ui.school.ClassesScreen
import store.taleemerp.app.ui.school.ExamResultsScreen
import store.taleemerp.app.ui.school.InventoryScreen
import store.taleemerp.app.ui.school.IssueForm
import store.taleemerp.app.ui.school.IssueUi
import store.taleemerp.app.ui.school.LeaveForm
import store.taleemerp.app.ui.school.LeaveFormPage
import store.taleemerp.app.ui.school.LeaveScreen
import store.taleemerp.app.ui.school.LibraryDeskScreen
import store.taleemerp.app.ui.school.MarksEntryScreen
import store.taleemerp.app.ui.school.MarksUi
import store.taleemerp.app.ui.school.MyClassesScreen
import store.taleemerp.app.ui.school.PeriodRegisterScreen
import store.taleemerp.app.ui.school.PeriodUi
import store.taleemerp.app.ui.school.ReportScreen
import store.taleemerp.app.ui.school.ReportsScreen
import store.taleemerp.app.ui.school.ResultsState
import store.taleemerp.app.ui.school.TeacherMarksScreen
import store.taleemerp.app.ui.teacher.CheckScreen
import store.taleemerp.app.ui.teacher.RegisterPicker
import store.taleemerp.app.ui.teacher.RegisterScreen
import store.taleemerp.app.ui.teacher.SaveState
import store.taleemerp.app.ui.teacher.TeacherDiaryScreen
import store.taleemerp.app.ui.teacher.TeacherHomeworkScreen
import store.taleemerp.core.data.NoticeDraft
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.LocalGoBack
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.network.LibraryBookRow

/**
 * The tab bar leaves while a screen lies over the tabs. So each of these screens must show one button
 * to go back, also while it has nothing to show because there is no internet.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class WayBackTest {
    @get:Rule
    val compose = createComposeRule()

    private val noFees = object : FeeActions {}
    private fun <T> offline() = Resource<T>(error = "No internet connection.")

    private val screens: List<Pair<String, @Composable () -> Unit>> = listOf(
        "all tools" to { AllTools(emptyList(), emptyMap(), "Ayesha Khan", "Owner", "Al-Noor") {} },
        "notices" to { AdminNoticesScreen(offline(), null, {}, {}, {}, {}) },
        "a student" to { StudentScreen(offline(), "Al-Noor", {}) },
        "re-admit" to { store.taleemerp.app.ui.admin.ReadmitForm(store.taleemerp.app.ui.admin.ReadmitState(1, store.taleemerp.app.ui.admin.ReadmitInfo(), draft = store.taleemerp.app.ui.admin.ReadmitDraft(date = "2026-12-28")), "Ali", null, {}, {}, {}) },
        "subjects" to { store.taleemerp.app.ui.office.SubjectsScreen(offline(), {}, {}, {}) },
        "a subject" to { store.taleemerp.app.ui.office.SubjectFormPage(store.taleemerp.app.ui.office.SubjectForm(), null, {}, {}, {}) },
        "timetable" to { store.taleemerp.app.ui.office.OfficeTimetableScreen(offline(), {}, {}, {}, {}) },
        "invoices" to { store.taleemerp.app.ui.office.InvoicesScreen(store.taleemerp.app.ui.office.InvoicesState(error = "No internet connection."), {}, {}, {}, {}, {}) },
        "an invoice" to { store.taleemerp.app.ui.office.InvoiceScreen(store.taleemerp.app.ui.office.InvoiceRow(1, "INV-1"), offline(), {}, null) },
        "generate fees" to { store.taleemerp.app.ui.office.GenerateFeesScreen(store.taleemerp.app.ui.office.GenerateState(error = "No internet connection."), {}, {}, {}, {}, {}) },
        "send sms" to { store.taleemerp.app.ui.office.SendSmsScreen(store.taleemerp.app.ui.office.SmsState(error = "No internet connection."), {}, {}, {}, {}, {}, {}, {}) },
        "password requests" to { store.taleemerp.app.ui.office.PasswordRequestsScreen(store.taleemerp.app.ui.office.PasswordsState(error = "No internet connection."), {}, {}, {}, {}) },
        "students" to { StudentsScreen(offline(), "", null, emptyList(), 0, false, {}, {}, {}, {}, {}) },
        "staff" to { StaffScreen(offline()) {} },
        "fees" to { FeesBoardScreen(offline(), "Al-Noor", {}) },
        "collect fee" to { CollectFeeScreen(CollectState(), noFees, {}, {}) },
        "a payment" to { CollectFeeScreen(CollectState(studentId = 1, direct = true, loadError = "No internet connection."), noFees, {}, {}) },
        "receipts" to { ReceiptsScreen(ReceiptsState(error = "No internet connection."), noFees) },
        "expenses" to { ExpensesScreen(ExpensesState(error = "No internet connection."), noFees) },
        "staff attendance" to { StaffAttendanceScreen(StaffDayState(error = "No internet connection."), {}, { _, _ -> }, {}, {}, {}) },
        "chats" to { ChatListScreen(ChatListUi(error = "No internet connection."), "staff", {}, {}, {}, {}, {}) },
        "notifications" to { NotificationsContent(offline(), false, null, {}, {}, {}, {}) },
        "exams" to { AdminExamsScreen(offline(), {}) },
        "calendar" to { CalendarScreen(offline(), "2026-12", {}, {}) },
        "certificates" to { CertificatesScreen(offline()) {} },
        "child's library" to { ChildLibraryScreen(offline(), {}) {} },
        "classes" to { ClassesScreen(offline()) {} },
        "inventory" to { InventoryScreen(offline()) {} },
        "leave" to { LeaveScreen(offline(), null, {}, {}, { _, _, _ -> }, {}) },
        "library" to { LibraryDeskScreen(offline(), "", null, {}, {}, {}, {}) },
        "reports" to { ReportsScreen(offline(), {}, {}) },
        "marks" to { TeacherMarksScreen(offline(), null, {}) { _, _ -> } },
        "registers" to { RegisterPicker(offline(), {}) {} },
        "the only register" to { RegisterScreen(offline(), emptyMap(), "", SaveState(), null, false, {}, {}, { _, _ -> }, {}, {}, {}) },
        "diary" to { TeacherDiaryScreen(offline(), false, true, null, {}, {}, {}, {}, {}, {}) },
        "homework" to { TeacherHomeworkScreen(offline(), true, null, {}, {}) {} },
        "one homework" to { CheckScreen(offline(), emptyMap(), SaveState(), null, true, {}, { _, _ -> }, {}, {}, {}, {}, {}) },
        "marks of a paper" to { MarksEntryScreen(offline(), MarksUi(1, 3), null, {}, { _, _ -> }, { _, _ -> }, {}) },
        "a lesson's attendance" to { PeriodRegisterScreen(offline(), PeriodUi(1, 2, "2026-12-24"), {}, { _, _ -> }, {}, {}) },
        "my classes" to { MyClassesScreen(offline(), null, {}, { _, _ -> }) },
        "child's attendance" to { AttendanceScreen(offline(), "2026-11", {}, {}, {}) },
        "child's results" to { ResultsScreen(offline(), {}, {}, {}) },
        "child's fees" to { FeesScreen(offline(), {}, {}) },
        "child's homework" to { HomeworkScreen(offline(), {}, {}, {}) },
        "child's timetable" to { TimetableScreen(offline(), {}, {}) },
        "child's diary" to { DiaryScreen(offline(), false, {}, {}, {}, {}) },
        "a new notice" to { NoticeForm(NoticeEditor(NoticeDraft(publishOn = "2026-12-24")), null, {}, {}) },
        "admission" to { AdmissionScreen(AdmissionState(form = offline()), {}, {}, {}, { null }, {}, {}, {}, {}, {}, {}, {}) },
        "a chat" to { ConversationScreen(ConversationUi(1, error = "No internet connection.", loading = false), {}, {}, {}) },
        "a leave application" to { LeaveFormPage(LeaveForm(from = "2026-12-24", to = "2026-12-24"), null, {}, {}) },
        "a book to give out" to { IssueForm(IssueUi(LibraryBookRow(1, "Atlas"), due = "2027-01-07"), {}, {}, {}, {}) },
        "an exam's results" to { ExamResultsScreen(ResultsState(1, error = "No internet connection."), {}, {}, {}, {}) },
        "a report" to { ReportScreen(offline(), {}) },
        "a website page" to { OnWebsite(NavItem("web:payroll", "Payroll", 1, "payroll")) {} },
        "profile" to { ProfileContent(null, HomeUi(), ThemeMode.System, emptyList(), null, null, object : ProfileActions {}) },
        "password" to { ChangePasswordForm(PasswordState(), false, { _, _, _ -> }, {}, LocalGoBack.current) },
        "family notices" to { NoticesScreen(offline(), {}, {}) },
    )

    @Test
    fun every_screen_over_the_tabs_can_be_left_with_a_button() {
        var at by mutableIntStateOf(0)
        var back = 0
        compose.setContent {
            TaleemTheme(ThemeMode.Light) {
                Surface { OpenOver(screens[at], { back++ }, Modifier.fillMaxSize(), under = { Text("Tab") }) { (_, screen) -> screen() } }
            }
        }
        screens.forEachIndexed { i, (name, _) ->
            at = i
            compose.waitForIdle()
            assertEquals("$name: buttons to go back", 1, compose.onAllNodesWithContentDescription("Back").fetchSemanticsNodes().size)
            compose.onNodeWithContentDescription("Back").performClick()
            assertEquals(name, i + 1, back)
        }
    }
}
