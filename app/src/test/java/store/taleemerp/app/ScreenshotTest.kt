package store.taleemerp.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.app.navigation.RoleNav
import store.taleemerp.app.ui.home.AllTools
import store.taleemerp.app.ui.home.OnWebsite
import store.taleemerp.app.ui.home.ShellFrame
import store.taleemerp.app.ui.login.LoginContent
import store.taleemerp.app.ui.login.LoginState
import store.taleemerp.app.ui.notifications.NotificationsContent
import store.taleemerp.app.ui.notifications.PushProblem
import store.taleemerp.app.ui.parent.AttendanceScreen
import store.taleemerp.app.ui.parent.ChildSwitcher
import store.taleemerp.app.ui.parent.DiaryScreen
import store.taleemerp.app.ui.parent.FeesScreen
import store.taleemerp.app.ui.parent.HandInSheet
import store.taleemerp.app.ui.parent.HandInUi
import store.taleemerp.app.ui.parent.HomeworkScreen
import store.taleemerp.app.ui.parent.ParentHome
import store.taleemerp.app.ui.parent.ResultsScreen
import store.taleemerp.app.ui.parent.TimetableScreen
import store.taleemerp.core.data.DraftFile
import store.taleemerp.core.data.Resource
import store.taleemerp.core.data.SubmissionDraft
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.AttendanceMonth
import store.taleemerp.core.network.Child
import store.taleemerp.core.network.ChildSummaryBlock
import store.taleemerp.core.network.DayMark
import store.taleemerp.core.network.DiaryItem
import store.taleemerp.core.network.ExamResult
import store.taleemerp.core.network.FeeTotals
import store.taleemerp.core.network.FeesPage
import store.taleemerp.core.network.HomeworkItem
import store.taleemerp.core.network.HomeworkPage
import store.taleemerp.core.network.Invoice
import store.taleemerp.core.network.InvoiceLine
import store.taleemerp.core.network.LastPaid
import store.taleemerp.core.network.LatestResult
import store.taleemerp.core.network.Me
import store.taleemerp.core.network.MeSchool
import store.taleemerp.core.network.MeUser
import store.taleemerp.core.network.Modules
import store.taleemerp.core.network.NoticeItem
import store.taleemerp.core.network.NotificationItem
import store.taleemerp.core.network.Period
import store.taleemerp.core.network.PortalSummary
import store.taleemerp.core.network.Receipt
import store.taleemerp.core.network.School
import store.taleemerp.core.network.SubjectMark
import store.taleemerp.core.network.Submission
import store.taleemerp.core.network.Subscription
import store.taleemerp.core.network.SummaryChild
import store.taleemerp.core.network.Totals

/**
 * Renders the main screens on different screen sizes and in dark mode, so the
 * layout can be checked without a phone. Images go to app/screenshots/.
 * Sizes: small phone 360x640, tall phone 411x891, tablet landscape 1280x800.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val schools = listOf(
        School("al-noor", "Al-Noor Public School", "school", "Lahore"),
        School("iqra-academy", "Iqra Academy of Sciences", "academy", "Faisalabad"),
        School("noor-girls", "Noor Girls High School & College, Model Town Campus", "school", "Lahore"),
    )

    private val parent = Me(
        user = MeUser(1, "Muhammad Raza", "parent", roleLabel = "Parent", phone = "+923001112233"),
        school = MeSchool("al-noor", "Al-Noor Public School", modules = listOf("fees", "exams", "homework", "portal", "communication")),
        permissions = listOf("portal.access"),
        children = listOf(Child(11, "Ahmed Raza", "AN-0012", "Class 5 - A"), Child(12, "Sara Raza", "AN-0031", "Class 2 - B")),
    )

    private val owner = Me(
        user = MeUser(2, "Ayesha Khan", "staff", isOwner = true, roleLabel = "Owner / Admin"),
        school = MeSchool("al-noor", "Al-Noor Public School", modules = listOf("fees", "exams", "homework", "portal", "communication", "payroll")),
        subscription = Subscription(status = "trial", expiring = true, daysLeft = 5),
    )

    /** [fontScale] = the phone's text-size setting (2.0 = largest), to prove nothing is squeezed or cut. */
    private fun shot(name: String, dark: Boolean = false, fontScale: Float = 1f, content: @Composable () -> Unit) {
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, fontScale)) {
                TaleemTheme(if (dark) ThemeMode.Dark else ThemeMode.Light) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() }
                }
            }
        }
        compose.assertAmountsWhole(name)
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    private val today = store.taleemerp.core.util.Formats.today()
    private val diary = listOf(
        DiaryItem(1, today, "Mathematics", "Fractions", "Exercise 3.1 done in class. Revise page 34 at home.", "Imran Qureshi"),
        DiaryItem(2, today, "English", null, "Reading: The Lion and the Mouse. Learn new words on page 12.", "Hina Shah"),
        DiaryItem(3, "2026-12-09", "Urdu", null, "Imla practice. Write 10 words three times.", "Sana Malik"),
    )
    private val summary = PortalSummary(
        child = SummaryChild(11, "Ahmed Raza", "AN-0012", "Class 5 – A"),
        modules = Modules(fees = true, exams = true, homework = true, notices = true),
        today = today,
        summary = ChildSummaryBlock(Totals(present = 6, absent = 1, leave = 1, total = 8, percent = 75.0, today = "present"), FeeTotals(3750.0, 0.0, "2027-01-10", LastPaid("2026-11-08", 3750.0)), LatestResult("First term exam", 80.6, "A", "pass", 2)),
        timetableToday = listOf(Period(4, 1, "Period 1", "08:00–08:40", "Islamiyat", "Sana Malik"), Period(4, 2, "Period 2", "08:40–09:20", "English", "Hina Shah"), Period(4, 3, "Period 3", "09:20–10:00", "Mathematics", "Imran Qureshi")),
        homeworkDue = listOf(HomeworkItem(5, "Exercise 4.2, questions 1–10", "Show all working.", "Mathematics", today, today)),
        homeworkDueCount = 1,
        diary = diary.take(2),
        notices = listOf(NoticeItem(1, "Winter vacation", "The school will remain closed from 22 December to 31 December.", today, true)),
    )
    private val attendance = AttendanceMonth(
        month = "2026-12",
        days = mapOf("2026-12-01" to DayMark("present"), "2026-12-02" to DayMark("present"), "2026-12-03" to DayMark("absent"), "2026-12-04" to DayMark("present"), "2026-12-05" to DayMark("late"), "2026-12-07" to DayMark("present"), "2026-12-08" to DayMark("leave"), "2026-12-09" to DayMark("present")),
        monthTotals = Totals(present = 5, absent = 1, late = 1, leave = 1, total = 8, percent = 75.0),
        sessionTotals = Totals(present = 140, absent = 6, late = 3, leave = 4, total = 153, percent = 93.5),
        session = "2026-27",
        today = "2026-12-10",
    )
    private val result = ExamResult(1, "First term exam", "2026-27", "2026-10-31", 403.0, 500.0, 80.6, "A", "pass", 2, 2, null, listOf(
        SubjectMark("English", 100.0, 87.0, grade = "A", pass = true), SubjectMark("Mathematics", 100.0, 87.0, grade = "A", pass = true),
        SubjectMark("Urdu", 100.0, 74.0, grade = "B", pass = true), SubjectMark("General Science", 100.0, 31.0, grade = "F", pass = false), SubjectMark("Islamiyat", 100.0, null, absent = true),
    ))
    private val fees = FeesPage(
        FeeTotals(3750.0, 3750.0, "2026-12-10", LastPaid("2026-11-08", 3750.0)),
        listOf(Invoice(17, "INV-000017", "Monthly fee · December 2026", "2026-12", "2026-12-10", 3750.0, 0.0, 3750.0, "overdue", listOf(InvoiceLine("Tuition fee", 3750.0))), Invoice(1, "INV-000001", "Monthly fee · November 2026", "2026-11", "2026-11-10", 3750.0, 3750.0, 0.0, "paid")),
        listOf(Receipt("RCP-1", "RCP-000001", "2026-11-08", 3750.0, "JazzCash")),
    )
    private val kids = listOf(Child(11, "Ahmed Raza", "AN-0012", "Class 5 – A"), Child(12, "Sara Raza", "AN-0031", "Class 2 – B"))
    private val header: @Composable () -> Unit = { ChildSwitcher(kids, 11) {} }
    private val darkHeader: @Composable () -> Unit = { ChildSwitcher(kids, 11, onDark = true) {} }

    /** 9:30 in the morning: the second lesson runs. */
    private val halfPastNine = 9 * 60 + 30


    /** Who is signed in, as the app frame provides it (role, name, unread bell dot). */
    @Composable
    private fun signedIn(role: String, name: String, body: @Composable () -> Unit) = androidx.compose.runtime.CompositionLocalProvider(
        store.taleemerp.app.ui.home.LocalUserRole provides role,
        store.taleemerp.app.ui.home.LocalUserName provides name,
        store.taleemerp.app.ui.home.LocalUnreadNotifications provides 2,
    ) { body() }

    @Composable
    private fun parentFrame(selected: String, body: @Composable () -> Unit) {
        val items = RoleNav.items("parent", false, parent.permissions, parent.school.modules)
        ShellFrame(items, selected, {}, schoolName = parent.school.name, schoolLogo = null, badges = mapOf("notifications" to 2), userName = "Raza Ahmed", userRole = "Parent") { _, _ -> signedIn("Parent", "Raza Ahmed", body) }
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun login_withError_tallPhone() = shot("02_login_error_tall_phone") {
        LoginContent(LoginState(login = "0300-1112233", loginError = "These credentials do not match our records."), schools[0], {}, {}, {}, {})
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun parentHome_tallPhone() = shot("03_parent_home_tall_phone") { parentFrame("home") { ParentHome(Resource(summary), {}, {}, {}, darkHeader, halfPastNine) } }

    @Test @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun parentHome_dark() = shot("04_parent_home_dark", dark = true) { parentFrame("home") { ParentHome(Resource(summary), {}, {}, {}, darkHeader, halfPastNine) } }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun attendance_smallPhone() = shot("09_attendance_calendar") { parentFrame("attendance") { AttendanceScreen(Resource(attendance), "2026-12", {}, {}, darkHeader) } }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun results_tallPhone() = shot("10_results") { parentFrame("results") { ResultsScreen(Resource(listOf(result, result.copy(examId = 2, exam = "Monthly test, September", date = "2026-09-28", percentage = 74.0))), {}, darkHeader, {}) } }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun fees_tallPhone() = shot("11_fees") { parentFrame("fees") { FeesScreen(Resource(fees), {}, darkHeader, "Ahmed Raza") } }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun diary_offlineSaved() = shot("12_diary_offline") { parentFrame("diary") { DiaryScreen(Resource(diary, error = "No internet connection.", savedAt = System.currentTimeMillis() - 3_600_000, fromCache = true), true, {}, {}, {}, header) } }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun parentHome_tablet() = shot("13_parent_home_tablet") { parentFrame("home") { ParentHome(Resource(summary), {}, {}, {}, darkHeader, halfPastNine) } }

    @Test @Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
    fun login_landscapePhone() = shot("07_login_landscape") {
        LoginContent(LoginState(), schools[2], {}, {}, {}, {})
    }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun onWebsite() = shot("08_on_website") {
        OnWebsite(RoleNav.items("staff", true, emptyList(), listOf("payroll")).first { it.key == "web:payroll" }) {}
    }

    private val menuModules = listOf("fees", "exams", "homework", "communication", "payroll", "attendance", "events", "library", "certificates", "inventory")

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun more_owner() = shot("70_more_owner") {
        val items = RoleNav.items("staff", true, emptyList(), menuModules)
        AllTools(items.filter { it.key != "home" }, emptyMap(), "Ayesha Khan", "Owner", "Sunrise School") {}
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun more_teacher() = shot("71_more_teacher") {
        val perms = listOf("attendance.mark", "homework.create", "marks.enter", "students.view", "diary.create", "timetable.view", "leave.apply", "events.view", "library.view", "notices.view")
        val items = RoleNav.items("staff", false, perms, menuModules)
        AllTools(items.filter { it.key != "home" }, emptyMap(), "Bilal Ahmed", "Teacher", "Sunrise School") {}
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun more_accountant() = shot("72_more_accountant") {
        val items = RoleNav.items("staff", false, listOf("fees.view", "fees.collect", "fees.generate", "expenses.view", "income.view", "cashbook.view", "fees.reports"), menuModules)
        AllTools(items.filter { it.key != "home" }, emptyMap(), "Sana Riaz", "Accountant", "Sunrise School") {}
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun login_anySchool() = shot("73_login_any_school") {
        LoginContent(LoginState(), null, {}, {}, {}, {})
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun login_chooseSchool() = shot("74_login_choose_school") {
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier) {
            store.taleemerp.app.ui.login.ChooseSchoolList(listOf(
                store.taleemerp.core.network.SchoolChoice("sunrise", "Sunrise School", null, "Lahore", "Parent"),
                store.taleemerp.core.network.SchoolChoice("city-academy", "City Academy", null, "Karachi", "Teacher"),
            )) {}
        }
    }

    /* Phase 3: homework hand-in */

    private val handInItems = HomeworkPage(
        today = today,
        upcoming = listOf(
            HomeworkItem(21, "Write 5 sentences about your school", "Use full sentences. Neat handwriting.", "English", today, today, submissionType = "any"),
            HomeworkItem(22, "Exercise 4.2, questions 1–10", null, "Mathematics", today, today, submissionType = "photo",
                submission = Submission(7, "returned", null, listOf(Attachment("page1.jpg", "https://x/1", "image/jpeg")), 1, feedback = "Question 6 is wrong. Please redo it and send again.")),
            HomeworkItem(23, "Learn the poem on page 12", null, "Urdu", today, today, submissionType = "text",
                submission = Submission(8, "submitted", "Done, I can say it by heart.")),
        ),
        past = listOf(
            HomeworkItem(24, "Map of Pakistan: provinces", null, "Social Studies", today, today, submissionType = "document",
                submission = Submission(9, "completed", null, listOf(Attachment("map.pdf", "https://x/2", "application/pdf")), 2, feedback = "Well done!")),
        ),
    )

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun homework_handInStatuses() = shot("14_homework_hand_in") {
        parentFrame("homework") { HomeworkScreen(Resource(handInItems), {}, {}, header, pending = setOf(21L), onHandIn = {}) }
    }

    @Composable
    private fun sheet(ui: HandInUi) = HandInSheet(ui, {}, {}, {}, {}, {}, {}, {})

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun handInSheet_sending() = shot("15_hand_in_sending") {
        sheet(HandInUi(handInItems.upcoming[0], SubmissionDraft(1, 21, body = "My school is big and clean. We have a library and a playground.", files = listOf(DraftFile("/missing/a.jpg", "photo-1.jpg", "image/jpeg", 284_000), DraftFile("/missing/b.pdf", "Essay.pdf", "application/pdf", 1_400_000))), sending = true, progress = 0.42f))
    }

    @Test @Config(qualifiers = "w360dp-h640dp-night-xhdpi")
    fun handInSheet_returnedOffline_dark() = shot("16_hand_in_returned_offline_dark", dark = true) {
        sheet(HandInUi(handInItems.upcoming[1], SubmissionDraft(1, 22, files = listOf(DraftFile("/missing/c.jpg", "photo-2.jpg", "image/jpeg", 310_000))), error = "Not sent: the connection is too weak. Your work is saved on this phone — tap Send again when you have signal."))
    }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun handInSheet_sent() = shot("17_hand_in_sent") {
        sheet(HandInUi(handInItems.upcoming[0], SubmissionDraft(1, 21), sent = Submission(10, "submitted", "x")))
    }

    /* Phase 4: notifications */

    private val notes = listOf(
        NotificationItem(1, "homework", "Homework returned: Exercise 4.2", "Ahmed Raza — Question 6 is wrong. Please redo it.", createdAt = "2026-12-10T09:55:00+00:00"),
        NotificationItem(2, "diary", "Diary: Mathematics · 10 Dec", "Fractions — Exercise 3.1 done in class. Revise page 34.", createdAt = "2026-12-10T08:00:00+00:00"),
        NotificationItem(3, "notice", "Winter vacation from 22 December", "School will reopen on 2 January.", read = true, createdAt = "2026-12-08T05:00:00+00:00"),
        NotificationItem(4, "result", "Result published: Mid-term 2026", null, read = true, createdAt = "2026-12-01T05:00:00+00:00"),
    )

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun notifications_permissionOff() = shot("18_notifications") {
        parentFrame("notifications") { NotificationsContent(Resource(notes), false, PushProblem.PermissionOff, {}, {}, {}, {}) }
    }

    @Test @Config(qualifiers = "w360dp-h640dp-night-xhdpi")
    fun notifications_dark_serverNotSetUp() = shot("19_notifications_dark", dark = true) {
        parentFrame("notifications") { NotificationsContent(Resource(notes), true, PushProblem.ServerNotSetUp, {}, {}, {}, {}) }
    }

    /* Phase 6: teacher app + every screen size and text size */

    private val teacherPermissions = listOf("attendance.mark", "timetable.view", "homework.create", "diary.create", "students.view")
    private val teacherItems = RoleNav.items("staff", false, teacherPermissions, listOf("homework", "exams", "communication", "attendance"))

    @Composable
    private fun teacherFrame(selected: String, body: @Composable () -> Unit) =
        ShellFrame(teacherItems, selected, {}, schoolName = "Al-Noor Public School", schoolLogo = null, userName = "Sana Malik", userRole = "Teacher", actions = RoleNav.quickActions("staff", false, teacherPermissions, teacherItems)) { _, _ -> signedIn("Teacher", "Sana Malik", body) }

    /** A screen over the tabs. */
    @Composable
    private fun Pushed(body: @Composable () -> Unit) = store.taleemerp.app.ui.motion.OpenOver("screen", {}, Modifier.fillMaxSize(), under = {}) { body() }

    private val tHome = store.taleemerp.core.network.TeacherHome(
        date = today, handInsWaiting = 3, diaryToday = 0,
        registers = listOf(
            store.taleemerp.core.network.Register(11, "Class 3 A", 32),
            store.taleemerp.core.network.Register(12, "Class 5 B (Science group)", 28, store.taleemerp.core.network.SheetCounts(present = 25, absent = 2, late = 1)),
        ),
        periods = listOf(
            store.taleemerp.core.network.TeacherPeriod("1", "08:00", "08:40", "Mathematics", "Class 3 A", 11, "12"),
            store.taleemerp.core.network.TeacherPeriod("3", "09:20", "10:00", "General Science", "Class 5 B", 12),
        ),
        can = store.taleemerp.core.network.TeacherCan(attendance = true, diary = true, homework = true),
    )

    private val roster = store.taleemerp.core.network.RegisterSheet(
        date = today, section = store.taleemerp.core.network.IdLabel(11, "Class 3 A"),
        students = listOf(
            store.taleemerp.core.network.RosterStudent(1, "Ahmed Raza", 1, "Muhammad Raza"),
            store.taleemerp.core.network.RosterStudent(2, "Ayesha Siddiqa Chaudhry", 2, "Abdul Rehman Chaudhry"),
            store.taleemerp.core.network.RosterStudent(3, "Bilal Khan", 3, "Imran Khan"),
            store.taleemerp.core.network.RosterStudent(4, "Fatima Noor", 4, "Noor Ahmed"),
        ),
    )
    private val someMarks = mapOf(1L to "present", 2L to "absent", 3L to "late")

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun teacher_home() = shot("20_teacher_home") {
        teacherFrame("home") { store.taleemerp.app.ui.teacher.TeacherHomeScreen(Resource(tHome), "Sana Malik", null, {}, {}, {}, {}, now = halfPastNine) }
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun teacher_register() = shot("21_teacher_register") {
        teacherFrame("attendance") { Pushed { store.taleemerp.app.ui.teacher.RegisterScreen(Resource(roster), someMarks, "", store.taleemerp.app.ui.teacher.SaveState(), null, true, {}, {}, { _, _ -> }, {}, {}, {}) } }
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun register_picker() = shot("21b_attendance") {
        adminFrame("attendance") { Pushed { store.taleemerp.app.ui.teacher.RegisterPicker(Resource(tHome), {}, {}) {} } }
    }

    @Test @Config(qualifiers = "w360dp-h740dp-night-xhdpi")
    fun register_picker_dark_largestText() = shot("21c_attendance_dark_text_200", dark = true, fontScale = 2f) {
        adminFrame("attendance") { Pushed { store.taleemerp.app.ui.teacher.RegisterPicker(Resource(tHome), {}, {}) {} } }
    }

    /** The most common width: the name keeps its room, so the picture goes. */
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun teacher_register_360() = shot("21d_register_360") { RegisterPicture(store.taleemerp.app.ui.teacher.SaveState()) }

    @Composable
    private fun RegisterPicture(save: store.taleemerp.app.ui.teacher.SaveState) =
        teacherFrame("attendance") { Pushed { store.taleemerp.app.ui.teacher.RegisterScreen(Resource(roster), someMarks, "", save, null, true, {}, {}, { _, _ -> }, {}, {}, {}) } }

    /** Smallest common phone with the biggest text: buttons wrap, names stay whole, students stay visible. */
    @Test @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun teacher_register_smallPhone_largestText() {
        shot("22_register_small_phone_text_200", fontScale = 2f) {
            RegisterPicture(store.taleemerp.app.ui.teacher.SaveState(error = "Mark every student before saving (1 left)."))
        }
        totalsInOneRow()
        val error = compose.onNodeWithText("Mark every student before saving (1 left).").getUnclippedBoundsInRoot()
        val button = compose.onNodeWithText("Save attendance").getUnclippedBoundsInRoot()
        assertTrue("the bottom bar takes ${button.bottom - error.top}", button.bottom - error.top <= 110.dp)
        // The first student is there with all buttons, above the bar.
        compose.onNodeWithText("Ahmed Raza").assertIsDisplayed()
        val marks = compose.onNodeWithContentDescription("Ahmed Raza: Present").getUnclippedBoundsInRoot()
        assertTrue("the first student's buttons end at ${marks.bottom}, the bar starts at ${error.top}", marks.bottom <= error.top)
    }

    /** The same text size on a common phone while marking. */
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun teacher_register_largestText() {
        shot("22b_register_text_200", fontScale = 2f) { RegisterPicture(store.taleemerp.app.ui.teacher.SaveState()) }
        totalsInOneRow()
        val button = compose.onNodeWithText("Save attendance").getUnclippedBoundsInRoot()
        val second = compose.onNodeWithText("Ayesha Siddiqa Chaudhry").getUnclippedBoundsInRoot()
        assertTrue("two students are visible", second.bottom <= button.top)
    }

    private fun totalsInOneRow() {
        val labels = listOf("Present", "Absent", "Late").map { compose.onNodeWithText(it, useUnmergedTree = true).getUnclippedBoundsInRoot() }
        labels.forEach { assertTrue("the totals are not in one row: $labels", it.top - labels[0].top in (-1).dp..1.dp) }
        labels.zipWithNext { a, b -> assertTrue("the totals overlap: $labels", a.right <= b.left) }
    }

    @Test @Config(qualifiers = "w891dp-h411dp-night-xxhdpi")
    fun teacher_home_landscape_dark() = shot("23_teacher_home_landscape_dark", dark = true) {
        teacherFrame("home") { store.taleemerp.app.ui.teacher.TeacherHomeScreen(Resource(tHome), "Sana Malik", store.taleemerp.core.designsystem.Told("Attendance saved: 25 present, 2 absent, 1 late."), {}, {}, {}, {}, now = 8 * 60 + 50) }
    }

    private val tOptions = store.taleemerp.core.network.TeacherOptions(
        today = today,
        diaryClasses = listOf(store.taleemerp.core.network.ClassOption(5, "Class 3", listOf(store.taleemerp.core.network.IdName(11, "A"), store.taleemerp.core.network.IdName(13, "B")))),
        homeworkClasses = listOf(store.taleemerp.core.network.ClassOption(5, "Class 3", listOf(store.taleemerp.core.network.IdName(11, "A"), store.taleemerp.core.network.IdName(13, "B")))),
        subjects = listOf(store.taleemerp.core.network.IdName(1, "Mathematics")),
        submissionTypes = listOf(store.taleemerp.core.network.ValueLabel("none", "No hand-in (checked in class)"), store.taleemerp.core.network.ValueLabel("photo", "Photo of the work")),
    )

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun teacher_homework_editor() = shot("24_set_homework") {
        store.taleemerp.app.ui.teacher.HomeworkEditorForm(
            store.taleemerp.app.ui.teacher.HomeworkEditor(store.taleemerp.core.data.HomeworkDraft(classId = 5, sectionId = 11, subjectId = 1, title = "Exercise 4.2, questions 1–10", assignedOn = today, dueOn = store.taleemerp.core.util.Formats.addDays(today, 1), submissionType = "photo")),
            tOptions, {}, { }, {}, {},
        )
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun teacher_diary_editor_largeText() = shot("25_write_diary_text_150", fontScale = 1.5f) {
        store.taleemerp.app.ui.teacher.DiaryEditorForm(
            store.taleemerp.app.ui.teacher.DiaryEditor(store.taleemerp.core.data.DiaryDraft(classId = 5, sectionId = 11, subjectId = 1, date = today, body = "Fractions — Exercise 3.1 done in class. Revise page 34 at home.")),
            tOptions, {}, { }, {}, {},
        )
    }

    private val checkData = store.taleemerp.core.network.CheckData(
        homework = store.taleemerp.core.network.CheckHomework(7, "Write 5 sentences about your school", null, "Class 3", "A", "English", today, "any"),
        students = listOf(
            store.taleemerp.core.network.CheckStudent(1, "Ahmed Raza", 1, "A", submission = store.taleemerp.core.network.TeacherSubmission(31, "submitted", "My school is big and clean.", by = "Muhammad Raza")),
            store.taleemerp.core.network.CheckStudent(2, "Ayesha Siddiqa", 2, "A", status = "done"),
            store.taleemerp.core.network.CheckStudent(3, "Bilal Khan", 3, "A", submission = store.taleemerp.core.network.TeacherSubmission(32, "returned", "Done", feedback = "Use full stops")),
        ),
        counts = store.taleemerp.core.network.SubmissionCounts(waiting = 1, returned = 1, completed = 0, total = 2),
        canCheck = true,
    )

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun teacher_check() = shot("26_check_hand_ins") {
        teacherFrame("homework") { Pushed { store.taleemerp.app.ui.teacher.CheckScreen(Resource(checkData), mapOf(2L to "late"), store.taleemerp.app.ui.teacher.SaveState(), null, true, {}, { _, _ -> }, {}, {}, {}, {}, {}) } }
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun teacher_review() = shot("27_review_hand_in") {
        store.taleemerp.app.ui.teacher.ReviewForm(store.taleemerp.app.ui.teacher.ReviewUi(checkData.students[0], "Good work, check spelling of 'beautiful'."), true, {}, {}, {})
    }

    /** Tablet: side rail, content kept at a readable width. */
    @Test @Config(qualifiers = "w1280dp-h800dp-xhdpi")
    fun teacher_check_tablet() = shot("28_check_tablet") {
        teacherFrame("homework") { Pushed { store.taleemerp.app.ui.teacher.CheckScreen(Resource(checkData), emptyMap(), store.taleemerp.app.ui.teacher.SaveState(), null, true, {}, { _, _ -> }, {}, {}, {}, {}, {}) } }
    }

    /** Parent home on a small phone with large text: stat cards stack instead of squeezing. */
    @Test @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun parent_home_smallPhone_largeText() = shot("29_parent_home_small_phone_text_150", fontScale = 1.5f) {
        parentFrame("home") { ParentHome(Resource(summary), {}, {}, {}, darkHeader, halfPastNine) }
    }

    /* Parents: small phones, dark, the largest text */

    private val week = (1..5).flatMap { d ->
        listOf(
            Period(d, 1, "Period 1", "08:00–08:40", "English", "Hina Shah", "4"), Period(d, 2, "Period 2", "08:40–09:20", "Mathematics", "Imran Qureshi"), Period(d, 3, "Period 3", "09:20–10:00", "Urdu", "Sana Malik"),
            Period(d, 4, "Period 4", "10:30–11:10", "General Science", "Muhammad Abdullah Siddiqui"), Period(d, 5, "Period 5", "11:10–11:50", "Islamiyat", "Sana Malik"),
        )
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun parent_timetable() = shot("18b_timetable") { parentFrame("timetable") { TimetableScreen(Resource(week), {}, header, today = 3, now = halfPastNine) } }

    @Test @Config(qualifiers = "w320dp-h1000dp-night-xhdpi")
    fun parent_timetable_dark_largestText() = shot("18c_timetable_dark_text_200", dark = true, fontScale = 2f) { parentFrame("timetable") { TimetableScreen(Resource(week), {}, header, today = 3, now = halfPastNine) } }

    @Test @Config(qualifiers = "w320dp-h1200dp-night-xhdpi")
    fun parent_home_dark_largestText() = shot("29b_parent_home_dark_text_200", dark = true, fontScale = 2f) { parentFrame("home") { ParentHome(Resource(summary), {}, {}, {}, darkHeader, halfPastNine) } }

    @Test @Config(qualifiers = "w320dp-h1000dp-night-xhdpi")
    fun attendance_dark_largestText() = shot("09b_attendance_dark_text_200", dark = true, fontScale = 2f) { parentFrame("attendance") { AttendanceScreen(Resource(attendance), "2026-11", {}, {}, darkHeader) } }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun attendance_tablet() = shot("09c_attendance_tablet") { parentFrame("attendance") { AttendanceScreen(Resource(attendance), "2026-12", {}, {}, darkHeader) } }

    @Test @Config(qualifiers = "w320dp-h1200dp-night-xhdpi")
    fun results_dark_largestText() = shot("10b_results_dark_text_200", dark = true, fontScale = 2f) { parentFrame("results") { ResultsScreen(Resource(listOf(result.copy(remarks = "Good effort. Read Urdu at home daily."))), {}, darkHeader, {}) } }

    @Test @Config(qualifiers = "w320dp-h1200dp-night-xhdpi")
    fun fees_dark_largestText() = shot("11b_fees_dark_text_200", dark = true, fontScale = 2f) { parentFrame("fees") { FeesScreen(Resource(fees), {}, darkHeader, "Ahmed Raza") } }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun fees_paid() = shot("11c_fees_nothing_due") {
        val paid = fees.copy(totals = FeeTotals(lastPaid = LastPaid("2026-12-08", 3750.0)), invoices = fees.invoices.map { it.copy(paid = it.total, balance = 0.0, status = "paid") })
        parentFrame("fees") { FeesScreen(Resource(paid), {}, { }, "Ahmed Raza") }
    }

    @Test @Config(qualifiers = "w320dp-h1200dp-night-xhdpi")
    fun homework_dark_largestText() = shot("14b_homework_dark_text_200", dark = true, fontScale = 2f) {
        parentFrame("homework") { HomeworkScreen(Resource(handInItems), {}, {}, header, pending = setOf(21L), onHandIn = {}, waiting = setOf(23L)) }
    }

    /** Five children: a card that opens a list instead of pills. */
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun many_children() = shot("09d_five_children") {
        val five = (1..5).map { Child(it.toLong(), "Child number $it", "AN-$it", "Class $it – A") }
        parentFrame("attendance") { AttendanceScreen(Resource(attendance), "2026-12", {}, {}, { ChildSwitcher(five, 2, onDark = true) {} }) }
    }

    /* Teachers: the same */

    @Test @Config(qualifiers = "w320dp-h1200dp-night-xhdpi")
    fun teacher_home_dark_largestText() = shot("20b_teacher_home_dark_text_200", dark = true, fontScale = 2f) {
        teacherFrame("home") { store.taleemerp.app.ui.teacher.TeacherHomeScreen(Resource(tHome), "Sana Malik", null, {}, {}, {}, {}, now = halfPastNine) }
    }

    private val inEveryLesson = tHome.copy(attendanceMode = "period", periods = tHome.periods.mapIndexed { i, p -> p.copy(periodId = i + 1L, taken = i == 1) } + store.taleemerp.core.network.TeacherPeriod("5", "10:30", "11:10", "Mathematics", "Class 4 A", 14, "9", 5))

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun my_classes() = shot("20c_my_classes_every_lesson") {
        teacherFrame("classes") { store.taleemerp.app.ui.school.MyClassesScreen(Resource(inEveryLesson), null, {}, { _, _ -> }, now = halfPastNine) }
    }

    @Test @Config(qualifiers = "w320dp-h1200dp-night-xhdpi")
    fun check_dark_largestText() = shot("26b_check_dark_text_200", dark = true, fontScale = 2f) {
        teacherFrame("homework") { Pushed { store.taleemerp.app.ui.teacher.CheckScreen(Resource(checkData), mapOf(2L to "late"), store.taleemerp.app.ui.teacher.SaveState(), null, true, {}, { _, _ -> }, {}, {}, {}, {}, {}) } }
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun marks_entry() = shot("60b_marks_entry") {
        teacherFrame("marks") { Pushed { store.taleemerp.app.ui.school.MarksEntryScreen(Resource(marksSheet), store.taleemerp.app.ui.school.MarksUi(1, 3, mapOf(13L to store.taleemerp.core.data.MarkEntry(30.0, false))), null, {}, { _, _ -> }, { _, _ -> }, {}) } }
    }

    @Test @Config(qualifiers = "w320dp-h1200dp-night-xhdpi")
    fun marks_entry_dark_largestText() = shot("60c_marks_entry_dark_text_200", dark = true, fontScale = 2f) {
        teacherFrame("marks") { Pushed { store.taleemerp.app.ui.school.MarksEntryScreen(Resource(marksSheet), store.taleemerp.app.ui.school.MarksUi(1, 3, mapOf(13L to store.taleemerp.core.data.MarkEntry(60.0, false)), store.taleemerp.app.ui.school.Saving(error = "Marks cannot be more than 50.")), null, {}, { _, _ -> }, { _, _ -> }, {}) } }
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun marks_locked() = shot("60d_marks_locked") {
        teacherFrame("marks") { Pushed { store.taleemerp.app.ui.school.MarksEntryScreen(Resource(marksSheet.copy(exam = store.taleemerp.core.network.MarksExam(1, "First term", published = true))), store.taleemerp.app.ui.school.MarksUi(1, 3), null, {}, { _, _ -> }, { _, _ -> }, {}) } }
    }

    /* Phase 7: owner / admin app */

    private val adminItems = RoleNav.items("staff", true, emptyList(), listOf("fees", "exams", "homework", "communication", "portal"))

    @Composable
    private fun adminFrame(selected: String, body: @Composable () -> Unit) =
        ShellFrame(adminItems, selected, {}, schoolName = "Al-Noor Public School", schoolLogo = null, userName = "Ayesha Khan", userRole = "Owner", actions = RoleNav.quickActions("staff", true, emptyList(), adminItems)) { _, _ -> signedIn("Owner", "Ayesha Khan", body) }

    private val dash = store.taleemerp.core.network.AdminDashboard(
        date = today, session = store.taleemerp.core.network.IdName(1, "2026-27"),
        stats = store.taleemerp.core.network.AdminStats(students = 412, admissionsMonth = 6, staff = 24),
        attendance = store.taleemerp.core.network.AttendanceToday(sections = 14, taken = 11, present = 318, absent = 21, leave = 4, percent = 92.7,
            pending = listOf(store.taleemerp.core.network.IdLabel(1, "Class 7 B"), store.taleemerp.core.network.IdLabel(2, "Class 9 A")), staff = store.taleemerp.core.network.StaffToday(22, 24)),
        fees = store.taleemerp.core.network.FeesSummary(today = 48500.0, month = 1235000.0, outstanding = 386750.0, overdueStudents = 37, expensesMonth = 214000.0),
        handInsWaiting = 9,
        can = store.taleemerp.core.network.AdminCan(students = true, staff = true, attendance = true, markAttendance = true, fees = true, notices = true, postNotice = true),
    )

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun admin_home() = shot("30_owner_dashboard") { adminFrame("home") { store.taleemerp.app.ui.admin.AdminHomeScreen(Resource(dash), "Ayesha Khan", null, {}, {}, schoolName = "Al-Noor Public School") } }

    /** What a small phone shows when the text fits the screen by itself. */
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun admin_home_smallPhone_fits() = shot("31b_owner_dashboard_small_phone_fits", fontScale = store.taleemerp.app.look.textScale(store.taleemerp.app.look.TextSize.Fit, 1f, 320)) { adminFrame("home") { store.taleemerp.app.ui.admin.AdminHomeScreen(Resource(dash), "Ayesha Khan", null, {}, {}, schoolName = "Al-Noor Public School") } }

    @Test @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun admin_home_smallPhone_largestText() = shot("31_owner_dashboard_small_phone_text_200", fontScale = 2f) { adminFrame("home") { store.taleemerp.app.ui.admin.AdminHomeScreen(Resource(dash), "Ayesha Khan", null, {}, {}, schoolName = "Al-Noor Public School") } }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun admin_students() = shot("32_students_search") {
        adminFrame("students") {
            store.taleemerp.app.ui.admin.StudentsScreen(
                Resource(listOf(
                    store.taleemerp.core.network.StudentRow(1, "Ahmed Raza", "ADM-0012", "Muhammad Raza", "Class 3 A", 1),
                    store.taleemerp.core.network.StudentRow(2, "Ayesha Siddiqa Chaudhry", "ADM-0031", "Abdul Rehman", "Class 3 A", 2),
                    store.taleemerp.core.network.StudentRow(3, "Bilal Khan", "ADM-0044", "Imran Khan", "Class 5 B", 7),
                )),
                "", null, listOf(store.taleemerp.core.network.ClassOption(1, "Class 3")), 3, false, {}, {}, {}, {}, {},
            )
        }
    }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun admin_home_tablet() = shot("30b_owner_home_tablet") { adminFrame("home") { store.taleemerp.app.ui.admin.AdminHomeScreen(Resource(dash), "Ayesha Khan", null, {}, {}, schoolName = "Al-Noor Public School") } }

    /** First opening without anything saved, and without internet. */
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun admin_home_offline() = shot("30c_owner_home_offline") { adminFrame("home") { store.taleemerp.app.ui.admin.AdminHomeScreen(Resource(error = "No internet connection."), "Ayesha Khan", null, {}, {}, schoolName = "Al-Noor Public School") } }

    private val ahmed = store.taleemerp.core.network.StudentProfile(
        1, "Ahmed Raza", "ADM-0012", "Muhammad Raza", className = "Class 3 A", rollNo = 1,
        guardians = listOf(store.taleemerp.core.network.GuardianContact("Muhammad Raza", "father", "0300-1112201", primary = true), store.taleemerp.core.network.GuardianContact("Sadia Raza", "mother", "0321-5551234")),
        attendance = Totals(present = 18, absent = 1, late = 1, total = 20, percent = 95.0),
        fees = FeeTotals(balance = 7500.0, overdue = 2500.0),
        openInvoices = listOf(store.taleemerp.core.network.OpenInvoice("INV-1101", "November fee", "2026-11-10", 2500.0, true), store.taleemerp.core.network.OpenInvoice("INV-1180", "December fee", "2026-12-10", 5000.0, false)),
        result = store.taleemerp.core.network.LatestResult("First term", 81.0, "A", "pass", 3),
    )

    @Composable
    private fun StudentPicture() = adminFrame("students") { Pushed { store.taleemerp.app.ui.admin.StudentScreen(Resource(ahmed), "Al-Noor Public School", {}) {} } }

    @Test @Config(qualifiers = "w411dp-h1100dp-xxhdpi")
    fun admin_student_profile() = shot("33_student_profile") { StudentPicture() }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun admin_student_profile_dark() = shot("33b_student_profile_dark", dark = true) { StudentPicture() }

    @Test @Config(qualifiers = "w320dp-h1500dp-xhdpi")
    fun admin_student_profile_large_text() = shot("33c_student_profile_text_200", fontScale = 2f) { StudentPicture() }

    /** A school without fees, exams and attendance in its plan: only what was sent. */
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun admin_student_with_little_data() = shot("33d_student_with_little_data") {
        adminFrame("students") { Pushed { store.taleemerp.app.ui.admin.StudentScreen(Resource(store.taleemerp.core.network.StudentProfile(2, "Hamza Ali", "ADM-0044")), "Al-Noor Public School", {}) {} } }
    }

    @Composable
    private fun FeesBoardPicture() {
        adminFrame("fees") {
            store.taleemerp.app.ui.admin.FeesBoardScreen(Resource(store.taleemerp.core.network.FeesBoard(
                dash.fees,
                listOf(store.taleemerp.core.network.TodayReceipt("RCP-2201", "Ahmed Raza", 5000.0, "Cash"), store.taleemerp.core.network.TodayReceipt("RCP-2202", "Sara Ali, Hamza Ali", 9500.0, "Bank transfer")),
                listOf(store.taleemerp.core.network.OverdueFamily(3, "Bilal Khan", "ADM-0044", "Class 5 B", 15000.0, "2026-10-10", 3, "Imran Khan", "0333-4445566")),
            )), "Al-Noor Public School", {}, listOf("collect" to "Collect", "receipts" to "Receipts", "expenses" to "Expenses", "reports" to "Reports"), {}, {}, Resource(sixMonths))
        }
    }

    private val sixMonths = listOf(980000.0, 1040000.0, 1115000.0, 1090000.0, 1180000.0, 1235000.0).mapIndexed { i, a -> store.taleemerp.core.designsystem.MonthAmount("2026-%02d".format(7 + i), a) }

    @Test @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun admin_fees_dark() = shot("34d_fees_board_dark", dark = true) { FeesBoardPicture() }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun admin_fees_tablet() = shot("34e_fees_board_tablet") { FeesBoardPicture() }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun admin_fees() = shot("34_fees_board") { FeesBoardPicture() }

    /** A million rupees on a 360 dp phone: one line, at normal and at the largest text. */
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun admin_fees_smallPhone() = shot("34b_fees_board_small_phone") { FeesBoardPicture() }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun admin_fees_smallPhone_largestText() = shot("34c_fees_board_small_phone_text_200", fontScale = 2f) { FeesBoardPicture() }

    @Test @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun admin_notice_editor_dark() = shot("35_post_notice_dark", dark = true) {
        Pushed { store.taleemerp.app.ui.admin.NoticeForm(
            store.taleemerp.app.ui.admin.NoticeEditor(store.taleemerp.core.data.NoticeDraft(title = "Winter vacation", body = "School will stay closed from 22 December to 1 January.", audience = "classes", classIds = setOf(1L), publishOn = today)),
            store.taleemerp.core.network.NoticesBoard(audiences = listOf(store.taleemerp.core.network.ValueLabel("everyone", "Everyone"), store.taleemerp.core.network.ValueLabel("classes", "Selected classes")), classes = listOf(store.taleemerp.core.network.IdName(1, "Class 3"), store.taleemerp.core.network.IdName(2, "Class 4")), today = today),
            {}, {},
        ) }
    }

    /** Student signed in on a small phone: their own screens, no child switcher. */
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun student_home() = shot("36_student_home") {
        val items = RoleNav.items("student", false, listOf("portal.access"), listOf("homework", "exams", "communication"))
        ShellFrame(items, "home", {}, schoolName = "Al-Noor Public School", schoolLogo = null) { _, _ -> signedIn("Student", "Ahmed Raza") { ParentHome(Resource(summary), {}, {}, {}, {}) } }
    }

    private val waitingItems = listOf(
        store.taleemerp.core.data.OutboxItem(account = "a", kind = "attendance", title = "Attendance · Class 3 A · 11 Dec 2026", path = "x", key = "1", createdAt = 1_765_430_000_000),
        store.taleemerp.core.data.OutboxItem(account = "a", kind = "diary", title = "Diary · Read pages 12 to 14 and learn the new words", path = "x", key = "2", files = listOf(store.taleemerp.core.data.OutboxFile("/x", "p.jpg", "image/jpeg"))),
        store.taleemerp.core.data.OutboxItem(account = "a", kind = "attendance", title = "Attendance · Class 5 B · 10 Dec 2026", path = "x", key = "3", refused = true, lastError = "Attendance for this day is locked. Ask the office to change it."),
    )

    /** Teacher saved without signal: the strip on top and the list it opens (small phone, large text). */
    @Test @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun outbox_strip() = shot("40_outbox_strip", fontScale = 1.3f) {
        val items = RoleNav.items("teacher", false, listOf("attendance.mark", "diary.view", "homework.view"), listOf("attendance", "homework"))
        ShellFrame(items, "home", {}, schoolName = "Al-Noor Public School", schoolLogo = null, top = { store.taleemerp.app.outbox.OutboxStrip(waitingItems, false) {} }) { _, _ -> androidx.compose.material3.Text("Teacher home") }
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun outbox_list() = shot("41_outbox_list") {
        androidx.compose.material3.Surface { store.taleemerp.app.outbox.OutboxList(waitingItems, {}, {}, {}, {}) }
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun outbox_list_dark() = shot("42_outbox_list_dark", dark = true) {
        androidx.compose.material3.Surface { store.taleemerp.app.outbox.OutboxList(waitingItems.take(2), {}, {}, {}, {}) }
    }

    /* ------------------------------------------------------------ Phase 9: chat */

    private val chatThreads = listOf(
        store.taleemerp.core.network.ChatThread(1, store.taleemerp.core.network.ChatPerson(11, "Ahmed Raza"), store.taleemerp.core.network.ChatPerson(1, "Muhammad Raza"), store.taleemerp.core.network.ChatPerson(5, "Sana Malik"), with = "Sana Malik", lastMessageAt = "${today}T13:55:00+05:00", lastPreview = "Thank you. See you on Monday.", unread = 2, canSend = true),
        store.taleemerp.core.network.ChatThread(2, store.taleemerp.core.network.ChatPerson(12, "Sara Raza"), store.taleemerp.core.network.ChatPerson(1, "Muhammad Raza"), store.taleemerp.core.network.ChatPerson(6, "Imran Qureshi"), with = "Imran Qureshi", lastMessageAt = "2026-12-08T10:20:00+05:00", lastPreview = "Sara did very well in today's maths test, MashaAllah.", canSend = true),
    )
    private val chatMessages = listOf(
        store.taleemerp.core.network.ChatMessage(1, 1, mine = true, body = "Assalam o Alaikum Miss, Ahmed was not well yesterday, that is why the homework is incomplete.", at = "${today}T13:50:00+05:00"),
        store.taleemerp.core.network.ChatMessage(2, 5, body = "Walaikum Assalam. No problem, please make sure it is done by Monday.", at = "${today}T13:52:00+05:00"),
        store.taleemerp.core.network.ChatMessage(3, 1, mine = true, body = "JazakAllah, he is fine now.", at = "${today}T13:54:00+05:00"),
        store.taleemerp.core.network.ChatMessage(4, 5, body = "Thank you. See you on Monday.", at = "${today}T13:55:00+05:00"),
    )

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun chat_list_parent() = shot("50_chat_list") {
        store.taleemerp.app.ui.chat.ChatListScreen(store.taleemerp.app.ui.chat.ChatListUi(chatThreads, loading = false, canStart = true, schoolCanRead = true), "parent", {}, {}, {}, {}, {})
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun chat_conversation() = shot("51_chat_conversation") {
        Pushed { store.taleemerp.app.ui.chat.ConversationScreen(store.taleemerp.app.ui.chat.ConversationUi(1, chatThreads[0], chatMessages, loading = false, draft = "Ji, we will", pending = listOf(store.taleemerp.app.ui.chat.PendingMessage("k", "Sent without signal"))), {}, {}, {}) }
    }

    @Test @Config(qualifiers = "w320dp-h640dp-mdpi")
    fun chat_conversation_small_large_text_dark() = shot("52_chat_small_text_150_dark", dark = true, fontScale = 1.5f) {
        Pushed { store.taleemerp.app.ui.chat.ConversationScreen(store.taleemerp.app.ui.chat.ConversationUi(1, chatThreads[0], chatMessages, loading = false), {}, {}, {}) }
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun chat_owner_reading() = shot("53_chat_owner_reading") {
        val t = chatThreads[0].copy(with = null, mine = false, canSend = false)
        Pushed { store.taleemerp.app.ui.chat.ConversationScreen(store.taleemerp.app.ui.chat.ConversationUi(1, t, chatMessages.map { it.copy(mine = false) }, loading = false), {}, {}, {}) }
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun chat_new_teacher_list() = shot("54_chat_list_teacher_empty") {
        store.taleemerp.app.ui.chat.ChatListScreen(store.taleemerp.app.ui.chat.ChatListUi(emptyList(), loading = false, canStart = true, canMonitor = true, schoolCanRead = true), "teacher", {}, {}, {}, {}, {})
    }

    /* ------------------------------------------------------------ Phase 9: marks, periods, leave, calendar, library, reports */

    private val marksSheet = store.taleemerp.core.network.MarksSheet(store.taleemerp.core.network.MarksExam(1, "First term"), store.taleemerp.core.network.MarksPaper(3, "Class 5", "English", 50.0, 20.0, "2026-12-02"), listOf(
        store.taleemerp.core.network.MarksStudent(11, "Ahmed Raza", 1, "A", 42.0), store.taleemerp.core.network.MarksStudent(12, "Bilal Khan", 2, "A", null, isAbsent = true), store.taleemerp.core.network.MarksStudent(13, "Fatima Noor", 3, "B", null), store.taleemerp.core.network.MarksStudent(14, "Muhammad Abdullah Siddiqui", 4, "B", 38.5),
    ))

    @Test @Config(qualifiers = "w320dp-h900dp-mdpi")
    fun marks_entry_small_large_text() = shot("60_marks_entry_small_text_130", fontScale = 1.3f) {
        store.taleemerp.app.ui.school.MarksEntryScreen(Resource(marksSheet), store.taleemerp.app.ui.school.MarksUi(1, 3, mapOf(13L to store.taleemerp.core.data.MarkEntry(30.0, false))), null, {}, { _, _ -> }, { _, _ -> }, {})
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun marks_papers() = shot("61_marks_papers") {
        store.taleemerp.app.ui.school.TeacherMarksScreen(Resource(store.taleemerp.core.network.TeacherExams(listOf(store.taleemerp.core.network.TeacherExam(1, "First term", from = "2026-12-01", to = "2026-12-08", papers = listOf(store.taleemerp.core.network.TeacherPaper(3, "Class 5", "English", "2026-12-02", 50.0, 18, 32), store.taleemerp.core.network.TeacherPaper(4, "Class 6", "English", "2026-12-03", 50.0, 28, 28), store.taleemerp.core.network.TeacherPaper(5, "Class 7", "English", "2026-12-04", 50.0, 0, 30))),
            store.taleemerp.core.network.TeacherExam(2, "Monthly test, September", published = true, papers = listOf(store.taleemerp.core.network.TeacherPaper(6, "Class 5", "English", "2026-09-28", 25.0, 32, 32)))))), null, {}, { _, _ -> })
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun period_register() = shot("62_period_register") {
        val sheet = store.taleemerp.core.network.PeriodSheet("2026-12-10", store.taleemerp.core.network.IdLabel(1, "Class 5 A"), store.taleemerp.core.network.PeriodInfo(2, "Period 2", "08:40–09:20", "Maths"), listOf(store.taleemerp.core.network.PeriodStudent(11, "Ahmed Raza", 1, daily = "present"), store.taleemerp.core.network.PeriodStudent(12, "Bilal Khan", 2, daily = "absent"), store.taleemerp.core.network.PeriodStudent(13, "Sara Ali", 3)), canMark = true)
        store.taleemerp.app.ui.school.PeriodRegisterScreen(Resource(sheet), store.taleemerp.app.ui.school.PeriodUi(1, 2, "2026-12-10", mapOf(11L to "present", 12L to "absent")), {}, { _, _ -> }, {}, {})
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun leave_teacher() = shot("63_leave") {
        val page = store.taleemerp.core.network.LeavePage(
            items = listOf(store.taleemerp.core.network.LeaveItem(1, null, "Casual leave", "2026-12-14", "2026-12-15", 2.0, reason = "Family wedding in Multan", status = "pending", mine = true), store.taleemerp.core.network.LeaveItem(2, null, "Sick leave", "2026-11-03", "2026-11-03", 1.0, reason = "Fever", status = "approved", decidedBy = "Ayesha Khan", mine = true)),
            me = store.taleemerp.core.network.LeaveMe(1, "Sana Malik", listOf(store.taleemerp.core.network.LeaveBalance("Casual leave", 10.0, 3.0, 2.0, 5.0), store.taleemerp.core.network.LeaveBalance("Sick leave", 8.0, 1.0, 0.0, 7.0), store.taleemerp.core.network.LeaveBalance("Unpaid leave", 0.0, 0.0, 0.0, 0.0, false))),
            can = store.taleemerp.core.network.LeaveCan(apply = true),
        )
        store.taleemerp.app.ui.school.LeaveScreen(Resource(page), null, {}, {}, { _, _, _ -> }, {})
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun calendar_family_dark() = shot("64_calendar_dark", dark = true) {
        val page = store.taleemerp.core.network.EventsPage("2026-12", listOf(store.taleemerp.core.network.EventItem(1, "Parent-teacher meeting", "ptm", "Meet the class teacher about first-term results.", "2026-12-19", "2026-12-19", "09:00", "12:00", "School hall"), store.taleemerp.core.network.EventItem(2, "Quaid-e-Azam Day", "holiday", null, "2026-12-25", "2026-12-25"), store.taleemerp.core.network.EventItem(3, "Winter vacation", "holiday", null, "2026-12-22", "2026-12-31")), mapOf("holiday" to "Holiday", "ptm" to "Parent-teacher meeting"))
        store.taleemerp.app.ui.school.CalendarScreen(Resource(page), "2026-12", {}, {})
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun report_table() = shot("65_report_table") {
        val rows = listOf(
            kotlinx.serialization.json.buildJsonObject { put("class", kotlinx.serialization.json.JsonPrimitive("Class 1")); put("section", kotlinx.serialization.json.JsonPrimitive("A")); put("boys", kotlinx.serialization.json.JsonPrimitive(18)); put("girls", kotlinx.serialization.json.JsonPrimitive(14)); put("total", kotlinx.serialization.json.JsonPrimitive(32)) },
            kotlinx.serialization.json.buildJsonObject { put("class", kotlinx.serialization.json.JsonPrimitive("Class 2")); put("section", kotlinx.serialization.json.JsonPrimitive("A")); put("boys", kotlinx.serialization.json.JsonPrimitive(15)); put("girls", kotlinx.serialization.json.JsonPrimitive(17)); put("total", kotlinx.serialization.json.JsonPrimitive(32)) },
        )
        val totals = kotlinx.serialization.json.buildJsonObject { put("class", kotlinx.serialization.json.JsonPrimitive("Total")); put("boys", kotlinx.serialization.json.JsonPrimitive(33)); put("girls", kotlinx.serialization.json.JsonPrimitive(31)); put("total", kotlinx.serialization.json.JsonPrimitive(64)) }
        val cols = listOf(store.taleemerp.core.network.ReportColumn("class", "Class"), store.taleemerp.core.network.ReportColumn("section", "Section"), store.taleemerp.core.network.ReportColumn("boys", "Boys", "number"), store.taleemerp.core.network.ReportColumn("girls", "Girls", "number"), store.taleemerp.core.network.ReportColumn("total", "Total", "number"))
        store.taleemerp.app.ui.school.ReportScreen(Resource(store.taleemerp.core.network.ReportPage(store.taleemerp.core.network.ReportMeta("student-strength", "Student strength", "Boys and girls in each class and section."), store.taleemerp.core.network.ReportResult(cols, rows, totals))), {})
    }

    /** The whole menu as groups of tiles, opened over the tabs. */
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun all_tools_dark() = shot("70_more_menu", dark = true) {
        AllTools(adminItems.filter { it.key != "home" }, mapOf("messages" to 1), "Ayesha Khan", "Owner", "Al-Noor Public School") {}
    }

    @Test @Config(qualifiers = "w320dp-h900dp-xhdpi")
    fun all_tools_large_text() = shot("70_more_menu_text_200", fontScale = 2f) {
        AllTools(teacherItems.filter { it.key != "home" }, emptyMap(), "Sana Malik", "Teacher", "Al-Noor Public School") {}
    }

    private val ownerActions = RoleNav.quickActions("staff", true, emptyList(), adminItems)

    /** What the green + offers. */
    @Test @Config(qualifiers = "w360dp-h480dp-xhdpi")
    fun quick_actions() = shot("74_quick_actions") { store.taleemerp.app.ui.home.QuickActions(ownerActions, {}) {} }

    @Test @Config(qualifiers = "w320dp-h800dp-xhdpi")
    fun quick_actions_large_text_dark() = shot("74_quick_actions_dark_text_200", dark = true, fontScale = 2f) { store.taleemerp.app.ui.home.QuickActions(ownerActions, {}) {} }

    /** Another school is added: the way back is there. */
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun login_another_school_large_text() = shot("73_login_another_school_text_200", fontScale = 2f) {
        LoginContent(LoginState(), null, {}, {}, {}, {}, onBack = {})
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun admin_home_dark() = shot("71_owner_dashboard_dark", dark = true) {
        adminFrame("home") { store.taleemerp.app.ui.admin.AdminHomeScreen(Resource(dash), "Ayesha Khan", null, {}, {}, schoolName = "Al-Noor Public School") }
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun login_dark() = shot("72_login_dark", dark = true) {
        LoginContent(LoginState(login = "03001112233"), schools.first(), {}, {}, {}, {})
    }

    /** "Forgot?": the question, without the window around it. */
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun forgot_password() = shot("77_forgot_password") {
        store.taleemerp.core.designsystem.ConfirmContent("Ask for a new password?", "For 03001112233. If your account has an email, a link comes there. If not, your school gives you a new password.", "Ask", {}, {}, danger = false)
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun teacher_register_dark() = shot("73_register_dark", dark = true) {
        teacherFrame("attendance") { Pushed { store.taleemerp.app.ui.teacher.RegisterScreen(Resource(roster), someMarks, "", store.taleemerp.app.ui.teacher.SaveState(), null, true, {}, {}, { _, _ -> }, {}, {}, {}) } }
    }

    private val admissionForm = store.taleemerp.core.network.AdmissionForm(
        session = store.taleemerp.core.network.AdmissionSession(1, "2026-27"),
        classes = listOf(
            store.taleemerp.core.network.AdmissionClass(1, "Nursery", listOf(store.taleemerp.core.network.AdmissionSection(1, "A"))),
            store.taleemerp.core.network.AdmissionClass(2, "Class 1", listOf(store.taleemerp.core.network.AdmissionSection(2, "A"), store.taleemerp.core.network.AdmissionSection(3, "B"))),
            store.taleemerp.core.network.AdmissionClass(3, "Class 2", listOf(store.taleemerp.core.network.AdmissionSection(4, "A"))),
        ),
        feeHeads = listOf(
            store.taleemerp.core.network.AdmissionFeeHead(1, "Tuition fee", "tuition", "monthly"),
            store.taleemerp.core.network.AdmissionFeeHead(2, "Admission fee", "admission", "once"),
        ),
        classDefaults = kotlinx.serialization.json.buildJsonObject {
            put("2", kotlinx.serialization.json.buildJsonObject { put("1", kotlinx.serialization.json.JsonPrimitive(3000)); put("2", kotlinx.serialization.json.JsonPrimitive(5000)) })
        },
    )

    @Test @Config(qualifiers = "w360dp-h1400dp-xhdpi")
    fun admission_form() = shot("75_admission_form") {
        val f = admissionForm
        store.taleemerp.app.ui.admin.AdmissionScreen(
            store.taleemerp.app.ui.admin.AdmissionState(
                form = store.taleemerp.core.data.Resource(f),
                draft = store.taleemerp.app.ui.admin.AdmissionDraft(
                    name = "Hamza Tariq", classId = 2, sectionId = 3, admissionDate = "2026-12-12",
                    fatherName = "Tariq Mehmood", fatherPhone = "0301 2223334", motherName = "Bushra Tariq",
                    fees = store.taleemerp.app.ui.admin.feesFor(f, 2),
                ),
                errors = mapOf("father.phone" to "Give at least one parent or guardian mobile number."),
            ),
            {}, {}, {}, { null }, {}, {}, {}, {}, {}, {}, {},
        )
    }

    private val wentAway = store.taleemerp.core.network.StudentProfile(7, "Hamza Tariq", "ANS-00142", "Tariq Mehmood", className = "Left the school", guardians = listOf(store.taleemerp.core.network.GuardianContact("Tariq Mehmood", "father", "0301-2223334", primary = true)))
    private val backSoon = store.taleemerp.app.ui.admin.ReadmitState(
        7, store.taleemerp.app.ui.admin.ReadmitInfo(leftOn = "2026-12-10", days = 18, last = store.taleemerp.app.ui.admin.LastPlace("Class 1 B", 2, 4, 18, true), owes = true, balance = 5000.0),
        listOf(store.taleemerp.core.network.ClassOption(2, "Class 1", listOf(store.taleemerp.core.network.IdName(3, "A"), store.taleemerp.core.network.IdName(4, "B")))),
        draft = store.taleemerp.app.ui.admin.ReadmitDraft("same", 2, 4, date = "2026-12-28"),
    )

    @Composable
    private fun LeftPicture() = adminFrame("students") { Pushed { store.taleemerp.app.ui.admin.StudentScreen(Resource(wentAway), "Al-Noor Public School", {}, onCollect = {}, wayBack = { store.taleemerp.app.ui.admin.ReadmitCard(backSoon, {}, {}) }) } }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun student_who_left() = shot("89_student_left") { LeftPicture() }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun student_who_left_dark() = shot("89b_student_left_dark", dark = true) { LeftPicture() }

    @Test @Config(qualifiers = "w360dp-h1100dp-xhdpi")
    fun readmit_form() = shot("90_readmit") { Pushed { store.taleemerp.app.ui.admin.ReadmitForm(backSoon, "Hamza Tariq", "ANS-00142", {}, {}, {}) } }

    @Test @Config(qualifiers = "w320dp-h1900dp-xhdpi")
    fun readmit_form_large_text() = shot("90b_readmit_text_200", fontScale = 2f) {
        Pushed {
            store.taleemerp.app.ui.admin.ReadmitForm(
                backSoon.copy(draft = backSoon.draft.copy(number = "new", roll = "18"), errors = mapOf("roll_no" to "Roll number 18 is already used in this section.", "reason" to "Write the reason.")),
                "Hamza Tariq", "ANS-00142", {}, {}, {},
            )
        }
    }

    @Test @Config(qualifiers = "w360dp-h520dp-xhdpi")
    fun admission_of_someone_who_left() = shot("91_admission_was_here") {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            store.taleemerp.core.designsystem.ConfirmContent(
                "This student was here before", "Hamza Tariq (admission no. ANS-00142) was already a student here and left the school on 10 Dec 2026. Old unpaid fee: Rs 5,000.", "Open and re-admit", {}, {}, danger = false, cancel = "Go back",
            ) { store.taleemerp.core.designsystem.SoftButton(onClick = {}, modifier = Modifier.fillMaxWidth()) { androidx.compose.material3.Text("Another child: admit as new") } }
        }
    }

    /* ------------------------------------------------------------ Office pages */

    private val classes3 = listOf(store.taleemerp.core.network.ClassOption(1, "Class 1"), store.taleemerp.core.network.ClassOption(2, "Class 2"), store.taleemerp.core.network.ClassOption(3, "Class 3"))
    private val subjectsPage = store.taleemerp.app.ui.office.SubjectsPage(
        listOf(store.taleemerp.app.ui.office.Subject(1, "Biology", "BIO", classes = 1), store.taleemerp.app.ui.office.Subject(2, "English", "ENG", classes = 5), store.taleemerp.app.ui.office.Subject(3, "Islamiyat", "ISL", classes = 2), store.taleemerp.app.ui.office.Subject(4, "Computer Science", "CS", "both", true)),
        mapOf("theory" to "Theory", "practical" to "Practical", "both" to "Theory & practical"), store.taleemerp.app.ui.office.MayEdit(true, true, true),
    )

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun office_subjects() = shot("98_subjects") { Pushed { store.taleemerp.app.ui.office.SubjectsScreen(Resource(subjectsPage), {}, {}, {}) } }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun office_subject_form() = shot("98b_subject_form") { Pushed { store.taleemerp.app.ui.office.SubjectFormPage(store.taleemerp.app.ui.office.SubjectForm(2, "English", "ENG", errors = mapOf("code" to "The code has already been taken.")), subjectsPage, {}, {}, {}) } }

    @Test @Config(qualifiers = "w360dp-h900dp-xhdpi")
    fun office_timetable() = shot("99_office_timetable") {
        val bell = listOf("08:00" to "08:40", "08:40" to "09:20", "09:20" to "09:40", "09:40" to "10:20").mapIndexed { i, (a, b) -> store.taleemerp.app.ui.office.BellPeriod(i + 1L, "${i + 1}", a, b, i == 2) }
        val cells = listOf(store.taleemerp.app.ui.office.TimetableCell(1, 2, 1, "English", "Sana Malik", "4", "Class 1 A"), store.taleemerp.app.ui.office.TimetableCell(2, 2, 2, "Mathematics", "Imran Qureshi", null, "Class 1 A"), store.taleemerp.app.ui.office.TimetableCell(3, 2, 4, "Urdu", "Hina Shah", null, "Class 1 A"))
        val days = kotlinx.serialization.json.buildJsonObject { (1..6).forEach { put("$it", kotlinx.serialization.json.JsonPrimitive("d")) } }
        Pushed { store.taleemerp.app.ui.office.OfficeTimetableScreen(Resource(store.taleemerp.app.ui.office.TimetablePage(listOf(store.taleemerp.core.network.IdLabel(1, "Class 1 – A")), emptyList(), store.taleemerp.app.ui.office.TimetableFilters(1), bell, days, cells)), {}, {}, {}, {}, today = 2, now = 530) }
    }

    private val owed = store.taleemerp.app.ui.office.InvoiceRow(1, "INV-000231", "Monthly fee · December 2026", "2026-12-10", 3500.0, 500.0, 3000.0, "partial", true, store.taleemerp.app.ui.office.InvoiceStudent(1, "Ahmed Raza", "ANS-00012"), "Class 3 A")
    private val invoicesPage = store.taleemerp.app.ui.office.InvoicesPage(store.taleemerp.core.network.WebPage(total = 3), store.taleemerp.app.ui.office.InvoiceSums(37, 402000.0, 15250.0, 386750.0), classes3)
    private val invoiceRows = listOf(owed, store.taleemerp.app.ui.office.InvoiceRow(2, "INV-000232", "Monthly fee · December 2026", "2026-12-28", 5000.0, 0.0, 5000.0, student = store.taleemerp.app.ui.office.InvoiceStudent(2, "Sara Ali"), className = "Class 1 B"), store.taleemerp.app.ui.office.InvoiceRow(3, "INV-000190", "Exam fee", "2026-11-10", 800.0, 0.0, 800.0, overdue = true, student = store.taleemerp.app.ui.office.InvoiceStudent(3, "Bilal Hussain"), className = "Class 5 A"))

    @Test @Config(qualifiers = "w360dp-h900dp-xhdpi")
    fun office_invoices() = shot("100_invoices") { Pushed { store.taleemerp.app.ui.office.InvoicesScreen(store.taleemerp.app.ui.office.InvoicesState(page = invoicesPage, rows = invoiceRows), {}, {}, {}, {}, {}) } }

    @Test @Config(qualifiers = "w360dp-h900dp-xhdpi")
    fun office_invoice_dark() = shot("100b_invoice_dark", dark = true) {
        Pushed { store.taleemerp.app.ui.office.InvoiceScreen(owed, Resource(store.taleemerp.app.ui.office.InvoicePage(store.taleemerp.app.ui.office.InvoiceFacts(1, items = listOf(store.taleemerp.app.ui.office.InvoiceItem("Tuition fee", 3000.0), store.taleemerp.app.ui.office.InvoiceItem("Transport", 500.0))), listOf(store.taleemerp.app.ui.office.InvoicePayment("RCP-002201", "2026-12-12", 500.0)))), {}, {}) }
    }

    private val feesPage = store.taleemerp.app.ui.office.GeneratePage(store.taleemerp.core.network.IdName(1, "2026-27"), classes3, periodsDone = kotlinx.serialization.json.buildJsonObject { put("2026-12", kotlinx.serialization.json.JsonPrimitive(120)) })

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun office_generate() = shot("101_generate_fees") { Pushed { store.taleemerp.app.ui.office.GenerateFeesScreen(store.taleemerp.app.ui.office.GenerateState(feesPage, period = "2027-01", dueDate = "2027-01-10"), {}, {}, {}, {}, {}) } }

    @Test @Config(qualifiers = "w360dp-h840dp-xhdpi")
    fun office_generate_done() = shot("101b_generate_fees_done") { Pushed { store.taleemerp.app.ui.office.GenerateFeesScreen(store.taleemerp.app.ui.office.GenerateState(feesPage, period = "2026-12", dueDate = "2026-12-31", run = store.taleemerp.app.ui.office.FeeRun(1, status = "done", total = 124, processed = 124, created = 4, skipped = 120)), {}, {}, {}, {}, {}) } }

    private val smsPage = store.taleemerp.app.ui.office.ComposePage(classes3, listOf(store.taleemerp.app.ui.office.SmsTemplate(1, "School closed", "School is closed tomorrow.")), store.taleemerp.app.ui.office.SmsGateway("School phone"), true)

    @Test @Config(qualifiers = "w360dp-h840dp-xhdpi")
    fun office_sms() = shot("102_send_sms") { Pushed { store.taleemerp.app.ui.office.SendSmsScreen(store.taleemerp.app.ui.office.SmsState(smsPage, classes = setOf(2L), body = "School is closed tomorrow. {school_name}"), {}, {}, {}, {}, {}, {}, {}) } }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun office_sms_not_set_up() = shot("102b_send_sms_not_set_up") { Pushed { store.taleemerp.app.ui.office.SendSmsScreen(store.taleemerp.app.ui.office.SmsState(store.taleemerp.app.ui.office.ComposePage(classes3)), {}, {}, {}, {}, {}, {}, {}) } }

    @Test @Config(qualifiers = "w360dp-h840dp-xhdpi")
    fun office_passwords() = shot("103_password_requests") {
        Pushed { store.taleemerp.app.ui.office.PasswordRequestsScreen(store.taleemerp.app.ui.office.PasswordsState(listOf(store.taleemerp.app.ui.office.PasswordRequest(1, "Sana Malik", "Teacher", phone = "0301-2223334"), store.taleemerp.app.ui.office.PasswordRequest(2, "Tariq Mehmood", "Parent", "Hamza Tariq (Class 1 B)", phone = "0300-1112201", locked = true))), {}, {}, {}, {}) }
    }

    private val fresh = store.taleemerp.core.update.Release(400, "1.0.400", "https://example.com/a.apk", size = 5_600_000, notes = "Boxes like \"Edit subject\" open fully again.\nThe bottom bar shows the right colours while you scroll.")

    /** The floating card: the page under it stays where it is. */
    private fun update(name: String, state: store.taleemerp.core.update.UpdateState, dark: Boolean = false, fontScale: Float = 1f) = later(name, dark, 2_500, fontScale) { store.taleemerp.app.update.UpdatePopup(state, {}, {}, {}) }

    /** Home with something [over] it, as it is [after] so many milliseconds. */
    private fun later(name: String, dark: Boolean, after: Long, fontScale: Float = 1f, around: @Composable (@Composable () -> Unit) -> Unit = { it() }, over: @Composable () -> Unit = {}) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, fontScale)) {
                TaleemTheme(if (dark) ThemeMode.Dark else ThemeMode.Light) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                            around { adminFrame("home") { store.taleemerp.app.ui.admin.AdminHomeScreen(Resource(dash), "Ayesha Khan", null, {}, {}, schoolName = "Al-Noor Public School") } }
                            over()
                        }
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(after)
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test @Config(qualifiers = "w392dp-h860dp-xhdpi")
    fun update_new() = update("92_update_new", store.taleemerp.core.update.UpdateState.Available(fresh))

    @Test @Config(qualifiers = "w392dp-h860dp-xhdpi")
    fun update_new_dark() = update("92b_update_new_dark", store.taleemerp.core.update.UpdateState.Available(fresh), dark = true)

    @Test @Config(qualifiers = "w320dp-h800dp-xhdpi")
    fun update_new_large_text() = update("92c_update_new_text_200", store.taleemerp.core.update.UpdateState.Available(fresh), fontScale = 2f)

    @Test @Config(qualifiers = "w392dp-h860dp-xhdpi")
    fun update_downloading() = update("93_update_downloading", store.taleemerp.core.update.UpdateState.Downloading(fresh, 0.45f))

    @Test @Config(qualifiers = "w392dp-h860dp-xhdpi")
    fun update_ready() = update("94_update_ready", store.taleemerp.core.update.UpdateState.Ready(fresh, java.io.File("a.apk")))

    /** The bar and the page that makes room for it. */
    private fun net(name: String, state: store.taleemerp.app.net.NetState, dark: Boolean = false, after: Long = 1_200, fontScale: Float = 1f) = later(name, dark, after, fontScale, around = { page -> store.taleemerp.app.net.NetBar(state, Modifier.fillMaxSize(), page) })

    @Test @Config(qualifiers = "w392dp-h500dp-xhdpi")
    fun net_offline() = net("95_net_offline", store.taleemerp.app.net.NetState.Offline)

    @Test @Config(qualifiers = "w392dp-h500dp-xhdpi")
    fun net_offline_coming() = net("95b_net_offline_coming", store.taleemerp.app.net.NetState.Offline, after = 100)

    @Test @Config(qualifiers = "w320dp-h500dp-xhdpi")
    fun net_offline_large_text() = net("95c_net_offline_text_200", store.taleemerp.app.net.NetState.Offline, fontScale = 2f)

    /** The lamp at the moment it is switched on, and between two breaths. */
    @Test @Config(qualifiers = "w392dp-h860dp-xhdpi")
    fun lamp_coming_on() = later("30d_lamp_coming_on", dark = false, after = 60)

    @Test @Config(qualifiers = "w392dp-h860dp-xhdpi")
    fun lamp_breathing() = later("30e_lamp_breathing", dark = false, after = 2_300)

    @Test @Config(qualifiers = "w392dp-h500dp-xhdpi")
    fun net_slow() = net("96_net_slow", store.taleemerp.app.net.NetState.Slow)

    @Test @Config(qualifiers = "w392dp-h500dp-xhdpi")
    fun net_back() = net("97_net_back", store.taleemerp.app.net.NetState.Back)

    @Test @Config(qualifiers = "w392dp-h500dp-xhdpi")
    fun net_back_dark() = net("97b_net_back_dark", store.taleemerp.app.net.NetState.Back, dark = true)

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun admission_done() = shot("76_admission_done") {
        store.taleemerp.app.ui.admin.AdmissionScreen(
            store.taleemerp.app.ui.admin.AdmissionState(
                form = store.taleemerp.core.data.Resource(admissionForm),
                done = store.taleemerp.core.network.AdmittedStudent(7, "Hamza Tariq", "ADM-0142", "Class 1 B", 18),
            ),
            {}, {}, {}, { null }, {}, {}, {}, {}, {}, {}, {},
        )
    }

    private val noFeeActions = object : store.taleemerp.app.ui.admin.FeeActions {}
    private val family = store.taleemerp.core.network.CollectPage(
        family = listOf(
            store.taleemerp.core.network.FamilyChild(1, "Ahmed Raza", "ADM-0101", "Class 3 A", "active", listOf(
                store.taleemerp.core.network.OpenFeeInvoice(11, "INV-000231", "December 2026", "2026-12-10", 3000.0, 0.0, 0.0, 3000.0, true),
            )),
            store.taleemerp.core.network.FamilyChild(2, "Fatima Raza", "ADM-0102", "Class 1 B", "active", listOf(
                store.taleemerp.core.network.OpenFeeInvoice(12, "INV-000232", "December 2026", "2026-12-10", 2700.0, 1000.0, 0.0, 1700.0, true),
            )),
        ),
        guardian = store.taleemerp.core.network.GuardianRef("Raza Ahmed", "father"),
        methods = mapOf("cash" to "Cash", "bank" to "Bank transfer / deposit", "jazzcash" to "JazzCash", "easypaisa" to "Easypaisa"),
        can = store.taleemerp.core.network.CollectCan(discount = true),
    )

    /** One child, cash: what the office sees most of the day. */
    @Composable
    private fun CollectPicture(change: (store.taleemerp.app.ui.admin.CollectState) -> store.taleemerp.app.ui.admin.CollectState = { it }) = store.taleemerp.app.ui.admin.CollectFeeScreen(
        change(store.taleemerp.app.ui.admin.CollectState(studentId = 1, page = family.copy(family = family.family.take(1), can = store.taleemerp.core.network.CollectCan()), direct = true, paidOn = "2026-12-12", lines = mapOf(11L to store.taleemerp.app.ui.admin.LineInput("3000")))),
        noFeeActions, {}, {}, "Al-Noor Public School",
    )

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun fees_collect_one() = shot("80a_collect_one_child") { Pushed { CollectPicture() } }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi")
    fun fees_collect_one_smallPhone() = shot("80b_collect_small_phone") { Pushed { CollectPicture() } }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun fees_collect_largestText() = shot("80c_collect_text_200", fontScale = 2f) { Pushed { CollectPicture() } }

    @Test @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    fun fees_collect_dark_noAnswer() = shot("80d_collect_no_answer_dark", dark = true) {
        Pushed { CollectPicture { it.copy(error = "No internet connection. Check your mobile data or Wi-Fi and try again. We can't tell whether the payment arrived. Send it again as it is: the school counts it only once.") } }
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi")
    fun fees_collect_tooMuch() = shot("80f_collect_too_much") { Pushed { CollectPicture { it.copy(typed = "5000", over = 2000.0) } } }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun fees_collect_sending() = shot("80e_collect_sending") { Pushed { CollectPicture { it.copy(busy = true) } } }

    @Test @Config(qualifiers = "w360dp-h1400dp-xhdpi")
    fun fees_collect() = shot("80_collect_fee") {
        store.taleemerp.app.ui.admin.CollectFeeScreen(
            store.taleemerp.app.ui.admin.CollectState(studentId = 1, page = family, direct = true, method = "jazzcash", paidOn = "2026-12-12",
                lines = mapOf(11L to store.taleemerp.app.ui.admin.LineInput("3000"), 12L to store.taleemerp.app.ui.admin.LineInput("1700")),
                errors = mapOf("reference" to "Enter the transaction ID / cheque number.")),
            noFeeActions, {}, {},
        )
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun fees_received() = shot("81_fee_received") {
        store.taleemerp.app.ui.admin.CollectFeeScreen(
            store.taleemerp.app.ui.admin.CollectState(done = store.taleemerp.core.network.CollectedReceipt("RCP-000412", 4700.0, 0.0, 1, "Ahmed Raza", "2026-12-12", 0.0, "https://x/receipt.pdf"), doneStudentId = 1, doneMethod = "Cash"),
            noFeeActions, {}, {},
        )
    }

    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun fees_received_smallPhone_largestText() = shot("81b_fee_received_text_200", fontScale = 2f) {
        store.taleemerp.app.ui.admin.CollectFeeScreen(
            store.taleemerp.app.ui.admin.CollectState(done = store.taleemerp.core.network.CollectedReceipt("RCP-000412", 1235000.0, 0.0, 1, "Ahmed Raza", "2026-12-12", 3000.0, "https://x/receipt.pdf"), doneStudentId = 1, doneMethod = "JazzCash"),
            noFeeActions, {}, {},
        )
    }

    private val receipt = store.taleemerp.app.ui.admin.ReceiptView("RCP-000412", "Ahmed Raza", "ADM-0101", 4700.0, 300.0, "JazzCash", "77120", "2026-12-12", "Sana Riaz", balance = 3000.0, pdfUrl = "https://x/receipt.pdf")

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun receipt_page() = shot("82b_receipt") { Pushed { store.taleemerp.app.ui.admin.ReceiptPage(receipt, "Al-Noor Public School", noFeeActions, onRemind = {}) } }

    @Test @Config(qualifiers = "w360dp-h900dp-night-xhdpi")
    fun receipt_page_reversed_dark() = shot("82c_receipt_reversed_dark", dark = true) { Pushed { store.taleemerp.app.ui.admin.ReceiptPage(receipt.copy(reversed = true, reverseReason = "Wrong student", balance = null), "Al-Noor Public School", noFeeActions) } }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun fees_receipts() = shot("82_receipts") {
        val rows = listOf(
            store.taleemerp.core.network.PaymentRow(1, "RCP-000412", "RCP-000412", "2026-12-12", 4700.0, 0.0, "Cash", student = store.taleemerp.core.network.PaymentStudent(1, "Ahmed Raza", "ADM-0101")),
            store.taleemerp.core.network.PaymentRow(2, "RCP-000411", "RCP-000411", "2026-12-12", 2500.0, 0.0, "JazzCash", "77120", student = store.taleemerp.core.network.PaymentStudent(3, "Bilal Khan", "ADM-0107")),
            store.taleemerp.core.network.PaymentRow(3, "RCP-000410", "RCP-000410", "2026-12-12", 3000.0, 0.0, "Cash", status = "reversed", reverseReason = "Wrong student", student = store.taleemerp.core.network.PaymentStudent(4, "Sara Ali", "ADM-0110")),
        )
        store.taleemerp.app.ui.admin.ReceiptsScreen(
            store.taleemerp.app.ui.admin.ReceiptsState(page = store.taleemerp.core.network.PaymentsPage(store.taleemerp.core.network.WebPage(rows), store.taleemerp.core.network.PaymentTotals(7200.0, 0.0, 2), store.taleemerp.core.network.ReverseCan(true)), rows = rows),
            noFeeActions,
        )
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun fees_expenses() = shot("83_expenses") { Expenses() }

    @Test @Config(qualifiers = "w320dp-h1100dp-xhdpi")
    fun fees_expenses_smallPhone_largestText() = shot("83b_expenses_text_200", fontScale = 2f) { Expenses() }

    @Composable
    private fun Expenses() {
        val rows = listOf(
            store.taleemerp.core.network.ExpenseRow(1, "2026-12-11", 1500.0, "Stationery", "Ali Stationers", "Cash", by = "Sana Riaz"),
            store.taleemerp.core.network.ExpenseRow(2, "2026-12-10", 8200.0, "Electricity", "LESCO", "Bank transfer / deposit", description = "November bill", status = "pending", by = "Sana Riaz"),
        )
        store.taleemerp.app.ui.admin.ExpensesScreen(
            store.taleemerp.app.ui.admin.ExpensesState(page = store.taleemerp.core.network.ExpensesPage(
                store.taleemerp.core.network.WebPage(rows), store.taleemerp.core.network.ExpenseTotals(1500.0, 8200.0),
                listOf(store.taleemerp.core.network.CategoryTotal("Stationery", 1500.0)),
                can = store.taleemerp.core.network.ExpenseCan(create = true, approve = true),
            ), rows = rows),
            noFeeActions,
        )
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun staff_attendance() = shot("84_staff_attendance") {
        val staff = listOf(
            store.taleemerp.core.network.StaffDay(1, "Sana Riaz", "EMP-01", "Class teacher", true, "present", "07:55"),
            store.taleemerp.core.network.StaffDay(2, "Bilal Ahmed", "EMP-02", "Maths teacher", true, "late", "08:25"),
            store.taleemerp.core.network.StaffDay(3, "Asma Khan", "EMP-03", "English teacher", true, "leave"),
            store.taleemerp.core.network.StaffDay(4, "Rashid Ali", "EMP-07", "Guard", false, "absent"),
        )
        val page = store.taleemerp.core.network.StaffAttendancePage("2026-12-12", "2026-12-12", true, staff, mapOf("present" to "Present"), marked = true, canMark = true)
        store.taleemerp.app.ui.admin.StaffAttendanceScreen(
            store.taleemerp.app.ui.admin.StaffDayState(date = "2026-12-12", page = page, rows = staff.associateBy { it.id }),
            {}, { _, _ -> }, {}, {}, {},
        )
    }

    @Test @Config(qualifiers = "w360dp-h900dp-xhdpi")
    fun exam_results() = shot("85_exam_results") {
        val rows = listOf(
            store.taleemerp.core.network.ResultRow(1, 1, "Hira Batool", "ADM-0110", 4, "A", 182.0, 200.0, 91.0, "A+", "pass", 0, 1),
            store.taleemerp.core.network.ResultRow(2, 2, "Ahmed Raza", "ADM-0101", 1, "A", 160.0, 200.0, 80.0, "A+", "pass", 0, 2),
            store.taleemerp.core.network.ResultRow(3, 3, "Fatima Raza", "ADM-0102", 2, "B", 141.0, 200.0, 70.5, "A", "pass", 0, 3),
            store.taleemerp.core.network.ResultRow(4, 4, "Bilal Khan", "ADM-0107", 3, "A", 70.0, 200.0, 35.0, "F", "fail", 2, null),
        )
        store.taleemerp.app.ui.school.ExamResultsScreen(
            store.taleemerp.app.ui.school.ResultsState(examId = 1, page = store.taleemerp.core.network.ExamResultsPage(
                store.taleemerp.core.network.ResultExam(1, "Mid-term 2026"),
                listOf(store.taleemerp.core.network.IdName(1, "Class 3"), store.taleemerp.core.network.IdName(2, "Class 4")), 1, rows,
                store.taleemerp.core.network.ResultSummary(4, 3, 1, 0, 69.1, 91.0),
                store.taleemerp.core.network.ResultCan(calculate = true, publish = true),
            )),
            {}, {}, {}, {},
        )
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun loading_website_page() = shot("86_loading_website_page") {
        store.taleemerp.app.ui.web.InAppWebScreen("Generate fees", null, "taleemerp.net", {}, {})
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun loading_receipts() = shot("87_loading_receipts") {
        store.taleemerp.app.ui.admin.ReceiptsScreen(store.taleemerp.app.ui.admin.ReceiptsState(loading = true), noFeeActions)
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun loading_admission() = shot("88_loading_admission") {
        store.taleemerp.app.ui.admin.AdmissionScreen(
            store.taleemerp.app.ui.admin.AdmissionState(form = store.taleemerp.core.data.Resource(loading = true)),
            {}, {}, {}, { null }, {}, {}, {}, {}, {}, {}, {},
        )
    }

    /*
     * Pictures for the website's home page: the real screens on one phone size, with made-up sample data.
     * The app itself is in English; schools write notices, diary and messages in Urdu when they like.
     */

    private fun webShot(name: String, content: @Composable () -> Unit) = shot("web_$name", content = content)

    /** The same in the morning, whenever the tests run: the greeting fits a child who is at school. */
    private fun webShotMorning(name: String, content: @Composable () -> Unit) {
        val tz = store.taleemerp.core.util.Formats::class.java.getDeclaredField("tz").apply { isAccessible = true }.get(store.taleemerp.core.util.Formats) as java.util.TimeZone
        val before = tz.rawOffset
        try {
            tz.rawOffset = before + (9 - java.util.Calendar.getInstance(tz).get(java.util.Calendar.HOUR_OF_DAY)) * 3_600_000
            webShot(name, content)
        } finally {
            tz.rawOffset = before
        }
    }

    private val urduNotices = listOf(
        NoticeItem(1, "موسم سرما کی تعطیلات", "تمام والدین کو مطلع کیا جاتا ہے کہ اسکول 22 دسمبر سے 31 دسمبر تک بند رہے گا۔ کلاسیں یکم جنوری سے شروع ہوں گی۔", today, true),
        NoticeItem(2, "والدین اور اساتذہ کی ملاقات", "ہفتہ کو صبح 10 بجے تشریف لائیں اور اپنے بچے کی کارکردگی پر بات کریں۔", "2026-12-19"),
        NoticeItem(3, "Annual sports day", "Sports day is on Friday. Children should wear their sports uniform.", "2026-12-17"),
        NoticeItem(4, "فیس کی یاد دہانی", "براہ کرم دسمبر کی فیس 10 تاریخ تک جمع کروا دیں۔ شکریہ۔", "2026-12-05"),
    )
    private val urduChat = listOf(
        store.taleemerp.core.network.ChatMessage(1, 1, mine = true, body = "السلام علیکم مس، احمد کی طبیعت ٹھیک نہیں تھی، اس لیے ہوم ورک مکمل نہیں ہو سکا۔", at = "${today}T09:08:00+05:00"),
        store.taleemerp.core.network.ChatMessage(2, 5, body = "وعلیکم السلام۔ کوئی بات نہیں، پیر تک مکمل کروا دیں۔", at = "${today}T09:10:00+05:00"),
        store.taleemerp.core.network.ChatMessage(3, 1, mine = true, body = "جی بہتر، شکریہ۔ کیا ریاضی کا ٹیسٹ بھی پیر کو ہے؟", at = "${today}T09:12:00+05:00"),
        store.taleemerp.core.network.ChatMessage(4, 5, body = "جی نہیں، ٹیسٹ بدھ کو ہو گا۔ باب نمبر 4 تیار کروا دیں۔", at = "${today}T09:15:00+05:00"),
        store.taleemerp.core.network.ChatMessage(5, 5, body = "Exercise 4.2, questions 1 to 10.", at = "${today}T09:16:00+05:00"),
        store.taleemerp.core.network.ChatMessage(6, 1, mine = true, body = "ٹھیک ہے، ہم آج ہی شروع کر دیتے ہیں۔", at = "${today}T09:19:00+05:00"),
        store.taleemerp.core.network.ChatMessage(7, 5, body = "بہت خوب۔ احمد محنتی بچہ ہے۔", at = "${today}T09:21:00+05:00"),
        store.taleemerp.core.network.ChatMessage(8, 1, mine = true, body = "جزاک اللہ مس۔", at = "${today}T09:22:00+05:00"),
    )
    private val urduDiary = listOf(
        DiaryItem(1, today, "اردو", "نظم: برسات", "نظم کے پہلے دو بند زبانی یاد کریں اور مشکل الفاظ کے معنی کاپی میں لکھیں۔", "Sana Malik"),
        DiaryItem(2, today, "اسلامیات", null, "سبق نمبر 5 پڑھیں اور سوال نمبر 1 تا 4 کے جواب یاد کریں۔", "Hafiz Usman"),
        DiaryItem(3, today, "Mathematics", "Fractions", "Exercise 3.1 done in class. Revise page 34 at home.", "Imran Qureshi"),
        DiaryItem(4, "2026-12-09", "اردو", null, "املا کی مشق۔ دس الفاظ تین تین بار لکھیں۔", "Sana Malik"),
    )

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun web_owner() = webShotMorning("owner") { adminFrame("home") { store.taleemerp.app.ui.admin.AdminHomeScreen(Resource(dash), "Ayesha Khan", null, {}, {}, schoolName = "Al-Noor Public School") } }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun web_register() = webShot("register") {
        val names = listOf("Ahmed Raza", "Ayesha Khan", "Bilal Hussain", "Fatima Noor", "Hamza Ali", "Hira Batool", "Omar Farooq", "Sara Malik", "Zain Tariq")
        val sheet = store.taleemerp.core.network.RegisterSheet(date = today, section = store.taleemerp.core.network.IdLabel(11, "Class 5 – A"), students = names.mapIndexed { i, n -> store.taleemerp.core.network.RosterStudent(i + 1L, n, i + 1) })
        val marks = (1L..9L).associateWith { if (it == 4L) "absent" else if (it == 7L) "late" else "present" }
        teacherFrame("attendance") { Pushed { store.taleemerp.app.ui.teacher.RegisterScreen(Resource(sheet), marks, "", store.taleemerp.app.ui.teacher.SaveState(), null, true, {}, {}, { _, _ -> }, {}, {}, {}) } }
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun web_collect() = webShot("collect") { Pushed { CollectPicture() } }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun web_parent() = webShotMorning("parent") {
        val s = summary.copy(summary = summary.summary.copy(attendance = Totals(present = 19, absent = 1, total = 20, percent = 95.0, today = "present")))
        parentFrame("home") { ParentHome(Resource(s), {}, {}, {}, darkHeader, halfPastNine) }
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun web_results() = webShot("results") {
        val good = result.copy(obtained = 431.0, percentage = 86.2, positionClass = 2, subjects = listOf(
            SubjectMark("English", 100.0, 87.0, grade = "A", pass = true), SubjectMark("Mathematics", 100.0, 92.0, grade = "A+", pass = true), SubjectMark("Urdu", 100.0, 84.0, grade = "A", pass = true),
            SubjectMark("General Science", 100.0, 79.0, grade = "B", pass = true), SubjectMark("Islamiyat", 100.0, 89.0, grade = "A", pass = true)))
        parentFrame("results") { ResultsScreen(Resource(listOf(good, good.copy(examId = 2, exam = "Monthly test, September", date = "2026-09-28", percentage = 81.0))), {}, darkHeader, {}) }
    }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun web_timetable() = webShot("timetable") { parentFrame("timetable") { TimetableScreen(Resource(week), {}, header, today = 3, now = halfPastNine) } }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun web_notices_urdu() = webShot("notices_urdu") { parentFrame("notices") { store.taleemerp.app.ui.parent.NoticesScreen(Resource(urduNotices), {}, {}, header) } }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun web_diary_urdu() = webShot("diary_urdu") { parentFrame("diary") { DiaryScreen(Resource(urduDiary), false, {}, {}, {}, header) } }

    @Test @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun web_chat_urdu() = webShot("chat_urdu") {
        Pushed { store.taleemerp.app.ui.chat.ConversationScreen(store.taleemerp.app.ui.chat.ConversationUi(1, chatThreads[0], urduChat, loading = false, draft = ""), {}, {}, {}) }
    }
}
