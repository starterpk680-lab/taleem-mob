package store.taleemerp.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import store.taleemerp.app.navigation.Layout
import store.taleemerp.app.navigation.RoleNav
import store.taleemerp.app.ui.home.menuGroups
import store.taleemerp.app.ui.home.tabFor

class RoleNavTest {
    private val allModules = listOf("fees", "exams", "homework", "communication", "portal", "payroll", "attendance", "events", "library", "certificates", "inventory")

    @Test
    fun parentSeesFamilyScreensOnlyForEnabledModules() {
        val items = RoleNav.items("parent", false, emptyList(), listOf("fees")).map { it.key }
        assertEquals(listOf("home", "attendance", "fees", "diary", "timetable", "notifications", "profile"), items)
    }

    @Test
    fun teacherMenuFollowsPermissions() {
        val perms = listOf("attendance.mark", "homework.create", "marks.enter", "students.view", "diary.create", "timetable.view")
        assertEquals(Layout.Teacher, RoleNav.layout("staff", false, perms))
        val items = RoleNav.items("staff", false, perms, allModules).map { it.key }
        assertEquals(listOf("home", "classes", "attendance", "homework"), items.take(4))
        assertTrue(items.containsAll(listOf("marks", "students", "diary")))
        assertFalse(items.any { it == "fees" || it.startsWith("web:fees") })
    }

    @Test
    fun ownerGetsEveryWebsiteSectionAndTheRightTabs() {
        assertEquals(Layout.Admin, RoleNav.layout("staff", true, emptyList()))
        val items = RoleNav.items("staff", true, emptyList(), allModules)
        assertEquals(listOf("home", "students", "attendance", "fees"), items.take(4).map { it.key })
        assertEquals("profile", items.last().key)
        val keys = items.map { it.key }
        assertTrue("exams" in keys && "reports" in keys && "staff" in keys)
        // Long forms stay on the website.
        assertFalse(items.first { it.key == "admit" }.web) // admission has its own app screen
        assertTrue(items.first { it.key == "web:students/promotion" }.web)
        assertTrue(items.first { it.key == "web:payroll" }.web)
        assertTrue(items.first { it.key == "web:settings" }.web)
        // Keys are unique.
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun accountantSeesFeesNotAcademics() {
        val perms = listOf("fees.view", "fees.collect", "expenses.view", "dashboard.view")
        val items = RoleNav.items("staff", false, perms, allModules)
        assertEquals(Layout.Admin, RoleNav.layout("staff", false, perms))
        assertEquals(listOf("home", "fees"), items.take(2).map { it.key })
        assertTrue(items.any { it.key == "expenses" && !it.web })
        assertEquals(listOf("home", "fees", "collect", "receipts"), items.take(4).map { it.key }) // the accountant's tabs
        assertFalse(items.any { it.group == "Academics" || it.key == "students" })
    }

    @Test
    fun everyAppMenuItemHasAScreen() {
        val people = listOf(
            Triple("parent", false, emptyList<String>()),
            Triple("student", false, emptyList()),
            Triple("staff", true, emptyList()),
            Triple("staff", false, listOf("attendance.mark", "homework.create", "marks.enter", "students.view", "diary.create", "timetable.view", "leave.apply", "events.view", "library.view", "chat.use", "notices.view")),
            Triple("staff", false, listOf("fees.view", "fees.collect", "expenses.view")),
        )
        for ((type, owner, perms) in people) {
            val layout = RoleNav.layout(type, owner, perms)
            RoleNav.items(type, owner, perms, allModules, chat = true).filterNot { it.web }.forEach {
                assertTrue("${it.key} has no app screen for $layout", it.key in RoleNav.appScreens.getValue(layout))
            }
        }
    }

    @Test
    fun websitePagesUseSafePaths() {
        RoleNav.items("staff", true, emptyList(), allModules, chat = true).filter { it.web }.forEach {
            assertTrue(it.webPath, Regex("^[a-z0-9\\-/]+$").matches(it.webPath))
        }
    }

    @Test
    fun moreMenuIsGroupedLikeTheWebsiteAndSearchable() {
        val items = RoleNav.items("staff", true, emptyList(), allModules)
        val groups = menuGroups(items).map { it.first }
        assertEquals("Overview", groups.first())
        assertEquals("Account", groups.last())
        assertTrue(groups.indexOf("Students") < groups.indexOf("Fees & accounts"))
        val found = menuGroups(items, "payroll").flatMap { it.second }.map { it.label }
        assertTrue("Payroll" in found)
        assertTrue(menuGroups(items, "zzzz").isEmpty())
    }

    @Test
    fun phonesShowFourTabsPlusMore() {
        val items = RoleNav.items("staff", true, emptyList(), allModules)
        val (primary, more) = RoleNav.split(items, 4)
        assertEquals(4, primary.size)
        assertEquals(items.size - 4, more.size)
        val tiny = items.take(5)
        assertTrue(RoleNav.split(tiny, 4).second.isEmpty())
        assertTrue(RoleNav.items("staff", false, emptyList(), emptyList()).any { it.key == "notifications" })
    }

    @Test fun messages_tab_only_when_the_school_has_chat_on_and_never_for_students() {
        val perms = listOf("chat.use")
        assertTrue(RoleNav.items("parent", false, perms, listOf("homework"), chat = false).none { it.key == "messages" })
        val parent = RoleNav.items("parent", false, perms, listOf("homework"), chat = true).map { it.key }
        assertTrue("messages" in parent.take(4)) // on the bottom bar, not hidden under More
        assertTrue(RoleNav.items("student", false, perms, listOf("homework"), chat = true).none { it.key == "messages" })
        assertTrue(RoleNav.items("staff", false, listOf("chat.use", "attendance.mark"), emptyList(), chat = true).any { it.key == "messages" && it.webPath == "chat" })
    }

    /** The tabs of the approved design; without chat the place goes to attendance. */
    @Test
    fun chat_is_a_tab_for_everybody_who_has_it() {
        fun tabs(type: String, owner: Boolean, perms: List<String>, chat: Boolean) = RoleNav.items(type, owner, perms, allModules, chat = chat).take(4).map { it.key }
        val teacher = listOf("attendance.mark", "homework.create", "marks.enter", "diary.create", "timetable.view", "chat.use")
        assertEquals(listOf("home", "students", "fees", "messages"), tabs("staff", true, emptyList(), true))
        assertEquals(listOf("home", "classes", "homework", "messages"), tabs("staff", false, teacher, true))
        assertEquals(listOf("home", "homework", "fees", "messages"), tabs("parent", false, emptyList(), true))
        assertEquals(listOf("home", "attendance", "homework", "fees"), tabs("parent", false, emptyList(), false))
        assertEquals("Chats", RoleNav.items("staff", true, emptyList(), allModules, chat = true).first { it.key == "messages" }.tabLabel)
    }

    /** The + offers only what this person may do and has a screen for; families and students have none. */
    @Test
    fun the_plus_follows_the_permissions() {
        fun plus(type: String, owner: Boolean, perms: List<String>, modules: List<String> = allModules) = RoleNav.quickActions(type, owner, perms, RoleNav.items(type, owner, perms, modules, chat = true)).map { it.key }
        assertEquals(listOf("collect", "attendance", "admit", "notices"), plus("staff", true, emptyList()))
        assertEquals("no fees or attendance in the plan", listOf("admit"), plus("staff", true, emptyList(), emptyList()))
        assertEquals(listOf("collect"), plus("staff", false, listOf("fees.view", "fees.collect", "expenses.view")))
        assertEquals("may look, not mark", listOf("marks", "diary"), plus("staff", false, listOf("attendance.view", "marks.enter", "diary.create", "notices.view")))
        assertTrue(plus("parent", false, listOf("notices.create")).isEmpty())
        assertTrue(plus("student", false, emptyList()).isEmpty())
    }

    /** Every role, every menu item that has an app screen: it must open that screen, never the fallback page. */
    @Test
    fun everyMenuItemOfEveryRoleOpensARealScreen() {
        val modules = allModules + "events"
        val roles = mapOf(
            "owner" to Triple("staff", true, emptyList<String>()),
            "accountant" to Triple("staff", false, listOf("dashboard.view", "fees.view", "fees.collect", "fees.generate", "fees.reports", "expenses.view", "expenses.create", "income.view", "cashbook.view")),
            "teacher" to Triple("staff", false, listOf("attendance.mark", "homework.create", "diary.create", "marks.enter", "students.view", "timetable.view", "leave.apply", "events.view", "library.view", "chat.use", "notices.view", "certificates.view", "inventory.view", "classes.view", "attendance.reports")),
            "parent" to Triple("parent", false, emptyList()),
            "student" to Triple("student", false, emptyList()),
        )
        for ((role, r) in roles) {
            val (type, owner, perms) = r
            val layout = RoleNav.layout(type, owner, perms)
            RoleNav.items(type, owner, perms, modules, chat = true).forEach { item ->
                val host = store.taleemerp.app.ui.home.hostFor(item.key, layout)
                if (item.web) return@forEach
                assertTrue("$role: ${item.label} (${item.key}) has no screen", host != store.taleemerp.app.ui.home.ScreenHost.Website)
            }
        }
    }

    /** The newer office pages: each for who may use it, in the app or on the website. */
    @Test
    fun the_office_pages_follow_the_role() {
        val pages = listOf("subjects", "timetable", "web:students/logins", "invoices", "generate-fees", "web:question-bank", "send-sms", "diary", "homework", "password-requests")
        fun has(owner: Boolean, perms: List<String>, modules: List<String> = allModules) = RoleNav.items("staff", owner, perms, modules).map { it.key }.filter { it in pages }
        assertEquals("owner", pages, has(true, emptyList()))
        assertEquals("accountant", listOf("invoices", "generate-fees"), has(false, listOf("fees.view", "fees.generate", "fees.collect")))
        assertEquals("principal", listOf("web:students/logins", "web:question-bank", "send-sms", "password-requests"), has(false, listOf("students.create", "users.view", "users.create", "users.reset_password", "question_bank.view", "messages.bulk")))
        assertEquals("teacher", setOf("web:question-bank", "homework", "diary"), has(false, listOf("attendance.mark", "marks.enter", "question_bank.view", "homework.create", "diary.create", "timetable.view")).toSet())
        assertEquals("not in the plan", listOf("subjects", "timetable", "diary", "password-requests"), has(true, emptyList(), emptyList()))
    }

    /** Only the person's own menu decides what a notification may open. */
    @Test
    fun a_notification_opens_what_it_is_about() {
        val owner = RoleNav.items("staff", true, emptyList(), allModules)
        fun page(url: String?, items: List<store.taleemerp.app.navigation.NavItem> = owner) = RoleNav.itemFor(url, "al-noor", items)?.key
        assertEquals("password-requests", page("/app/al-noor/users/password-requests"))
        assertEquals("password-requests", page("https://taleemerp.net/app/al-noor/users/password-requests?from=push"))
        assertEquals("web:billing", page("/app/al-noor/billing"))
        assertEquals("another school", null, page("/app/iqra/users/password-requests"))
        assertEquals("not a menu item", null, page("/app/al-noor/users/5/edit"))
        assertEquals("another website", null, page("https://example.com/users/password-requests"))
        assertEquals(listOf<String?>(null, null, null), listOf(page(null), page(""), page("/app/al-noor/")))
        assertEquals("a teacher does not have it", null, page("/app/al-noor/users/password-requests", RoleNav.items("staff", false, listOf("attendance.mark"), allModules)))
    }

    /** The bottom bar keeps the tab you came from (Fees → Receipts keeps Fees lit); More only for screens picked in More. */
    @Test
    fun bottomBarKeepsTheTabYouCameFrom() {
        val tabs = listOf("home", "students", "attendance", "fees")
        val more = store.taleemerp.app.ui.home.MORE_TAB
        assertEquals("fees", tabFor("fees", tabs, false, false, "fees"))
        assertEquals("fees", tabFor("receipts", tabs, false, false, "fees"))       // opened from the Fees screen
        assertEquals("students", tabFor("admit", tabs, false, false, "students"))  // Students → Admit
        assertEquals(more, tabFor("receipts", tabs, false, true, "fees"))          // picked in the More menu
        assertEquals(more, tabFor("fees", tabs, true, false, "fees"))              // More menu open
        assertEquals(more, tabFor("expenses", tabs, false, false, null))
    }
}
