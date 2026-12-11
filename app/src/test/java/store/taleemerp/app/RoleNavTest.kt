package store.taleemerp.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import store.taleemerp.app.navigation.Layout
import store.taleemerp.app.navigation.RoleNav

class RoleNavTest {
    private val allModules = listOf("fees", "exams", "homework", "communication", "portal", "payroll")

    @Test
    fun parentSeesFamilyScreensOnlyForEnabledModules() {
        val items = RoleNav.items("parent", false, listOf("portal.access"), listOf("fees", "portal")).map { it.key }
        assertEquals(listOf("home", "diary", "attendance", "fees", "timetable", "notifications", "profile"), items)
    }

    @Test
    fun teacherMenuFollowsPermissions() {
        val perms = listOf("attendance.mark", "timetable.view", "homework.create", "marks.enter", "students.view")
        assertEquals(Layout.Teacher, RoleNav.layout("staff", false, perms))
        val items = RoleNav.items("staff", false, perms, allModules).map { it.key }
        assertTrue(items.containsAll(listOf("home", "classes", "attendance", "homework", "marks", "students")))
        assertFalse("fees" in items)
    }

    @Test
    fun ownerGetsTheAdminMenu() {
        assertEquals(Layout.Admin, RoleNav.layout("staff", true, emptyList()))
        val items = RoleNav.items("staff", true, emptyList(), allModules).map { it.key }
        assertEquals("home", items.first())
        assertEquals("profile", items.last())
        assertTrue("fees" in items && "exams" in items && "reports" in items)
        // The owner's everyday screens come first, so they land in the phone's bottom bar.
        assertEquals(listOf("home", "students", "attendance", "fees"), items.take(4))
    }

    @Test
    fun phonesShowFourTabsPlusMore() {
        val items = RoleNav.items("staff", true, emptyList(), allModules)
        val (primary, more) = RoleNav.split(items, 4)
        assertEquals(4, primary.size)
        assertEquals(items.size - 4, more.size)
        val tiny = listOf("home", "diary", "notifications", "profile").map { store.taleemerp.app.navigation.NavItem(it, it, 1, "") }
        assertTrue(RoleNav.split(tiny, 4).second.isEmpty())
        // Everyone can reach notifications.
        assertTrue(RoleNav.items("staff", false, emptyList(), emptyList()).any { it.key == "notifications" })
    }

    @Test fun messages_tab_only_when_the_school_has_chat_on_and_never_for_students() {
        val perms = listOf("portal.access")
        assertTrue(RoleNav.items("parent", false, perms, listOf("homework"), chat = false).none { it.key == "messages" })
        val parent = RoleNav.items("parent", false, perms, listOf("homework"), chat = true).map { it.key }
        assertTrue("messages" in parent.take(4)) // on the bottom bar, not hidden under More
        assertTrue(RoleNav.items("student", false, perms, listOf("homework"), chat = true).none { it.key == "messages" })
        assertTrue(RoleNav.items("staff", false, listOf("chat.use", "attendance.mark"), emptyList(), chat = true).any { it.key == "messages" && it.webPath == "chat" })
    }
}
