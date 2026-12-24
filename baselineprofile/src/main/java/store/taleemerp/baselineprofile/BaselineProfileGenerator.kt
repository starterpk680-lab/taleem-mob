package store.taleemerp.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Records the app's Baseline Profile from the journeys. Each person starts on a phone where nobody has signed in before. */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    private val school = FakeSchool()
    private val walk = Walk()

    @Before fun open() {
        school.start()
        walk.device.executeShellCommand("pm clear $APP")
    }

    @After fun close() = school.stop()

    private fun use(who: FakeSchool.Who, rounds: Int, journey: Walk.() -> Unit) {
        school.who = who
        rule.collect(packageName = APP, maxIterations = rounds, stableIterations = 2) {
            pressHome()
            startActivityAndWait()
            // The first round starts signed out; the next ones open on Home like on a real phone.
            walk.signInIfAsked()
            walk.journey()
        }
    }

    @Test fun owner() = use(FakeSchool.Who.Owner, rounds = 8) { owner() }
    @Test fun teacher() = use(FakeSchool.Who.Teacher, rounds = 4) { teacher() }
    @Test fun parent() = use(FakeSchool.Who.Parent, rounds = 4) { parent() }
    @Test fun office() = use(FakeSchool.Who.Office, rounds = 4) { office() }
}
