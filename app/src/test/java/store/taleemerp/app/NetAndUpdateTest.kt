package store.taleemerp.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import store.taleemerp.app.net.NetBar
import store.taleemerp.app.net.NetHealth
import store.taleemerp.app.net.NetState
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.update.UpdatePopup
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.designsystem.WhiteStatusIcons
import store.taleemerp.core.update.Release
import store.taleemerp.core.update.UpdateState

/** When the bar says that the internet is gone, slow or back. */
class NetHealthTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile private var internet = true
    @Volatile private var asked = 0
    @Volatile private var broken = false
    private val net = NetHealth(scope, NetHealth.Times(settle = 60, soon = 60, again = 60, slow = 150, quick = 100, calm = 300, back = 200)) { asked++; internet }
    private val server = MockWebServer()
    private val http = OkHttpClient.Builder().addInterceptor(net.interceptor()).addInterceptor { if (broken) throw IOException("gone"); it.proceed(it.request()) }.retryOnConnectionFailure(false).readTimeout(3, TimeUnit.SECONDS).build()

    @After fun close() { scope.cancel(); runCatching { server.shutdown() } }

    private fun until(what: NetState) {
        val end = System.currentTimeMillis() + 5_000
        while (net.state.value != what) { assertTrue("waited for $what, it is ${net.state.value}", System.currentTimeMillis() < end); Thread.sleep(5) }
    }

    private fun ask(path: String = "/api/v1/me") = runCatching { http.newCall(Request.Builder().url(server.url(path)).build()).execute().use { it.code } }

    @Test
    fun without_a_network_and_back() {
        net.watch(true)
        internet = false
        net.phone(false)
        until(NetState.Offline)
        val before = asked
        Thread.sleep(200)
        assertEquals("nothing is asked while the phone has no network", before, asked)
        // The phone has a network again, but it does not work yet.
        net.phone(true)
        Thread.sleep(200)
        assertEquals("not said before it is true", NetState.Offline, net.state.value)
        internet = true
        until(NetState.Back)
        until(NetState.Good)
    }

    @Test
    fun changing_from_wifi_to_mobile_data_says_nothing() {
        net.watch(true)
        net.phone(false)
        Thread.sleep(20)
        net.phone(true)
        repeat(40) { assertEquals(NetState.Good, net.state.value); Thread.sleep(5) }
    }

    @Test
    fun a_wifi_without_internet_is_noticed_and_one_broken_request_is_not_enough() {
        net.watch(true)
        broken = true
        assertTrue(ask().exceptionOrNull() is IOException)
        Thread.sleep(100)
        assertEquals("the website answered", NetState.Good, net.state.value)
        internet = false
        ask()
        until(NetState.Offline)
        // The next page that comes through says it as well.
        broken = false
        server.enqueue(MockResponse().setBody("{}"))
        ask()
        until(NetState.Back)
    }

    @Test
    fun a_screen_that_waits_long_is_slow_a_pdf_may_take_its_time() {
        net.watch(true)
        server.enqueue(MockResponse().setBody("{}").setHeadersDelay(400, TimeUnit.MILLISECONDS))
        ask("/api/v1/admin/fees/receipt.pdf")
        assertEquals(NetState.Good, net.state.value)
        server.enqueue(MockResponse().setBody("{}").setHeadersDelay(400, TimeUnit.MILLISECONDS))
        val t = Thread { ask() }.apply { start() }
        until(NetState.Slow)
        t.join()
        until(NetState.Good)
    }

    @Test
    fun nothing_is_asked_while_the_app_is_not_on_the_screen() {
        internet = false
        net.phone(false)
        Thread.sleep(150)
        assertEquals(NetState.Good, net.state.value)
        assertEquals(0, asked)
        net.watch(true)
        until(NetState.Offline)
    }
}

/** The bar at the top covers nothing, says it once, and is gone when all is well. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class NetBarTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf(NetState.Good)

    private fun show(page: @Composable () -> Unit) = compose.setContent { TaleemTheme(ThemeMode.Light) { NetBar(state, Modifier.fillMaxSize(), page) } }
    private fun next(s: NetState) { state = s; compose.waitForIdle() }
    private fun shown(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun the_page_makes_room_and_the_bar_stays_while_there_is_no_internet() {
        show { Box(Modifier.fillMaxSize()) { Text("Zubair, Admin") } }
        val name = { compose.onNodeWithText("Zubair, Admin").getUnclippedBoundsInRoot() }
        assertEquals(0f, name().top.value, 0.5f)
        next(NetState.Offline)
        compose.mainClock.advanceTimeBy(20_000)
        val bar = compose.onNodeWithTag("netbar").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertEquals("the name is right under the bar", bar.bottom.value, name().top.value, 1f)
        assertTrue("one slim line: ${bar.bottom}", bar.bottom - bar.top in 24.dp..32.dp)
        assertEquals("from side to side", compose.onRoot().getUnclippedBoundsInRoot().right.value, bar.right.value, 0.5f)
        next(NetState.Back)
        assertTrue(shown("Internet is back"))
        assertFalse(shown("No internet"))
        next(NetState.Good)
        assertFalse(shown("Internet is back"))
        assertEquals(0f, name().top.value, 0.5f)
    }

    @Test
    fun the_clock_can_be_read_on_every_colour() {
        val darkIcons = { WindowCompat.getInsetsController(compose.activity.window, compose.activity.window.decorView).isAppearanceLightStatusBars }
        var darkPage by mutableStateOf(false)
        show { Box(Modifier.fillMaxSize()) { if (darkPage) WhiteStatusIcons() } }
        for (page in listOf(false, true)) {
            darkPage = page
            next(NetState.Offline)
            assertFalse("white on the dark bar, page dark: $page", darkIcons())
            next(NetState.Back)
            assertTrue("dark on light green, page dark: $page", darkIcons())
            next(NetState.Good)
            assertEquals("as the page wants it", !page, darkIcons())
        }
    }

    @Test
    fun a_saved_copy_is_told_once_and_the_page_asks_again_when_the_internet_is_back() {
        var asked = 0
        val res = Resource("Fees", error = "No internet connection.", savedAt = 1L, fromCache = true)
        show { TitleFrame("Fees", res, { asked++ }) { d -> part("a") { Text("The $d page") } } }
        next(NetState.Offline)
        compose.mainClock.advanceTimeBy(20_000)
        assertTrue(shown("The Fees page"))
        assertFalse("the bar says it already", shown("Showing saved information"))
        assertEquals(0, asked)
        next(NetState.Back)
        assertEquals("the page is asked for again", 1, asked)
        next(NetState.Good)
        assertEquals(1, asked)
        // Still an error although there is internet: the school's server does not answer.
        compose.mainClock.advanceTimeBy(20_000)
        compose.waitForIdle()
        assertTrue(shown("Showing saved information"))
    }
}

/** The update floats over the page, and goes when it is not wanted now. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class UpdatePopupTest {
    @get:Rule
    val compose = createComposeRule()

    private val release = Release(400, "1.0.400", "https://example.com/a.apk", notes = "Faster.")
    private var state by mutableStateOf<UpdateState>(UpdateState.Available(release))
    private var wanted = 0
    private var installs = 0

    private fun show() {
        compose.setContent { TaleemTheme(ThemeMode.Light) { Box(Modifier.fillMaxSize()) { Text("The page"); UpdatePopup(state, { wanted++ }, { installs++ }, {}) } } }
        settle()
    }
    /** The card waits a moment before it drops in. */
    private fun settle() { compose.mainClock.advanceTimeBy(2_000); compose.waitForIdle() }
    private fun shown(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()
    private fun next(s: UpdateState) { state = s; compose.waitForIdle(); settle() }

    @Test
    fun from_new_to_installed() {
        show()
        assertTrue(shown("Faster."))
        compose.onNodeWithText("Update now").assertIsDisplayed()
        compose.onNodeWithText("The page").assertIsDisplayed()
        compose.onNodeWithText("Update now").performClick()
        assertEquals(1, wanted)
        next(UpdateState.Downloading(release, 0.45f))
        assertTrue(shown("45%"))
        assertFalse("small while it is loading", shown("Later"))
        next(UpdateState.Ready(release, File("a")))
        compose.onNodeWithText("Install").performClick()
        assertEquals(1, installs)
        next(UpdateState.UpToDate)
        assertFalse(shown("Install"))
    }

    @Test
    fun later_puts_it_away_until_there_is_something_new_to_say() {
        show()
        compose.onNodeWithText("Later").performClick()
        settle()
        assertFalse(shown("Update now"))
        next(UpdateState.Idle)
        next(UpdateState.Available(release)) // the app came back to the front
        assertFalse("the same one is not shown again", shown("Update now"))
        next(UpdateState.Available(release.copy(versionCode = 401)))
        assertTrue("a newer one is", shown("Update now"))
        compose.onNodeWithText("New version is here").performTouchInput { swipeUp(startY = bottom, endY = top - 300f) }
        settle()
        assertFalse("pushed away", shown("Update now"))
        next(UpdateState.Checking) // "Check for updates" in the profile
        next(UpdateState.Available(release.copy(versionCode = 401)))
        assertTrue(shown("Update now"))
    }
}
