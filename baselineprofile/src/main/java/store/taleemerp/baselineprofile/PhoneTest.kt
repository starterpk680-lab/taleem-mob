package store.taleemerp.baselineprofile

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The app on one phone, nothing recorded: every screen opens, nothing is missing, nothing stops the
 * app. Run on old and new Android versions by .github/workflows/phones.yml, with the shrunk build
 * people get.
 */
@RunWith(AndroidJUnit4::class)
class PhoneTest {
    private val school = FakeSchool()
    private val walk = Walk()

    @Before fun open() {
        school.start()
        walk.device.executeShellCommand("pm clear $APP")
    }

    @After fun close() = school.stop()

    private fun use(who: FakeSchool.Who, journey: Walk.() -> Unit) {
        school.who = who
        walk.start()
        walk.signInIfAsked()
        try { walk.journey() } finally { walk.keep("frames-$who.txt", walk.device.executeShellCommand("dumpsys gfxinfo $APP")) }
    }

    @Test fun owner() = use(FakeSchool.Who.Owner) { owner() }
    @Test fun teacher() = use(FakeSchool.Who.Teacher) { teacher() }
    @Test fun parent() = use(FakeSchool.Who.Parent) { parent() }
    @Test fun office() = use(FakeSchool.Who.Office) { office() }

    /** The app's own smoothness check, as somebody uses it on a real phone. Android 8 and newer. */
    @Test fun smoothnessCheck() {
        if (android.os.Build.VERSION.SDK_INT >= 26) use(FakeSchool.Who.Office) { smoothnessCheck() }
    }
}

/**
 * A look at every screen with whatever text size, screen size and colours the phone is set to. It
 * only opens, scrolls and takes pictures, so it also gets through with the largest text.
 */
@RunWith(AndroidJUnit4::class)
class LookTest {
    private val school = FakeSchool()
    private val walk = Walk()

    @Before fun open() {
        school.start()
        walk.device.executeShellCommand("pm clear $APP")
    }

    @After fun close() = school.stop()

    private fun use(who: FakeSchool.Who, tabs: List<String>, tools: List<String>, menu: Walk.() -> Unit) {
        school.who = who
        walk.start()
        walk.signInIfAsked()
        walk.look("$who", tabs, tools, menu)
    }

    private val throughPlus: Walk.() -> Unit = {
        tap { see("Quick actions", null, description = true) }
        see("What do you want to do?", null)
        standStill() // a swipe beside a sheet that is still rising would close it
        scrollDownTo("All tools")
        tap { see("All tools", null) }
    }

    @Test fun owner() = use(FakeSchool.Who.Owner, listOf("Home", "Students", "Attendance", "Fees"), listOf("Collect fee", "Receipts", "Expenses"), throughPlus)
    @Test fun office() = use(
        FakeSchool.Who.Office, listOf("Home", "Chats"),
        listOf("Reports", "Classes & sections", "New admission", "Exams & marks", "Notices", "Calendar", "Library", "Certificates", "Inventory", "Leave", "Staff", "Notifications"), throughPlus,
    )
    @Test fun teacher() = use(FakeSchool.Who.Teacher, listOf("Home", "Homework", "Classes", "Attendance"), listOf("Marks"), throughPlus)
    @Test fun parent() = use(FakeSchool.Who.Parent, listOf("Home", "Attendance", "Homework", "Fees"), listOf("Results", "Timetable")) { tab("More") }
}

@RunWith(AndroidJUnit4::class)
class BarTest {
    private val school = FakeSchool()
    private val walk = Walk()

    @Before fun open() { school.start(); walk.device.executeShellCommand("pm clear $APP") }
    @After fun close() = school.stop()

    @Test fun bar() {
        school.who = FakeSchool.Who.Office
        walk.start()
        walk.signInIfAsked()
        with(walk) {
            see("Admission", null)
            standStill()
            picture("1-home")
            repeat(3) { swipe(from = 0.6, to = 0.5); standStill(); picture("2-home-scrolled-$it") }
            scrollUpTo("Admission")
            tap { see("More", null) }
            see("Search menu", null)
            standStill()
            device.pressBack()
            see("Admission", null)
            standStill()
            picture("3-home-after-menu")
            repeat(4) { swipe(from = 0.6, to = 0.52); standStill(); picture("4-home-after-menu-scrolled-$it") }
        }
    }
}
