package store.taleemerp.baselineprofile

import android.graphics.Point
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.io.File

const val APP = "store.taleemerp.app"

/** A finger on the phone: looks for texts, taps, scrolls, types, and takes a picture of each new screen. */
class Walk {
    val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private val pictures = mutableSetOf<String>()

    /** Opens the app as from the home screen. */
    fun start() {
        device.pressHome()
        device.executeShellCommand("am start -W -n $APP/$APP.MainActivity")
        // The opening, once per start.
        if (device.wait(Until.hasObject(By.desc("TaleemERP is opening")), 1_500)) device.wait(Until.gone(By.desc("TaleemERP is opening")), 30_000)
    }

    /** Signs in when the app asks for it. A phone that is signed in opens on Home. */
    fun signInIfAsked() {
        // A phone set to large text: the app asks once how large it shall write.
        if (InstrumentationRegistry.getInstrumentation().targetContext.resources.configuration.fontScale >= 1.3f && device.wait(Until.hasObject(By.text("Which size can you read easily?")), 8_000)) {
            standStill()
            val size = InstrumentationRegistry.getArguments().getString("text") ?: "Fit"
            tap { see(if (size == "Largest") "Largest" else "Fits the screen", "text-size-asked") }
            standStill()
        }
        if (device.wait(Until.hasObject(By.text("Welcome back")), 4_000)) signIn()
    }

    /** The finger that receives the money: from the thumb to the end, without haste. */
    fun slideToReceive() {
        forgetOldScreen()
        val at = checkNotNull(device.wait(Until.findObject(By.descStartsWith("Slide to receive")), 15_000)) { "The slide control did not appear" }.visibleBounds
        device.swipe(at.left + at.height() / 2, at.centerY(), at.right - 4, at.centerY(), 40)
        device.waitForIdle()
    }

    fun signIn() {
        fun fields() = device.wait(Until.findObjects(By.clazz("android.widget.EditText")), 5_000)
        fields().first().text = "3001234567"
        // On old phones the first field has the keyboard from the start, and it can hide the second.
        if (Build.VERSION.SDK_INT < 28 && "mInputShown=true" in device.executeShellCommand("dumpsys input_method")) { device.pressBack(); device.waitForIdle() }
        // With large text the rest of the form is further down.
        if (!device.hasObject(By.text("Log in"))) scrollDownTo("Log in")
        fields().last().text = "made-up-password"
        picture("sign-in")
        tap { see("Log in", null) }
        device.wait(Until.gone(By.text("Log in")), 15_000)
    }

    /** Waits for a text on the screen; stops with a picture of the screen when it does not come. */
    fun see(text: String, shot: String?, contains: Boolean = false, description: Boolean = false): UiObject2 {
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
    fun tap(find: () -> UiObject2) {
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
    fun tab(name: String) {
        see(name, null)
        tap {
            forgetOldScreen()
            device.findObjects(By.text(name)).maxBy { it.visibleBounds.bottom }
        }
        device.waitForIdle()
    }

    fun scrollDown(times: Int) = repeat(times) { swipe(from = 0.75, to = 0.30) }

    /** Back up until [text] is on the screen again (a quick swipe may travel less far than the way down). */
    fun scrollUpTo(text: String) {
        repeat(40) {
            forgetOldScreen()
            if (device.hasObject(By.text(text))) return standStill()
            swipe(from = 0.35, to = 0.75)
        }
    }

    /** A tap on a list that still moves only stops it, as on any Android phone. */
    fun standStill() = Thread.sleep(1_500)

    fun scrollDownTo(text: String) {
        repeat(20) {
            forgetOldScreen()
            if (device.hasObject(By.text(text))) return standStill()
            swipe(from = 0.65, to = 0.35)
        }
    }

    /** The test tool remembers what was on the screen; without this it "sees" rows that have scrolled away. */
    fun forgetOldScreen() {
        device.waitForIdle()
        val tool = InstrumentationRegistry.getInstrumentation().uiAutomation
        // Before Android 14 the memory is emptied by setting the tool up again as it is.
        if (Build.VERSION.SDK_INT >= 34) tool.clearCache() else tool.serviceInfo = tool.serviceInfo
    }

    fun swipe(from: Double, to: Double) {
        val h = device.displayHeight
        val x = device.displayWidth / 2
        device.swipe(arrayOf(Point(x, (h * from).toInt()), Point(x, (h * to).toInt())), 12)
        device.waitForIdle(1_000)
    }

    /** One picture of each screen, kept with the results, to see what the test really did. */
    fun picture(name: String) {
        if (!pictures.add(name)) return
        val dir = results() ?: return
        device.waitForIdle()
        device.takeScreenshot(File(dir, name.replace(Regex("[^A-Za-z0-9-]"), "_") + ".png"))
    }

    /** Text kept with the results. */
    fun keep(name: String, text: String) { results()?.let { File(it, name).writeText(text) } }

    private fun results(): File? = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let { File(it).apply { mkdirs() } }
}
