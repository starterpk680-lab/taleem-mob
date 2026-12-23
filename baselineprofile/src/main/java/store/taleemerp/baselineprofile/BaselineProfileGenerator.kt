package store.taleemerp.baselineprofile

import android.graphics.Point
import android.os.Build
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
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
        scrollUpTo("Overview")

        tab("Students")
        see("Student 1", "students")
        scrollDown(12)
        picture("students-scrolled")
        scrollUpTo("Student 2")
        see("Student 2", null).click()
        see("ADM-0002", "student", contains = true)
        dragSheetDown()
        device.wait(Until.gone(By.textContains("First term")), 3_000)
        device.waitForIdle()

        tab("Attendance")
        see("Class 1 A", "attendance")
        scrollDown(1)

        tab("Fees")
        see("Collect fee", "fees")
        scrollDown(4)
        // Every overdue family has its own "Collect fee"; this is the one at the top, next to Receipts.
        scrollUpTo("Receipts")
        device.findObjects(By.text("Collect fee")).minBy { it.visibleBounds.top }.click()
        device.waitForIdle()
        forgetOldScreen()
        val search = device.wait(Until.findObject(By.clazz("android.widget.EditText")), 15_000)
        picture("collect")
        checkNotNull(search) { "The search box of Collect fee did not appear" }.text = "Student"
        see("Student 3", "collect-results").click()
        see("← Another student", "collect-form")
        scrollDown(1)

        // Back goes to where the screen was opened from.
        device.pressBack()
        see("Receipts", "back-on-fees").click()
        see("Receipt no.", "receipts", contains = true) // its search box
        device.pressBack()
        see("Receipts", null)

        // A question before something is done, and a message above it: the made-up school refuses.
        see("Expenses", null).click()
        see("Reject", "expenses").click()
        see("Reject this expense?", "box")
        device.findObject(By.clazz("android.widget.EditText")).text = "Not ours"
        device.waitForIdle()
        device.findObjects(By.text("Reject")).maxBy { it.visibleBounds.bottom }.click()
        // The capsule takes no touches, so the test tool can't find its text; the picture shows it.
        Thread.sleep(1_000)
        picture("message-above-box")
        see("Cancel", null).click()
        device.wait(Until.gone(By.text("Reject this expense?")), 5_000)
        device.pressBack()
        see("Receipts", null)

        see("Quick actions", null, description = true).click()
        see("All tools", "plus").click()
        see("Search menu", "more")
        scrollDownTo("Library")
        see("Library", null).click()
        see("Not in the test school", "library") // the made-up school has no library; its page opens all the same
        device.pressBack()
        see("Library", "back-on-more")
        device.pressBack()
        see("Collect fee", null)

        tab("Home")
        see("Overview", "home-again")
    }

    private fun MacrobenchmarkScope.signIn() {
        val fields = device.wait(Until.findObjects(By.clazz("android.widget.EditText")), 5_000)
        fields[0].text = "3001234567"
        fields[1].text = "made-up-password"
        picture("sign-in")
        see("Log in", null).click()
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

    /** A bottom tab: the lowest thing on the screen with this name. */
    private fun MacrobenchmarkScope.tab(name: String) {
        see(name, null)
        forgetOldScreen()
        device.findObjects(By.text(name)).maxBy { it.visibleBounds.bottom }.click()
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.scrollDown(times: Int) = repeat(times) { swipe(from = 0.75, to = 0.30) }

    /** Back up until [text] is on the screen again (a quick swipe may travel less far than the way down). */
    private fun MacrobenchmarkScope.scrollUpTo(text: String) {
        repeat(40) {
            forgetOldScreen()
            if (device.hasObject(By.text(text))) return
            swipe(from = 0.35, to = 0.75)
        }
    }

    private fun MacrobenchmarkScope.scrollDownTo(text: String) {
        repeat(20) {
            forgetOldScreen()
            if (device.hasObject(By.text(text))) return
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

    /** Closes a sheet the way people do: from its handle to the bottom. */
    private fun MacrobenchmarkScope.dragSheetDown() {
        val top = device.findObject(By.textContains("ADM-0002")).visibleBounds.top
        device.swipe(device.displayWidth / 2, top - 60, device.displayWidth / 2, device.displayHeight - 20, 14)
        device.waitForIdle()
    }

    /** One picture of each screen, kept with the results, to see what the test really did. */
    private fun MacrobenchmarkScope.picture(name: String) {
        if (!pictures.add(name)) return
        val dir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        device.waitForIdle()
        device.takeScreenshot(File(dir, name.replace(Regex("[^A-Za-z0-9-]"), "_") + ".png"))
    }
}
