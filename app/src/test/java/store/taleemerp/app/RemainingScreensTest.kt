package store.taleemerp.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.app.ui.admin.NoticeEditor
import store.taleemerp.app.ui.admin.NoticeForm
import store.taleemerp.app.ui.admin.StaffScreen
import store.taleemerp.app.ui.chat.ChatListScreen
import store.taleemerp.app.ui.chat.ChatListUi
import store.taleemerp.app.ui.chat.ConversationScreen
import store.taleemerp.app.ui.chat.ConversationUi
import store.taleemerp.app.ui.chat.NewChat
import store.taleemerp.app.ui.chat.NewChatUi
import store.taleemerp.app.ui.home.HomeUi
import store.taleemerp.app.ui.home.LocalSchoolNote
import store.taleemerp.app.ui.home.homeHeader
import store.taleemerp.app.ui.home.schoolNote
import store.taleemerp.app.ui.motion.OpenOver
import store.taleemerp.app.ui.notifications.NotificationsContent
import store.taleemerp.app.ui.notifications.PushProblem
import store.taleemerp.app.ui.parent.HeroFrame
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.password.ChangePasswordForm
import store.taleemerp.app.ui.password.PasswordState
import store.taleemerp.app.ui.profile.ProfileActions
import store.taleemerp.app.ui.profile.ProfileContent
import store.taleemerp.app.ui.school.CalendarScreen
import store.taleemerp.app.ui.school.ClassAverages
import store.taleemerp.app.ui.school.ClassesScreen
import store.taleemerp.app.ui.school.DayPercent
import store.taleemerp.app.ui.school.ExamResultsScreen
import store.taleemerp.app.ui.school.IssueForm
import store.taleemerp.app.ui.school.IssueUi
import store.taleemerp.app.ui.school.LeaveForm
import store.taleemerp.app.ui.school.LeaveFormPage
import store.taleemerp.app.ui.school.LeaveScreen
import store.taleemerp.app.ui.school.LibraryDeskScreen
import store.taleemerp.app.ui.school.ReportsScreen
import store.taleemerp.app.ui.school.ResultsState
import store.taleemerp.app.ui.school.Saving
import store.taleemerp.app.ui.school.classAverages
import store.taleemerp.app.ui.school.dayPercents
import store.taleemerp.core.data.Account
import store.taleemerp.core.data.NoticeDraft
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.MonthAmount
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.network.Borrower
import store.taleemerp.core.network.ChatContact
import store.taleemerp.core.network.ChatContactPerson
import store.taleemerp.core.network.ChatContactStudent
import store.taleemerp.core.network.ChatMessage
import store.taleemerp.core.network.ChatPerson
import store.taleemerp.core.network.ChatThread
import store.taleemerp.core.network.ClassRow
import store.taleemerp.core.network.ClassesPage
import store.taleemerp.core.network.Device
import store.taleemerp.core.network.EventItem
import store.taleemerp.core.network.EventsPage
import store.taleemerp.core.network.ExamResultsPage
import store.taleemerp.core.network.IdName
import store.taleemerp.core.network.LaravelPage
import store.taleemerp.core.network.LeaveCan
import store.taleemerp.core.network.LeaveEmployee
import store.taleemerp.core.network.LeaveItem
import store.taleemerp.core.network.LeavePage
import store.taleemerp.core.network.LeaveTypeRow
import store.taleemerp.core.network.LibraryBookRow
import store.taleemerp.core.network.LibraryCan
import store.taleemerp.core.network.LibraryIssueRow
import store.taleemerp.core.network.LibraryPage
import store.taleemerp.core.network.LibraryStats
import store.taleemerp.core.network.Me
import store.taleemerp.core.network.MeSchool
import store.taleemerp.core.network.MeUser
import store.taleemerp.core.network.NoticesBoard
import store.taleemerp.core.network.NotificationItem
import store.taleemerp.core.network.ReminderTimes
import store.taleemerp.core.network.ReportGroup
import store.taleemerp.core.network.ReportLink
import store.taleemerp.core.network.ReportMeta
import store.taleemerp.core.network.ReportPage
import store.taleemerp.core.network.ReportResult
import store.taleemerp.core.network.ReportsIndex
import store.taleemerp.core.network.ResultCan
import store.taleemerp.core.network.ResultExam
import store.taleemerp.core.network.ResultRow
import store.taleemerp.core.network.ResultSummary
import store.taleemerp.core.network.SectionRow
import store.taleemerp.core.network.StaffRow
import store.taleemerp.core.network.Subscription
import store.taleemerp.core.network.ValueLabel
import store.taleemerp.core.util.Formats

/** Pictures of the last screens that got the new look, and what a tap on them does. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class RemainingScreensTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(dark: Boolean = false, text: Float = 1f, content: @Composable () -> Unit) = compose.setContent {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, text)) {
            TaleemTheme(if (dark) ThemeMode.Dark else ThemeMode.Light) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } }
        }
    }

    private fun picture(name: String) {
        compose.assertAmountsWhole(name)
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    private fun shot(name: String, dark: Boolean = false, text: Float = 1f, content: @Composable () -> Unit) {
        show(dark, text) { OpenOver("screen", {}, Modifier.fillMaxSize(), under = {}) { content() } }
        picture(name)
    }

    private val today = Formats.today()
    private fun name(i: Int) = listOf("Ahmed Raza", "Muhammad Abdullah Siddiqui", "Fatima Noor", "Bilal Khan", "Hira Batool", "Sana Malik")[i % 6]

    /* ------------------------------------------------------------ Profile */

    private val parent = Me(MeUser(1, "Muhammad Raza", "parent", roleLabel = "Parent", phone = "0300 1112233"), MeSchool("al-noor", "Al-Noor Public School"), reminders = ReminderTimes(evening = true, morning = true))
    private val accounts = listOf(
        Account("al-noor:1", "al-noor", "Al-Noor Public School", userId = 1, userName = "Muhammad Raza", roleLabel = "Parent", encryptedToken = ""),
        Account("iqra:9", "iqra", "Iqra Academy, Gulshan-e-Iqbal", userId = 9, userName = "Muhammad Raza", roleLabel = "Parent", encryptedToken = ""),
    )
    private val phones = HomeUi(devices = listOf(Device(1, "This phone", "Infinix Hot 40", "Android 14", "1.0.210", current = true, push = true), Device(2, "Old phone", "Samsung Galaxy A04s", "Android 12", "1.0.180")))

    @Composable
    private fun Profile(problem: PushProblem? = null, actions: ProfileActions = object : ProfileActions {}) = ProfileContent(parent, phones, ThemeMode.System, accounts, "al-noor:1", problem, actions, "Check for updates")

    @Test @Config(qualifiers = "w360dp-h1300dp-xhdpi") fun profile() = shot("R01_profile") { Profile() }
    @Test fun profileDark() = shot("R02_profile_dark", dark = true) { Profile(PushProblem.PermissionOff) }
    @Test @Config(qualifiers = "w320dp-h1900dp-xhdpi") fun profileLargeText() = shot("R03_profile_text_200", text = 2f) { Profile(PushProblem.PermissionOff) }
    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi") fun profileTablet() = shot("R04_profile_tablet") { Profile() }

    @Test @Config(qualifiers = "w360dp-h1300dp-xhdpi")
    fun a_phone_is_signed_out_and_the_person_logs_out_only_after_a_question() {
        val done = mutableListOf<String>()
        show { Profile(actions = object : ProfileActions {
            override fun signOutPhone(id: Long) { done += "phone $id" }
            override fun signOut() { done += "me" }
            override fun switchTo(account: String) { done += account }
        }) }
        compose.onNodeWithText("Sign out").performClick()
        assertEquals(emptyList<String>(), done)
        compose.onAllNodesWithText("Sign out")[1].performClick()
        assertEquals(listOf("phone 2"), done)
        compose.onNodeWithText("Log out").performClick()
        assertEquals(listOf("phone 2"), done)
        compose.onAllNodesWithText("Log out")[1].performClick()
        compose.onNodeWithText("Iqra Academy, Gulshan-e-Iqbal").performClick()
        assertEquals(listOf("phone 2", "me", "iqra:9"), done)
    }

    @Test fun password() = shot("R05_password") { ChangePasswordForm(PasswordState("old", "short", "", fieldErrors = mapOf("password" to "Use at least 8 characters, with letters and numbers.")), false, { _, _, _ -> }, {}, {}) }
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi") fun firstPassword() = shot("R06_first_password_dark_text_200", dark = true, text = 2f) { ChangePasswordForm(PasswordState(), true, { _, _, _ -> }, {}, {}) }

    /* ------------------------------------------------------------ Alerts and notices */

    private val notes = listOf(
        NotificationItem(1, "homework", "Homework returned: Exercise 4.2", "Question 6 is wrong. Please redo it.", createdAt = "${today}T09:55:00+05:00"),
        NotificationItem(2, "diary", "Diary: Mathematics", "Exercise 3.1 done in class. Revise page 34.", createdAt = "${today}T08:00:00+05:00"),
        NotificationItem(3, "fees", "Fee bill for January", "Rs 3,750 is due on 10 January.", read = true, createdAt = "${Formats.addDays(today, -1)}T10:20:00+05:00"),
        NotificationItem(4, "attendance", "Ahmed is absent today", null, read = true, createdAt = "2026-11-08T08:40:00+05:00"),
        NotificationItem(5, "diary", "Diary: English", "Learn the poem.", read = true, createdAt = "2026-11-08T07:40:00+05:00"),
    )

    @Test
    fun notifications_can_be_narrowed_to_one_kind() {
        var asked = 0
        show { OpenOver("screen", {}, Modifier.fillMaxSize(), under = {}) { NotificationsContent(Resource(notes), true, null, {}, { asked++ }, {}, {}) } }
        picture("R10_notifications")
        compose.waitForIdle()
        val before = asked
        compose.onNodeWithText("Diary").performClick()
        compose.onNodeWithText("Diary: Mathematics").assertIsDisplayed()
        compose.onNodeWithText("Diary: English").assertIsDisplayed()
        compose.onNodeWithText("Fee bill for January").assertDoesNotExist()
        assertEquals("with one kind chosen older ones come only on a tap", before, asked)
        compose.onNodeWithText("Show older").performClick()
        assertEquals(before + 1, asked)
    }

    @Test @Config(qualifiers = "w320dp-h900dp-xhdpi") fun notificationsLargeText() = shot("R11_notifications_text_200", text = 2f) { NotificationsContent(Resource(notes), false, PushProblem.PermissionOff, {}, {}, {}, {}) }

    private val board = NoticesBoard(audiences = listOf(ValueLabel("everyone", "Everyone"), ValueLabel("classes", "Selected classes")), classes = (1..6).map { IdName(it.toLong(), "Class $it") }, today = today)
    @Test fun notice() = shot("R12_write_notice") { NoticeForm(NoticeEditor(NoticeDraft(title = "Winter vacation", body = "School will stay closed from 22 December to 1 January.", audience = "classes", classIds = setOf(1L, 3L), publishOn = today)), board, {}, {}) }
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi") fun noticeLargeText() = shot("R13_write_notice_text_200", text = 2f) { NoticeForm(NoticeEditor(NoticeDraft(publishOn = today)), board, {}, {}) }

    @Test
    fun a_tap_on_somebody_of_the_staff_shows_how_to_reach_them() {
        show { OpenOver("screen", {}, Modifier.fillMaxSize(), under = {}) { StaffScreen(Resource((0..5).map { StaffRow(it.toLong(), name(it), "EMP-0$it", "Teacher", "Science".takeIf { _ -> it % 2 == 0 }, "0300-111220$it", listOf("present", "absent", "late", "leave", "half_day", null)[it]) })) {} } }
        compose.onNodeWithText("Call").assertDoesNotExist()
        compose.onNodeWithText("Fatima Noor").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Employee no.\u00A0EMP-02", substring = true).assertIsDisplayed()
        picture("R14_staff_opened")
    }

    /* ------------------------------------------------------------ Chat */

    private val sana = ChatThread(1, ChatPerson(11, "Ahmed Raza"), ChatPerson(1, "Muhammad Raza"), ChatPerson(5, "Sana Malik"), with = "Sana Malik", lastMessageAt = "${today}T13:55:00+05:00", lastPreview = "Thank you. See you on Monday.", unread = 2, canSend = true)
    private val talk = listOf(
        ChatMessage(1, 5, body = "Assalam o Alaikum. Ahmed did not bring his English copy.", at = "${Formats.addDays(today, -1)}T13:50:00+05:00"),
        ChatMessage(2, 5, body = "Please send it tomorrow.", at = "${Formats.addDays(today, -1)}T13:51:00+05:00"),
        ChatMessage(3, 1, mine = true, body = "Walaikum Assalam. He was not well, he will bring it.", at = "${today}T09:41:00+05:00"),
        ChatMessage(4, 5, body = "Thank you. See you on Monday.", at = "${today}T13:55:00+05:00"),
    )

    @Test fun chat() = shot("R20_chat") { ConversationScreen(ConversationUi(1, sana, talk, loading = false), {}, {}, {}) }
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi") fun chatLargeText() = shot("R21_chat_text_200", text = 2f) { ConversationScreen(ConversationUi(1, sana, talk, loading = false), {}, {}, {}) }
    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi") fun chatTablet() = shot("R22_chat_tablet_dark", dark = true) { ConversationScreen(ConversationUi(1, sana, talk, loading = false, draft = "Ji"), {}, {}, {}) }
    @Test fun allChatsDark() = shot("R23_all_chats_dark", dark = true) {
        ChatListScreen(ChatListUi((1..9).map { sana.copy(id = it.toLong(), with = name(it).takeIf { _ -> it % 3 != 0 }, unread = if (it < 3) it * 60 else 0, mine = it % 3 != 0) }, loading = false, canMonitor = true, canStart = true, all = true, more = true), "staff", {}, {}, {}, {}, {})
    }
    @Test @Config(qualifiers = "w320dp-h900dp-xhdpi") fun chatsLargeText() = shot("R24_chats_text_200", text = 2f) { ChatListScreen(ChatListUi(listOf(sana, sana.copy(id = 2, with = "Imran Qureshi", unread = 0)), loading = false, canStart = true, schoolCanRead = true), "parent", {}, {}, {}, {}, {}) }
    @Test fun newChatFamily() = shot("R25_new_chat_family") {
        NewChat(NewChatUi(contacts = listOf(ChatContact(ChatContactStudent(11, "Ahmed Raza", "Class 5 A"), listOf(ChatContactPerson(5, "Sana Malik", "class teacher"), ChatContactPerson(6, "Imran Qureshi", "teacher"))), ChatContact(ChatContactStudent(12, "Sara Raza", "Class 2 B"), listOf(ChatContactPerson(7, "Nadia Aslam", "class teacher"))))), "parent", {}, { _, _ -> })
    }
    @Test fun newChatTeacher() = shot("R26_new_chat_teacher_dark", dark = true) {
        NewChat(NewChatUi(contacts = (1..5).map { ChatContact(ChatContactStudent(it.toLong(), name(it), "Class 5 A"), if (it == 4) emptyList() else listOf(ChatContactPerson(it * 10L, "Father of ${name(it).substringBefore(' ')}", "father"))) }), "teacher", {}, { _, _ -> })
    }

    /* ------------------------------------------------------------ School */

    private val types = listOf(LeaveTypeRow(1, "Casual leave"), LeaveTypeRow(2, "Sick leave"), LeaveTypeRow(3, "Without pay", isPaid = false))
    @Test fun leaveForm() = shot("R30_leave_form") { LeaveFormPage(LeaveForm(1, today, today, reason = "", save = Saving(error = "Write the reason.")), LeavePage(types = types), {}, {}) }
    @Test @Config(qualifiers = "w320dp-h640dp-xhdpi") fun leaveFormLargeText() = shot("R31_leave_form_dark_text_200", dark = true, text = 2f) { LeaveFormPage(LeaveForm(3, today, today, halfDay = true, reason = "Fever"), LeavePage(types = types), {}, {}) }

    private val waiting = LeavePage(
        listOf(LeaveItem(1, LeaveEmployee(1, "Sana Malik"), "Casual leave", "2026-12-28", "2026-12-30", 3.0, reason = "Wedding in the family", status = "pending"), LeaveItem(2, LeaveEmployee(2, "Imran Qureshi"), "Sick leave", "2026-12-01", "2026-12-01", 0.5, halfDay = true, status = "rejected", decidedBy = "Ayesha Khan", decisionNote = "Exams are on this day.")),
        1, types, can = LeaveCan(approve = true),
    )

    @Test @Config(qualifiers = "w320dp-h1000dp-xhdpi") fun leaveLargeText() = shot("R32_leave_text_200", text = 2f) { LeaveScreen(Resource(waiting), null, {}, {}, { _, _, _ -> }, {}) }

    @Test
    fun leave_is_rejected_only_with_a_reason() {
        val answers = mutableListOf<String>()
        show { LeaveScreen(Resource(waiting), null, {}, {}, { id, yes, why -> answers += "$id $yes $why" }, {}) }
        compose.onNodeWithText("Approve").performClick()
        compose.onNodeWithText("Reject").performClick()
        compose.onNodeWithText("Reject this leave?").assertIsDisplayed()
        compose.onAllNodesWithText("Reject")[1].performClick()
        assertEquals("nothing without a reason", listOf("1 true null"), answers)
    }

    private val library = LibraryPage(
        LaravelPage((1..3).map { LibraryBookRow(it.toLong(), "Oxford Mathematics Part $it", "S. Ahmed", "A-10$it", 5, 2, if (it == 3) 0 else 3) }, lastPage = 4, total = 96),
        listOf(LibraryIssueRow(1, "Bang-e-Dra", "Ahmed Raza, Class 5 A", issuedOn = "2026-12-01", dueOn = "2026-12-15", overdue = true, fine = 45.0), LibraryIssueRow(2, "Oxford Atlas", "Sana Malik", issuedOn = "2026-12-20", dueOn = "2027-01-03")),
        LibraryStats(96, 410, 37, 4), LibraryCan(issue = true), today,
    )
    @Test @Config(qualifiers = "w360dp-h900dp-xhdpi") fun libraryDark() = shot("R33_library_dark", dark = true) { LibraryDeskScreen(Resource(library), "", null, {}, {}, {}, {}, setOf(2)) }
    @Test @Config(qualifiers = "w320dp-h1100dp-xhdpi") fun libraryLargeText() = shot("R34_library_text_200", text = 2f) { LibraryDeskScreen(Resource(library), "", null, {}, {}, {}, {}) }
    @Test fun giveOut() = shot("R35_give_out_a_book") { IssueForm(IssueUi(library.books.data[0], "sa", listOf(Borrower("employee", 1, "Sana Malik", "Teacher"), Borrower("student", 2, "Sara Raza", "Class 2 B, ADM-0031")), due = "2027-01-07"), {}, {}, {}, {}) }

    @Test fun calendar() = shot("R36_calendar") {
        CalendarScreen(Resource(EventsPage("2026-12", listOf(EventItem(1, "Parent-teacher meeting", "ptm", "Meet the class teacher about first-term results.", "2026-12-19", "2026-12-19", "09:00", "12:00", "School hall"), EventItem(3, "Winter vacation", "holiday", null, "2026-12-22", "2026-12-31"), EventItem(4, "Sports day", "sports", null, "2026-12-12", "2026-12-12", location = "Ground")), mapOf("holiday" to "Holiday", "ptm" to "PTM", "sports" to "Sports"), today)), "2026-12", {}, {})
    }
    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi") fun classesTablet() = shot("R37_classes_tablet") { ClassesScreen(Resource(ClassesPage((1..4).map { c -> ClassRow(c.toLong(), "Class $c", sections = listOf(SectionRow(c * 10L, "A", "$c", 40, name(c)), SectionRow(c * 10L + 1, "B"))) }))) {} }

    private val exam = ExamResultsPage(
        ResultExam(1, "Mid-term examination 2026"), listOf(IdName(1, "Class 3"), IdName(2, "Class 4")), 1,
        listOf(ResultRow(1, 1, "Hira Batool", "ADM-0110", 4, "A", 182.0, 200.0, 91.0, "A+", "pass", 0, 1), ResultRow(4, 4, "Bilal Khan", "ADM-0107", 3, "A", 70.0, 200.0, 35.0, "F", "fail", 2, null)),
        ResultSummary(4, 3, 1, 1, 69.1, 91.0, "2026-12-12T10:00:00+05:00"), ResultCan(calculate = true, publish = true),
    )
    @Test fun resultsDark() = shot("R38_results_dark", dark = true) { ExamResultsScreen(ResultsState(1, exam), {}, {}, {}, {}) }
    @Test @Config(qualifiers = "w320dp-h900dp-xhdpi") fun resultsLargeText() = shot("R39_results_text_200", text = 2f) { ExamResultsScreen(ResultsState(1, exam), {}, {}, {}, {}) }
    @Test fun noResults() = shot("R40_no_results") { ExamResultsScreen(ResultsState(1, exam.copy(results = emptyList(), summary = ResultSummary())), {}, {}, {}, {}) }

    private val index = ReportsIndex(listOf(
        ReportGroup("attendance", "Attendance", listOf(ReportLink("attendance-daily", "Daily attendance summary", "Present, absent, late and leave for each school day."), ReportLink("attendance-low", "Low attendance"))),
        ReportGroup("fees", "Fees", listOf(ReportLink("fee-collection", "Fee collection"))), ReportGroup("exams", "Examinations", listOf(ReportLink("exam-class-summary", "Exam result summary"))),
    ))
    private val fees = Resource(listOf(980000.0, 1040000.0, 1115000.0, 1090000.0, 1180000.0, 1235000.0).mapIndexed { i, a -> MonthAmount("2026-%02d".format(7 + i), a) })
    private val days = Resource(listOf(91.0, 88.5, 94.0, 92.0, 93.0).mapIndexed { i, p -> DayPercent("2026-12-${17 + i}", p) })
    private val averages = Resource(ClassAverages("Mid-term 2026", (5..8).map { "Class $it" to 90.0 - it * 2.5 }))

    @Test @Config(qualifiers = "w360dp-h1400dp-xhdpi") fun reports() = shot("R41_reports") { ReportsScreen(Resource(index), {}, {}, fees, days, averages) }
    @Test fun reportsDark() = shot("R42_reports_dark", dark = true) { ReportsScreen(Resource(index), {}, {}, fees, Resource(loading = true), averages) }
    @Test @Config(qualifiers = "w320dp-h1500dp-xhdpi") fun reportsLargeText() = shot("R43_reports_text_200", text = 2f) { ReportsScreen(Resource(index), {}, {}, fees, days, averages) }

    @Test
    fun a_picture_is_not_shown_to_somebody_who_may_not_see_its_report() {
        show { ReportsScreen(Resource(ReportsIndex(index.groups.take(1))), {}, {}, fees, days, averages) }
        compose.onNodeWithText("Fees received").assertDoesNotExist()
        compose.onNodeWithText("Class averages").assertDoesNotExist()
        compose.onNodeWithText("93%").assertDoesNotExist() // the bar speaks as "Mon: 93%"
        compose.onNodeWithContentDescription("${Formats.dayShort("2026-12-21")}: 93%").assertIsDisplayed()
    }

    @Test
    fun the_pictures_read_only_what_the_server_sent() {
        fun page(vararg rows: Map<String, JsonPrimitive>, note: String? = null) = ReportPage(ReportMeta("x", "X"), ReportResult(rows = rows.map { r -> buildJsonObject { r.forEach { (k, v) -> put(k, v) } } }, note = note))
        val sent = (1..7).map { mapOf("date" to JsonPrimitive("2026-12-0$it"), "percent" to JsonPrimitive(if (it == 5) null as Double? else 90.0 + it)) }
        assertEquals("the last five days with a number", listOf("2026-12-02", "2026-12-03", "2026-12-04", "2026-12-06", "2026-12-07"), dayPercents(page(*sent.toTypedArray())).map { it.date })
        val a = classAverages(page(mapOf("class" to JsonPrimitive("Class 1"), "average" to JsonPrimitive(71.4)), mapOf("class" to JsonPrimitive("Class 2"), "average" to JsonPrimitive(null as Double?)), note = "First term (not published)"))
        assertEquals(ClassAverages("First term (not published)", listOf("Class 1" to 71.4)), a)
    }

    /* ------------------------------------------------------------ The school's plan */

    @Test
    fun only_who_pays_the_plan_is_told_about_it() {
        fun me(owner: Boolean, s: Subscription, type: String = "staff", can: List<String> = emptyList()) = Me(MeUser(1, "A", type, isOwner = owner), MeSchool("x", "X"), can, subscription = s)
        val soon = Subscription("active", expiring = true, daysLeft = 5)
        assertEquals("Your plan ends in 5 days. Renew on the website to keep every feature.", schoolNote(me(true, soon), null))
        assertEquals("Your plan ends tomorrow. Renew on the website to keep every feature.", schoolNote(me(true, soon.copy(daysLeft = 1)), null))
        assertNull("not the teacher's business", schoolNote(me(false, soon), null))
        assertNull("nor when it has ended", schoolNote(me(false, Subscription("grace")), "Closed."))
        assertNull("least of all the parents'", schoolNote(me(false, Subscription("grace"), "parent", listOf("billing.view")), "Closed."))
        val ended = "Your subscription has ended. You can view information but not change it. Renew on the website to go on."
        assertEquals(ended, schoolNote(me(true, Subscription("grace")), null))
        assertEquals(ended, schoolNote(me(false, Subscription("grace"), can = listOf("billing.view")), null))
        assertEquals("Closed.", schoolNote(me(true, Subscription("grace")), "Closed."))
        assertNull(schoolNote(null, "Closed."))
        assertNull(schoolNote(me(true, Subscription()), null))
    }

    @Test fun planNote() = shot("R50_plan_note") {
        CompositionLocalProvider(LocalSchoolNote provides "Your plan ends in 5 days. Renew on the website to keep every feature.") {
            HeroFrame("Home", Resource(Unit), {}, header = homeHeader(), hero = {}) { part("a", gap = androidx.compose.ui.unit.Dp(0f)) { store.taleemerp.core.designsystem.TCard { androidx.compose.material3.Text("The first card of the home") } } }
        }
    }
}
