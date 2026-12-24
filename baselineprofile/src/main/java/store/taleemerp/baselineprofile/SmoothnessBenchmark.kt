package store.taleemerp.baselineprofile

import android.graphics.Point
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.uiautomator.By
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * How fast the app starts and how many of its pictures come in time: changing tabs, scrolling 1,000
 * students, opening one. Once as right after installing (nothing prepared) and once as after the
 * first night (Android has prepared what the Baseline Profile lists).
 *
 * Run it on a real phone for numbers that count: docs/SMOOTHNESS.md. An emulator draws without a
 * graphics chip, so its numbers only show what got better or worse.
 */
@RunWith(Parameterized::class)
class SmoothnessBenchmark(private val state: String) {
    @get:Rule
    val rule = MacrobenchmarkRule()

    private val school = FakeSchool()
    private val walk = Walk()
    private val mode = if (state == "prepared") CompilationMode.Partial(BaselineProfileMode.Require) else CompilationMode.None()

    @Before fun open() = school.start()

    @After fun close() = school.stop()

    private fun MacrobenchmarkScope.openOnHome() {
        killProcess()
        pressHome()
        startActivityAndWait()
        walk.signInIfAsked()
        walk.see("Admission", null)
        Thread.sleep(1_500)
    }

    @Test
    fun start() {
        var ready = false
        rule.measureRepeated(APP, listOf(StartupTimingMetric()), mode, iterations = 8, startupMode = StartupMode.COLD, setupBlock = {
            if (!ready) { openOnHome(); ready = true }
            pressHome()
        }) { startActivityAndWait() }
    }

    @Test
    fun tabs() {
        var places = emptyList<Point>()
        rule.measureRepeated(APP, listOf(FrameTimingMetric()), mode, iterations = 6, setupBlock = {
            openOnHome()
            places = listOf("Students", "Attendance", "Fees", "Home").map { name -> device.findObjects(By.text(name)).maxBy { it.visibleBounds.bottom }.visibleCenter }
        }) {
            // Twice: the first visit builds the pages, the second only shows them.
            repeat(2) { places.forEach { p -> device.click(p.x, p.y); Thread.sleep(900) } }
        }
    }

    @Test
    fun scrollStudents() = rule.measureRepeated(APP, listOf(FrameTimingMetric()), mode, iterations = 6, setupBlock = {
        openOnHome()
        walk.tab("Students")
        walk.see("Student 1", null)
        Thread.sleep(1_000)
    }) {
        repeat(14) { fling(0.78, 0.28) }
        repeat(6) { fling(0.35, 0.80) }
    }

    @Test
    fun openStudent() {
        var row = Point()
        rule.measureRepeated(APP, listOf(FrameTimingMetric()), mode, iterations = 6, setupBlock = {
            openOnHome()
            walk.tab("Students")
            row = walk.see("Student 2", null).visibleCenter
            Thread.sleep(1_000)
        }) {
            repeat(3) {
                device.click(row.x, row.y)
                Thread.sleep(1_200)
                device.pressBack()
                Thread.sleep(1_000)
            }
        }
    }

    /** A quick throw of the list, and the time it takes to run out. */
    private fun MacrobenchmarkScope.fling(from: Double, to: Double) {
        val h = device.displayHeight
        val x = device.displayWidth / 2
        device.swipe(x, (h * from).toInt(), x, (h * to).toInt(), 8)
        Thread.sleep(500)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun states() = listOf("installed", "prepared")
    }
}
