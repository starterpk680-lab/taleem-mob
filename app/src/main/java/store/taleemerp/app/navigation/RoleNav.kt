package store.taleemerp.app.navigation

/**
 * The app's menu, built from what the signed-in person may do (permissions + the
 * school's plan modules). Nothing here grants access: the server checks every request.
 *
 * Staff see the website's own sidebar groups. Everyday work has an app screen; pages with
 * many fields or wide tables (setup, bulk work, payroll, settings…) stay on the website
 * and open there, already signed in ([NavItem.web]).
 */
data class NavItem(
    val key: String,
    val label: String,
    val phase: Int,
    val webPath: String,
    /** Website sidebar group, e.g. "Fees & accounts". */
    val group: String = "",
    /** Opens this page on the website (signed in) instead of an app screen. */
    val web: Boolean = false,
    /** Its name in the tab bar, where there is room for one short word. */
    val tabLabel: String = label,
)

/** Something to do, offered by the green + ("Take attendance"). [key] is the app screen where it is done. */
data class QuickAction(val key: String, val label: String)

enum class Layout { Parent, Student, Teacher, Admin }

object RoleNav {
    private val adminSignals = listOf("students.create", "fees.view", "employees.view", "settings.view", "reports.view", "users.view")

    fun layout(userType: String, isOwner: Boolean, permissions: Collection<String>): Layout = when {
        userType == "parent" -> Layout.Parent
        userType == "student" -> Layout.Student
        isOwner || permissions.any { it in adminSignals } -> Layout.Admin
        else -> Layout.Teacher
    }

    /**
     * One entry of the website's staff sidebar. [app] / [teacherApp] are the app screens that
     * do this job for an admin / a teacher; null means it opens on the website.
     */
    private data class Def(
        val group: String,
        val label: String,
        val path: String,
        val can: List<String>,
        val module: String? = null,
        val app: String? = null,
        val teacherApp: String? = app,
        val teacherLabel: String = label,
        val chat: Boolean = false,
    )

    /** The website's staff sidebar (resources/js/components/shell/nav.ts), in the same order. */
    private val staffMenu = listOf(
        Def("Overview", "Home", "dashboard", listOf("dashboard.view"), app = "home"),
        Def("Overview", "Reports", "reports", listOf("reports.view", "fees.reports", "attendance.reports"), app = "reports"),

        Def("Academics", "Sessions", "academics/sessions", listOf("sessions.view")),
        Def("Academics", "Classes & sections", "academics/classes", listOf("classes.view"), app = "academics"),
        Def("Academics", "Subjects", "academics/subjects", listOf("subjects.view"), app = "subjects"),
        Def("Academics", "Class subjects", "academics/class-subjects", listOf("subjects.view")),
        Def("Academics", "Periods", "academics/periods", listOf("timetable.view")),
        Def("Academics", "Timetable", "academics/timetable", listOf("timetable.view"), app = "timetable", teacherApp = "classes", teacherLabel = "My classes"),

        Def("Students", "Students", "students", listOf("students.view"), app = "students"),
        Def("Students", "New admission", "students/create", listOf("students.create"), app = "admit", teacherApp = null),
        Def("Students", "Promotion", "students/promotion", listOf("students.promote")),
        Def("Students", "Import students", "students/import", listOf("students.import")),
        Def("Students", "Parent & student logins", "students/logins", listOf("users.create"), "portal"),

        Def("Fees & accounts", "Fees", "fees/collect", listOf("fees.view", "fees.collect", "fees.reports"), "fees", app = "fees", teacherApp = null),
        Def("Fees & accounts", "Collect fee", "fees/collect", listOf("fees.collect"), "fees", app = "collect", teacherApp = null),
        Def("Fees & accounts", "Invoices", "fees/invoices", listOf("fees.view"), "fees", app = "invoices"),
        Def("Fees & accounts", "Generate fees", "fees/generate", listOf("fees.generate"), "fees", app = "generate-fees"),
        Def("Fees & accounts", "Receipts", "fees/payments", listOf("fees.view", "fees.collect"), "fees", app = "receipts", teacherApp = null),
        Def("Fees & accounts", "Fee structure", "fees/structure", listOf("fees.view", "fees.structure.edit"), "fees"),
        Def("Fees & accounts", "Expenses", "accounts/expenses", listOf("expenses.view"), "fees", app = "expenses", teacherApp = null),
        Def("Fees & accounts", "Other income", "accounts/income", listOf("income.view"), "fees"),
        Def("Fees & accounts", "Cashbook", "accounts/cashbook", listOf("cashbook.view"), "fees"),
        Def("Fees & accounts", "Finance reports", "accounts/reports", listOf("fees.reports", "accounts.reports"), "fees"),

        Def("Attendance", "Attendance", "attendance", listOf("attendance.view", "attendance.mark", "attendance.mark_all"), "attendance", app = "attendance"),
        Def("Attendance", "Period attendance", "attendance/periods", listOf("attendance.mark", "attendance.mark_all", "attendance.reports"), "attendance"),
        Def("Attendance", "Staff attendance", "attendance/staff", listOf("staff_attendance.view", "staff_attendance.mark"), "attendance", app = "staff-attendance", teacherApp = null),
        Def("Attendance", "Attendance reports", "attendance/reports", listOf("attendance.reports", "staff_attendance.view"), "attendance"),

        Def("Examinations", "Exams & marks", "exams", listOf("exams.view", "marks.enter", "marks.enter_all", "results.calculate"), "exams", app = "exams", teacherApp = "marks", teacherLabel = "Marks"),
        Def("Examinations", "Question bank", "question-bank", listOf("question_bank.view"), "exams"),
        Def("Examinations", "Question papers", "question-papers", listOf("question_papers.view"), "exams"),

        Def("Communication", "Parent chat", "chat", listOf("chat.use", "chat.monitor"), app = "messages", chat = true),
        Def("Communication", "Notices", "notices", listOf("notices.view", "notices.create", "notices.edit"), "communication", app = "notices"),
        Def("Communication", "Send SMS", "communication/compose", listOf("messages.bulk"), "communication", app = "send-sms"),
        Def("Communication", "Outbox", "communication/outbox", listOf("messages.send", "messages.bulk"), "communication"),
        Def("Communication", "Message templates", "communication/templates", listOf("templates.edit"), "communication"),
        Def("Communication", "SMS settings", "communication/sms-settings", listOf("providers.edit"), "communication"),

        Def("School life", "Diary", "diary", listOf("diary.view", "diary.create"), app = "diary"),
        Def("School life", "Homework", "homework", listOf("homework.view", "homework.create"), "homework", app = "homework"),
        Def("School life", "Calendar", "calendar", listOf("events.view", "events.create"), "events", app = "calendar"),
        Def("School life", "Library", "library", listOf("library.view", "library.issue"), "library", app = "library"),
        Def("School life", "Certificates", "certificates", listOf("certificates.view", "certificates.create"), "certificates", app = "certificates"),
        Def("School life", "Inventory", "inventory", listOf("inventory.view"), "inventory", app = "inventory"),

        Def("HR & payroll", "Payroll", "payroll", listOf("payroll.view"), "payroll"),
        Def("HR & payroll", "Leave", "leave", listOf("leave.view", "leave.apply", "leave.approve"), "payroll", app = "leave"),
        Def("HR & payroll", "Salary advances", "payroll/advances", listOf("employees.salary.view"), "payroll"),
        Def("HR & payroll", "Salary components", "payroll/components", listOf("employees.salary.edit"), "payroll"),

        Def("People", "Staff", "staff", listOf("employees.view"), app = "staff", teacherApp = null),
        Def("People", "User accounts", "users", listOf("users.view")),
        Def("People", "Password requests", "users/password-requests", listOf("users.reset_password", "users.edit"), app = "password-requests"),
        Def("People", "Roles", "roles", listOf("roles.view")),

        Def("Institution", "Settings", "settings", listOf("settings.view", "settings.edit")),
        Def("Institution", "Branches", "branches", listOf("branches.view", "branches.edit")),
        Def("Institution", "Logo & branding", "settings/branding", listOf("settings.view", "settings.edit")),
        Def("Institution", "Subscription", "billing", listOf("billing.view")),
    )

    /** Bottom tabs, best first: the first four the person has. */
    private val preferredTabs = mapOf(
        Layout.Admin to listOf("home", "students", "fees", "messages", "attendance", "collect", "receipts", "expenses", "staff", "notices", "exams"),
        Layout.Teacher to listOf("home", "homework", "classes", "messages", "attendance", "diary", "marks", "students"),
        Layout.Parent to listOf("home", "homework", "fees", "messages", "attendance", "results", "diary"),
        Layout.Student to listOf("home", "timetable", "homework", "results", "attendance", "diary"),
    )

    /** From left to right, whichever four they are. */
    private val tabOrder = listOf("home", "students", "classes", "timetable", "attendance", "homework", "fees", "collect", "receipts", "expenses", "staff", "notices", "exams", "messages", "results", "diary", "marks")

    /** What the green + offers, best first, and what one of these permissions is needed for. */
    private class Doing(val key: String, val label: String, vararg val can: String)

    private val adminDoings = listOf(
        Doing("collect", "Collect a fee", "fees.collect"),
        Doing("attendance", "Take attendance", "attendance.mark", "attendance.mark_all"),
        Doing("admit", "New admission", "students.create"),
        Doing("notices", "Send a notice", "notices.create"),
        Doing("expenses", "Add an expense", "expenses.create"),
    )
    private val teacherDoings = listOf(
        Doing("attendance", "Take attendance", "attendance.mark", "attendance.mark_all"),
        Doing("marks", "Enter marks", "marks.enter", "marks.enter_all"),
        Doing("homework", "Give homework", "homework.create"),
        Doing("diary", "Write the diary", "diary.create"),
        Doing("notices", "Send a notice", "notices.create"),
    )

    /** At most four things this person may do, each with a screen in the app. Empty: there is no +. */
    fun quickActions(userType: String, isOwner: Boolean, permissions: Collection<String>, items: List<NavItem>): List<QuickAction> {
        val doings = when (layout(userType, isOwner, permissions)) {
            Layout.Admin -> adminDoings
            Layout.Teacher -> teacherDoings
            else -> return emptyList()
        }
        return doings.filter { d -> (isOwner || d.can.any { it in permissions }) && items.any { it.key == d.key && !it.web } }.take(4).map { QuickAction(it.key, it.label) }
    }

    fun items(userType: String, isOwner: Boolean, permissions: Collection<String>, modules: Collection<String>, chat: Boolean = false): List<NavItem> {
        val has = { list: List<String> -> isOwner || list.any { it in permissions } }
        val mod = { m: String -> m in modules }
        val layout = layout(userType, isOwner, permissions)
        val all: List<NavItem> = when (layout) {
            Layout.Parent -> listOfNotNull(
                NavItem("home", "Home", 2, "portal", "My child"),
                NavItem("diary", "Diary", 2, "portal/diary", "My child"),
                NavItem("homework", "Homework", 2, "portal/homework", "My child").takeIf { mod("homework") },
                NavItem("attendance", "Attendance", 2, "portal/attendance", "My child"),
                NavItem("results", "Results", 2, "portal/results", "My child").takeIf { mod("exams") },
                NavItem("fees", "Fees", 2, "portal/fees", "My child").takeIf { mod("fees") },
                NavItem("timetable", "Timetable", 2, "portal/timetable", "My child"),
                NavItem("notices", "Notices", 2, "portal/notices", "School").takeIf { mod("communication") },
                NavItem("messages", "Messages", 9, "portal/chat", "School", tabLabel = "Chats").takeIf { chat },
                NavItem("calendar", "Calendar", 9, "portal", "School").takeIf { mod("events") },
                NavItem("library", "Library", 9, "portal", "School").takeIf { mod("library") },
            )
            Layout.Student -> listOfNotNull(
                NavItem("home", "Home", 2, "portal", "My school day"),
                NavItem("diary", "Diary", 2, "portal/diary", "My school day"),
                NavItem("homework", "Homework", 2, "portal/homework", "My school day").takeIf { mod("homework") },
                NavItem("timetable", "Timetable", 2, "portal/timetable", "My school day"),
                NavItem("attendance", "Attendance", 2, "portal/attendance", "My school day"),
                NavItem("results", "Results", 2, "portal/results", "My school day").takeIf { mod("exams") },
                NavItem("notices", "Notices", 2, "portal/notices", "School").takeIf { mod("communication") },
                NavItem("calendar", "Calendar", 9, "portal", "School").takeIf { mod("events") },
                NavItem("library", "Library", 9, "portal", "School").takeIf { mod("library") },
            )
            Layout.Teacher, Layout.Admin -> {
                val teacher = layout == Layout.Teacher
                val seen = mutableSetOf<String>()
                staffMenu.mapNotNull { d ->
                    if (d.module != null && !mod(d.module)) return@mapNotNull null
                    if (d.chat && !chat) return@mapNotNull null
                    // Home is for everyone on staff; the rest follows permissions like the website.
                    if (d.app != "home" && !has(d.can)) return@mapNotNull null
                    val appKey = if (teacher) d.teacherApp else d.app
                    val label = if (teacher) d.teacherLabel else d.label
                    if (appKey != null && seen.add(appKey)) NavItem(appKey, label, 1, d.path, d.group, tabLabel = SHORT[appKey] ?: label)
                    else if (appKey == null) NavItem("web:${d.path}", label, 1, d.path, d.group, web = true).takeIf { seen.add(it.key) }
                    else null
                }
            }
        }
        val tabs = preferredTabs.getValue(layout).mapNotNull { k -> all.firstOrNull { it.key == k } }.take(4).sortedBy { tabOrder.indexOf(it.key) }
        val rest = all.filterNot { it in tabs }
        return tabs + rest + NavItem("notifications", "Notifications", 4, "", "Account") + NavItem("profile", "Profile", 1, "", "Account")
    }

    /**
     * What a notification is about ("/app/al-noor/users/password-requests"), if it is one of this person's
     * menu items: an app screen or a website page. Only the menu decides what opens: any other address is ignored.
     */
    fun itemFor(url: String?, school: String, items: List<NavItem>): NavItem? {
        val page = url?.substringAfter("/app/$school/", "")?.substringBefore('?')?.trim('/').orEmpty()
        return if (page.isEmpty()) null else items.firstOrNull { it.webPath == page }
    }

    private val SHORT = mapOf("messages" to "Chats", "classes" to "Classes", "collect" to "Collect")

    /** Phones without the + show 4 tabs and "More"; wider screens show everything in the side rail. */
    fun split(items: List<NavItem>, maxPrimary: Int): Pair<List<NavItem>, List<NavItem>> {
        if (items.size <= maxPrimary + 1) return items to emptyList()
        return items.take(maxPrimary) to items.drop(maxPrimary)
    }

    /** App screens that exist for each layout; every non-website menu item must be one of these. */
    val appScreens: Map<Layout, Set<String>> = mapOf(
        Layout.Parent to setOf("home", "diary", "homework", "attendance", "results", "fees", "timetable", "notices", "messages", "calendar", "library", "notifications", "profile"),
        Layout.Student to setOf("home", "diary", "homework", "timetable", "attendance", "results", "notices", "calendar", "library", "notifications", "profile"),
        Layout.Teacher to setOf("subjects", "invoices", "generate-fees", "send-sms", "password-requests", "home", "classes", "attendance", "diary", "homework", "students", "notices", "marks", "leave", "calendar", "library", "certificates", "inventory", "academics", "exams", "reports", "messages", "notifications", "profile"),
        Layout.Admin to setOf("subjects", "timetable", "invoices", "generate-fees", "send-sms", "password-requests", "homework", "diary", "home", "students", "admit", "collect", "receipts", "expenses", "staff-attendance", "staff", "attendance", "fees", "notices", "marks", "leave", "calendar", "library", "certificates", "inventory", "academics", "exams", "reports", "messages", "notifications", "profile"),
    )
}
