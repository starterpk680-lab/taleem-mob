package store.taleemerp.baselineprofile

import android.graphics.Point
import android.os.Build
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Start, sign in, Home, the tabs, scrolling Students, opening a student and Collect fee: the way an owner uses the app. */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    private val school = FakeSchool()
    private val pictures = mutableSetOf<String>()

    @Before fun open() = school.start()

    @After fun close() = school.stop()

    @Test
    fun generate() = rule.collect(packageName = "store.taleemerp.app", maxIterations = 8, stableIterations = 2) {
        pressHome()
        startActivityAndWait()
        // The first round starts signed out; the next ones open on Home like on a real phone.
        if (device.wait(Until.hasObject(By.text("Log in")), 4_000)) signIn()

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
        tap { device.findObjects(By.text("Collect")).minBy { it.visibleBounds.top } }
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
        tap { device.findObjects(By.textStartsWith("Student ")).maxBy { it.visibleBounds.top } }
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
        tap { device.findObjects(By.text("Reject")).maxBy { it.visibleBounds.bottom } }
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
        forgetOldScreen()
        val found = device.wait(Until.findObject(if (description) By.desc(text) else if (contains) By.textContains(text) else By.text(text)), 15_000)
        if (found == null) {
            picture("missing-$text")
            error("\"$text\" did not appear")
        }
        shot?.let { picture(it) }
        return found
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
