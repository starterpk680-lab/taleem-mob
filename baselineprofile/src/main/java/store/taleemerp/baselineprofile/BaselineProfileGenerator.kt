package store.taleemerp.baselineprofile

import android.graphics.Point
import android.os.Build
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

private const val APP = "store.taleemerp.app"

/**
 * The app used the way an owner, a teacher and a parent use it: start, sign in, the tabs, scrolling,
 * opening things and saving them. Each starts on a phone where nobody has signed in before.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    private val school = FakeSchool()
    private val pictures = mutableSetOf<String>()

    @Before fun open() {
        school.start()
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).executeShellCommand("pm clear $APP")
    }

    @After fun close() = school.stop()

    private fun use(who: FakeSchool.Who, rounds: Int, journey: MacrobenchmarkScope.() -> Unit) {
        school.who = who
        rule.collect(packageName = APP, maxIterations = rounds, stableIterations = 2) {
            pressHome()
            startActivityAndWait()
            // The first round starts signed out; the next ones open on Home like on a real phone.
            if (device.wait(Until.hasObject(By.text("Log in")), 4_000)) signIn()
            journey()
        }
    }

    @Test
    fun teacher() = use(FakeSchool.Who.Teacher, rounds = 4) {
        see("To do", "teacher-home")
        scrollDown(2)
        picture("teacher-home-scrolled")
        scrollUpTo("To do")

        // Checking one hand-in in between keeps what was ticked; leaving with ticks asks first.
        tab("Homework")
        see("Set homework", "teacher-homework")
        scrollDown(1)
        scrollUpTo("Essay 1")
        tap { see("Essay 1", null) }
        see("Check homework", "teacher-check")
        tap { see("Student 2: Done", null, description = true) }
        see("Save 1 mark", null)
        tap { see("Check", null) }
        see("Note for the family", "teacher-review")
        tap { see("Mark complete", null) }
        check(device.wait(Until.gone(By.text("Mark complete")), 15_000)) { "The hand-in was not saved" }
        see("Save 1 mark", "teacher-check-kept")
        scrollDown(3)
        tap { see("Save 1 mark", null) }
        check(device.wait(Until.gone(By.text("Save 1 mark")), 15_000)) { "The mark was not saved" }
        scrollUpTo("Student 2")
        tap { see("Student 2: Late", null, description = true) }
        see("Save 1 mark", null)
        device.pressBack()
        see("Leave without saving?", "teacher-leave")
        tap { see("Leave", null) }
        tap { see("Set homework", "teacher-homework-again") }
        see("Hand-in from parents", "teacher-set-homework")
        device.pressBack()
        check(device.wait(Until.gone(By.text("Hand-in from parents")), 15_000)) { "The form did not close" }

        tab("Classes")
        see("My classes", "teacher-classes")

        tab("Home")
        scrollUpTo("Marks") // Home stands where it was left
        tap { see("Marks", null) }
        tap { see("Enter marks", "teacher-marks") }
        see("Class average", "teacher-marks-entry")
        // Tapped and typed like on a phone, with the keyboard open.
        tap { see("Marks for Student 1", null, description = true) }
        device.waitForIdle()
        device.executeShellCommand("input text 42")
        see("Save 1 mark", "teacher-marks-keyboard")
        tap { see("Student 2: one mark more", null, description = true) }
        see("Save 2 marks", "teacher-marks-typed")
        scrollDown(4)
        tap { see("Save 2 marks", null) }
        see("No changes", "teacher-marks-saved")
        device.pressBack()
        see("Enter marks", null)
        device.pressBack()
        see("To do", "teacher-home-again")
    }

    @Test
    fun parent() = use(FakeSchool.Who.Parent, rounds = 4) {
        see("Ahmed’s day", "parent-home")
        scrollDown(3)
        picture("parent-home-scrolled")
        scrollUpTo("Sara")
        tap { see("Sara", null) }
        see("Sara’s day", "parent-other-child")
        tap { see("Ahmed", null) }
        see("Ahmed’s day", null)

        tab("Attendance")
        see("Present", "parent-attendance")
        tap { see("Previous month", null, description = true) }
        see("Next month", "parent-attendance-before", description = true)
        scrollDown(1)

        tab("Homework")
        see("Essay 1", "parent-homework")
        tap { see("Essay 2", null) } // opens the details in the row
        see("Write it neatly, essay 2", "parent-homework-open")
        tap { see("Hand in", null, contains = true) }
        see("Send to teacher", "parent-hand-in", contains = true)
        device.pressBack()
        check(device.wait(Until.gone(By.textContains("Send to teacher")), 15_000)) { "The hand-in did not close" }
        scrollDown(1)

        tab("Fees")
        see("Paid before", "parent-fees")
        tap { see("December fee", null) }
        see("Tuition fee", "parent-voucher")
        scrollDown(1)

        tab("More")
        tap { see("Results", "parent-more") }
        see("Share result", "parent-results", contains = true)
        scrollDown(1)
        tap { see("Monthly test", null) }
        see("305 of 500 marks", "parent-other-result")
        device.pressBack()
        tap { see("Timetable", null) }
        see("Mon", "parent-timetable")
        tap { see("Mon", null) }
        see("Sat", null)
        device.pressBack()
        tab("Home")
        see("Ahmed’s day", "parent-home-again")
    }

    /** The chat, what the school told, and the pages behind "All tools". */
    @Test
    fun office() = use(FakeSchool.Who.Office, rounds = 4) {
        see("Your school's plan", "office-home")

        tab("Chats")
        see("Father 1", "chats")
        scrollDown(1)
        scrollUpTo("Father 1")
        tap { see("Father 1", null) }
        see("Message 40", "chat", contains = true)
        repeat(3) { swipe(from = 0.35, to = 0.65) } // the older ones are above
        picture("chat-older")
        tap { see("Message", null, description = true) }
        device.waitForIdle()
        device.executeShellCommand("input text Thank%syou")
        see("Thank you", "chat-keyboard")
        tap { see("Send", null, description = true) }
        see("9:41 am", "chat-sent")
        device.pressBack() // the keyboard
        device.waitForIdle()
        if (!device.hasObject(By.desc("New chat"))) device.pressBack()
        tap { see("New chat", null, description = true) }
        see("Student name", "new-chat")
        device.pressBack()
        see("Father 1", null)

        tap { see("Quick actions", null, description = true) }
        tap { see("All tools", null) }
        see("Search menu", null)
        fun open(name: String, shown: String, shot: String, inside: () -> Unit = {}) {
            scrollDownTo(name)
            tap { see(name, null) }
            see(shown, shot)
            inside()
            device.pressBack()
            Thread.sleep(700) // the page slides away; the menu stands where it was left
            see(name, null)
        }
        open("Reports", "Class averages", "reports") {
            scrollDownTo("Fee defaulters")
            tap { see("Fee defaulters", null) }
            see("Student 3", "report")
            scrollDown(3)
            device.pressBack()
            see("Fee defaulters", null)
        }
        open("Classes & sections", "Class 1", "classes") { scrollDown(1) }
        open("Exams & marks", "First term", "exams") {
            tap { see("Check and publish", null) }
            see("Class list", "exam-results")
            scrollDown(3)
            device.pressBack()
            see("Finished", null)
        }
        open("Notices", "Notice 1", "notices") {
            tap { see("Notice 1", null) }
            see("Show less", "notice-open")
            scrollDown(2)
            tap { see("Write a notice", null) }
            see("Post notice", "write-notice")
            device.pressBack()
            see("Write a notice", null)
        }
        open("Calendar", "Event 1", "calendar")
        open("Library", "Books out now", "library") {
            scrollDownTo("Give out")
            tap { see("Give out", null) }
            see("Give out a book", "give-out")
            device.pressBack()
            see("Give out", null)
        }
        open("Certificates", "Student 1", "certificates")
        open("Inventory", "Running low", "inventory")
        open("Leave", "Waiting for you", "leave") {
            tap { see("Apply for leave", null) }
            see("Send application", "leave-form")
            device.pressBack()
            see("Waiting for you", null)
        }
        open("Staff", "Teacher 1", "staff") {
            tap { see("Teacher 1", null) }
            see("Call", "staff-open", contains = true)
            scrollDown(3)
        }
        open("Notifications", "Today", "notifications") {
            tap { see("Diary", null) }
            see("Notification 5", "notifications-diary")
        }
        // The profile is behind the person's name at the top of the menu.
        scrollUpTo("Test Owner")
        tap { see("Test Owner", null) }
        see("Appearance", "profile")
        tap { see("Dark", null) }
        picture("profile-dark")
        tap { see("Light", null) }
        scrollDownTo("Change password")
        tap { see("Change password", null) }
        see("Save password", "password")
        device.pressBack()
        see("Change password", null)
        scrollDownTo("Log out")
        picture("profile-end")
        device.pressBack()
        Thread.sleep(700)
        see("Search menu", null)
        device.pressBack()
        tab("Home")
        see("Your school's plan", null)
    }

    @Test
    fun owner() = use(FakeSchool.Who.Owner, rounds = 8) {
        see("Home", "home")
        scrollDown(2)
        scrollUpTo("Admission")

        tab("Students")
        see("Student 1", "students")
        scrollDown(12)
        picture("students-scrolled")
        scrollUpTo("Student 2")
        tap { see("Student 2", null) }
        see("Father 2", null)
        see("Family", "student")
        device.pressBack()
        device.wait(Until.gone(By.textContains("First term")), 3_000)
        device.waitForIdle()

        tab("Attendance")
        see("Class 1 A", "attendance")
        scrollDown(1)
        scrollUpTo("Class 1 A")
        tap { see("Class 1 A", null) }
        see("Student 1", "register")
        tap { see("Student 1: Absent", null, description = true) }
        tap { see("Student 2: Present", null, description = true) }
        tap { see("Student 1: Present", null, description = true) }
        tap { see("Mark all present", "register-marked") }
        see("All 34 marked", null)
        scrollDown(3)
        device.pressBack()
        see("Classes", null)

        tab("Fees")
        see("Past the due date", "fees")
        scrollDown(4)
        scrollUpTo("Expenses")
        // "Collect" under the dark header, not a button in a row further down.
        tap { see("Collect", null); device.findObjects(By.text("Collect")).minBy { it.visibleBounds.top } }
        device.waitForIdle()
        forgetOldScreen()
        val search = device.wait(Until.findObject(By.clazz("android.widget.EditText")), 15_000)
        picture("collect")
        checkNotNull(search) { "The search box of Collect fee did not appear" }.text = "Student"
        tap { see("Student 3", "collect-results") }
        see("What it pays", "collect-form")
        listOf("9", "000").forEach { key -> tap { see(key, null) } }
        see("Only Rs\u00A02,500 is due.", "collect-too-much")
        repeat(4) { tap { see("Delete last digit", null, description = true) } }
        listOf("1", "000").forEach { key -> tap { see(key, null) } }
        see("Rs\u00A01,500 stays due", "collect-typed")
        scrollDown(1)
        slideToReceive()
        see("Fee received", "fee-received")
        tap { see("See receipt", null) }
        see("Receipt no.", "new-receipt")
        device.pressBack()

        // Done goes to where the screen was opened from.
        tap { see("Done", null) }
        tap { see("Receipts", "back-on-fees") }
        see("Receipt no. or student", "receipts") // its search box
        scrollDown(1)
        tap { see("Student ", null, contains = true); device.findObjects(By.textStartsWith("Student ")).maxBy { it.visibleBounds.top } }
        see("Received from", "receipt")
        device.pressBack()
        see("Receipts", "receipts-again") // the list stands where it was left
        device.pressBack()
        see("Expenses", null)

        // A question before something is done, and a message above it: the made-up school refuses.
        tap { see("Expenses", null) }
        tap { see("Reject", "expenses") }
        see("Reject this expense?", "box")
        device.findObject(By.clazz("android.widget.EditText")).text = "Not ours"
        device.waitForIdle()
        tap { see("Reject", null); device.findObjects(By.text("Reject")).maxBy { it.visibleBounds.bottom } }
        // The capsule takes no touches, so the test tool can't find its text; the picture shows it.
        Thread.sleep(1_000)
        picture("message-above-box")
        tap { see("Cancel", null) }
        device.wait(Until.gone(By.text("Reject this expense?")), 5_000)
        device.pressBack()
        see("Past the due date", null)

        tap { see("Quick actions", null, description = true) }
        tap { see("All tools", "plus") }
        see("Search menu", "more")
        scrollDownTo("Library")
        tap { see("Library", null) }
        see("Not in the test school", "library") // the made-up school has no library; its page opens all the same
        device.pressBack()
        see("Library", "back-on-more")
        device.pressBack()
        see("Past the due date", null)

        tab("Home")
        see("Admission", "home-again")
    }

    /** The finger that receives the money: from the thumb to the end, without haste. */
    private fun MacrobenchmarkScope.slideToReceive() {
        forgetOldScreen()
        val at = checkNotNull(device.wait(Until.findObject(By.descStartsWith("Slide to receive")), 15_000)) { "The slide control did not appear" }.visibleBounds
        device.swipe(at.left + at.height() / 2, at.centerY(), at.right - 4, at.centerY(), 40)
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.signIn() {
        val fields = device.wait(Until.findObjects(By.clazz("android.widget.EditText")), 5_000)
        fields[0].text = "3001234567"
        fields[1].text = "made-up-password"
        picture("sign-in")
        tap { see("Log in", null) }
        device.wait(Until.gone(By.text("Log in")), 15_000)
    }

    /** Waits for a text on the screen; stops with a picture of the screen when it does not come. */
    private fun MacrobenchmarkScope.see(text: String, shot: String?, contains: Boolean = false, description: Boolean = false): UiObject2 {
        val what = if (description) By.desc(text) else if (contains) By.textContains(text) else By.text(text)
        // Asked anew every few seconds: the test tool can hold on to a screen that was still moving.
        var found: UiObject2? = null
        repeat(6) { if (found == null) { forgetOldScreen(); found = device.wait(Until.findObject(what), 2_500) } }
        if (found == null) {
            picture("missing-$text")
            error("\"$text\" did not appear")
        }
        shot?.let { picture(it) }
        return found!!
    }

    /** Finds and taps; looks again when the screen was drawn anew between the two (the test tool then loses its find). */
    private fun tap(find: () -> UiObject2) {
        repeat(3) {
            try {
                return find().click()
            } catch (_: StaleObjectException) {
                Thread.sleep(500)
            }
        }
        find().click()
    }

    /** A bottom tab: the lowest thing on the screen with this name. */
    private fun MacrobenchmarkScope.tab(name: String) {
        see(name, null)
        tap {
            forgetOldScreen()
            device.findObjects(By.text(name)).maxBy { it.visibleBounds.bottom }
        }
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.scrollDown(times: Int) = repeat(times) { swipe(from = 0.75, to = 0.30) }

    /** Back up until [text] is on the screen again (a quick swipe may travel less far than the way down). */
    private fun MacrobenchmarkScope.scrollUpTo(text: String) {
        repeat(40) {
            forgetOldScreen()
            if (device.hasObject(By.text(text))) return standStill()
            swipe(from = 0.35, to = 0.75)
        }
    }

    /** A tap on a list that still moves only stops it, as on any Android phone. */
    private fun standStill() = Thread.sleep(1_500)

    private fun MacrobenchmarkScope.scrollDownTo(text: String) {
        repeat(20) {
            forgetOldScreen()
            if (device.hasObject(By.text(text))) return standStill()
            swipe(from = 0.65, to = 0.35)
        }
    }

    /** The test tool remembers what was on the screen; without this it "sees" rows that have scrolled away. */
    private fun MacrobenchmarkScope.forgetOldScreen() {
        device.waitForIdle()
        if (Build.VERSION.SDK_INT >= 34) InstrumentationRegistry.getInstrumentation().uiAutomation.clearCache()
    }

    private fun MacrobenchmarkScope.swipe(from: Double, to: Double) {
        val h = device.displayHeight
        val x = device.displayWidth / 2
        device.swipe(arrayOf(Point(x, (h * from).toInt()), Point(x, (h * to).toInt())), 12)
        device.waitForIdle(1_000)
    }

    /** One picture of each screen, kept with the results, to see what the test really did. */
    private fun MacrobenchmarkScope.picture(name: String) {
        if (!pictures.add(name)) return
        val dir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        device.waitForIdle()
        device.takeScreenshot(File(dir, name.replace(Regex("[^A-Za-z0-9-]"), "_") + ".png"))
    }
}
