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
import store.taleemerp.app.ui.admin.StudentScreen
import store.taleemerp.app.ui.admin.StudentsScreen
import store.taleemerp.app.ui.chat.ChatListScreen
import store.taleemerp.app.ui.chat.ChatListUi
import store.taleemerp.app.ui.home.AllTools
import store.taleemerp.app.ui.motion.OpenOver
import store.taleemerp.app.ui.notifications.NotificationsContent
import store.taleemerp.app.ui.parent.AttendanceScreen
import store.taleemerp.app.ui.parent.DiaryScreen
import store.taleemerp.app.ui.parent.FeesScreen
import store.taleemerp.app.ui.parent.HomeworkScreen
import store.taleemerp.app.ui.parent.NoticesScreen
import store.taleemerp.app.ui.parent.ResultsScreen
import store.taleemerp.app.ui.parent.TimetableScreen
import store.taleemerp.app.ui.school.AdminExamsScreen
import store.taleemerp.app.ui.school.CalendarScreen
import store.taleemerp.app.ui.school.CertificatesScreen
import store.taleemerp.app.ui.school.ChildLibraryScreen
import store.taleemerp.app.ui.school.ClassesScreen
import store.taleemerp.app.ui.school.InventoryScreen
import store.taleemerp.app.ui.school.LeaveScreen
import store.taleemerp.app.ui.school.LibraryDeskScreen
import store.taleemerp.app.ui.school.MarksEntryScreen
import store.taleemerp.app.ui.school.MarksUi
import store.taleemerp.app.ui.school.MyClassesScreen
import store.taleemerp.app.ui.school.PeriodRegisterScreen
import store.taleemerp.app.ui.school.PeriodUi
import store.taleemerp.app.ui.school.ReportsScreen
import store.taleemerp.app.ui.school.TeacherMarksScreen
import store.taleemerp.app.ui.teacher.CheckScreen
import store.taleemerp.app.ui.teacher.RegisterPicker
import store.taleemerp.app.ui.teacher.RegisterScreen
import store.taleemerp.app.ui.teacher.SaveState
import store.taleemerp.app.ui.teacher.TeacherDiaryScreen
import store.taleemerp.app.ui.teacher.TeacherHomeworkScreen
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode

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
        "reports" to { ReportsScreen(offline(), {}) {} },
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
