package store.taleemerp.app.navigation

/**
 * Builds the app's menu for the signed-in person from what the server says
 * they may do (permissions + the school's plan modules). Nothing here grants
 * access — the server checks every request again.
 *
 * [phase] tells which update brings that screen fully into the app; until
 * then it opens a clear "coming to the app" screen with a link to the website.
 */
data class NavItem(val key: String, val label: String, val phase: Int, val webPath: String)

enum class Layout { Parent, Student, Teacher, Admin }

object RoleNav {
    private val adminSignals = listOf("students.create", "fees.view", "employees.view", "settings.view", "reports.view", "users.view")

    fun layout(userType: String, isOwner: Boolean, permissions: Collection<String>): Layout = when {
        userType == "parent" -> Layout.Parent
        userType == "student" -> Layout.Student
        isOwner || permissions.any { it in adminSignals } -> Layout.Admin
        else -> Layout.Teacher
    }

    /** All menu items for this person, in order. "home" is always first and "profile" always last. */
    fun items(userType: String, isOwner: Boolean, permissions: Collection<String>, modules: Collection<String>, chat: Boolean = false): List<NavItem> {
        val has = { list: List<String> -> isOwner || list.any { it in permissions } }
        val mod = { m: String -> m in modules }
        val all = when (layout(userType, isOwner, permissions)) {
            Layout.Parent -> listOfNotNull(
                NavItem("home", "Home", 2, "portal"),
                NavItem("diary", "Diary", 2, "portal/diary"),
                NavItem("homework", "Homework", 2, "portal/homework").takeIf { mod("homework") },
                NavItem("attendance", "Attendance", 2, "portal/attendance"),
                NavItem("results", "Results", 2, "portal/results").takeIf { mod("exams") },
                NavItem("fees", "Fees", 2, "portal/fees").takeIf { mod("fees") },
                NavItem("timetable", "Timetable", 2, "portal/timetable"),
                NavItem("notices", "Notices", 2, "portal/notices").takeIf { mod("communication") },
                NavItem("calendar", "Calendar", 9, "portal").takeIf { mod("events") },
                NavItem("library", "Library", 9, "portal").takeIf { mod("library") },
            )
            Layout.Student -> listOfNotNull(
                NavItem("home", "Home", 2, "portal"),
                NavItem("diary", "Diary", 2, "portal/diary"),
                NavItem("homework", "Homework", 2, "portal/homework").takeIf { mod("homework") },
                NavItem("timetable", "Timetable", 2, "portal/timetable"),
                NavItem("attendance", "Attendance", 2, "portal/attendance"),
                NavItem("results", "Results", 2, "portal/results").takeIf { mod("exams") },
                NavItem("notices", "Notices", 2, "portal/notices").takeIf { mod("communication") },
                NavItem("calendar", "Calendar", 9, "portal").takeIf { mod("events") },
                NavItem("library", "Library", 9, "portal").takeIf { mod("library") },
            )
            Layout.Teacher -> listOfNotNull(
                NavItem("home", "Dashboard", 1, "dashboard"),
                NavItem("classes", "My classes", 6, "academics/timetable").takeIf { has(listOf("timetable.view", "attendance.mark")) },
                NavItem("attendance", "Attendance", 6, "attendance").takeIf { has(listOf("attendance.mark", "attendance.mark_all", "attendance.view")) },
                NavItem("diary", "Diary", 6, "diary").takeIf { has(listOf("diary.create", "diary.view")) },
                NavItem("homework", "Homework", 6, "homework").takeIf { mod("homework") && has(listOf("homework.create", "homework.view")) },
                NavItem("students", "Students", 9, "students").takeIf { has(listOf("students.view")) },
                NavItem("marks", "Marks", 9, "exams").takeIf { mod("exams") && has(listOf("marks.enter", "marks.enter_all")) },
                NavItem("notices", "Notices", 9, "notices").takeIf { mod("communication") && has(listOf("notices.view", "notices.create")) },
                NavItem("leave", "Leave", 9, "leave").takeIf { mod("payroll") && has(listOf("leave.apply", "leave.view", "leave.approve")) },
                NavItem("calendar", "Calendar", 9, "calendar").takeIf { mod("events") && has(listOf("events.view", "events.create")) },
                NavItem("library", "Library", 9, "library").takeIf { mod("library") && has(listOf("library.view", "library.issue")) },
            )
            Layout.Admin -> listOfNotNull(
                NavItem("home", "Dashboard", 7, "dashboard"),
                NavItem("students", "Students", 7, "students").takeIf { has(listOf("students.view")) },
                NavItem("attendance", "Attendance", 7, "attendance").takeIf { has(listOf("attendance.view", "attendance.mark", "attendance.mark_all")) },
                NavItem("fees", "Fees", 7, "fees/collect").takeIf { mod("fees") && has(listOf("fees.view", "fees.collect", "fees.reports")) },
                NavItem("staff", "Staff", 7, "staff").takeIf { has(listOf("employees.view")) },
                NavItem("notices", "Notices", 7, "notices").takeIf { mod("communication") && has(listOf("notices.view", "notices.create")) },
                NavItem("academics", "Academics", 9, "academics/classes").takeIf { has(listOf("classes.view", "sessions.view", "subjects.view")) },
                NavItem("exams", "Exams", 9, "exams").takeIf { mod("exams") && has(listOf("exams.view", "results.calculate")) },
                NavItem("reports", "Reports", 9, "reports").takeIf { has(listOf("reports.view", "fees.reports", "attendance.reports")) },
                NavItem("leave", "Leave", 9, "leave").takeIf { mod("payroll") && has(listOf("leave.approve", "leave.view", "leave.apply")) },
                NavItem("calendar", "Calendar", 9, "calendar").takeIf { mod("events") && has(listOf("events.view", "events.create")) },
                NavItem("library", "Library", 9, "library").takeIf { mod("library") && has(listOf("library.view", "library.issue")) },
                NavItem("certificates", "Certificates", 9, "certificates").takeIf { mod("certificates") && has(listOf("certificates.view", "certificates.create")) },
                NavItem("inventory", "Inventory", 9, "inventory").takeIf { mod("inventory") && has(listOf("inventory.view")) },
            )
        }
        // Parent ↔ teacher chat (the server says whether the school has it on and this person may use it). Students do not chat.
        val withChat = if (chat && userType != "student") {
            val messages = NavItem("messages", "Messages", 9, if (userType == "parent") "portal/chat" else "chat")
            all.take(2) + messages + all.drop(2)
        } else {
            all
        }
        return withChat + NavItem("notifications", "Notifications", 4, "") + NavItem("profile", "Profile", 1, "")
    }

    /** Phones show 4 tabs + "More"; wider screens show everything in the side rail. */
    fun split(items: List<NavItem>, maxPrimary: Int): Pair<List<NavItem>, List<NavItem>> {
        if (items.size <= maxPrimary + 1) return items to emptyList()
        return items.take(maxPrimary) to items.drop(maxPrimary)
    }
}
