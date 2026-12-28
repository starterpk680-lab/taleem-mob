package store.taleemerp.app

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import store.taleemerp.app.ui.login.ForgotPassword
import store.taleemerp.app.ui.login.LoginContent
import store.taleemerp.app.ui.login.LoginState
import store.taleemerp.app.ui.login.askForPassword
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.School

/** "Forgot?" on the sign-in screen sends a request instead of only saying "ask your school". */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi")
class ForgotPasswordTest {
    @get:Rule
    val compose = createComposeRule()

    private val state = MutableStateFlow(LoginState())
    private val asked = mutableListOf<Pair<String?, String>>()
    private var reply = CompletableDeferred<Result<String?>>()
    private val forgot = ForgotPassword(CoroutineScope(Dispatchers.Unconfined), state) { school, login -> asked += school?.slug to login; reply.await() }

    @Test
    fun it_asks_once_and_shows_the_schools_answer() {
        state.value = LoginState(login = "03001112233")
        compose.setContent { TaleemTheme { val s by state.collectAsState(); LoginContent(s, null, {}, {}, {}, {}, forgot = forgot) } }
        compose.onNodeWithText("Forgot?").performScrollTo().performClick()
        compose.onNodeWithText("Ask for a new password?").assertExists()
        assertEquals("nothing is sent before the person says so", 0, asked.size)

        compose.onNodeWithText("Ask").performClick()
        forgot.send(); forgot.send()
        assertEquals(listOf<Pair<String?, String>>(null to "03001112233"), asked)
        forgot.close()
        assertNotNull("stays while it is being sent", state.value.forgot)

        reply.complete(Result.success("Help is on its way."))
        compose.onNodeWithText("Help is on its way.").assertExists()
        compose.onNodeWithText("OK").performClick()
        compose.waitForIdle()
        assertNull(state.value.forgot)
    }

    @Test
    fun without_a_login_it_says_what_to_do_first() {
        forgot.open()
        assertNull(state.value.forgot)
        assertTrue(state.value.loginError!!, "first" in state.value.loginError!!)
    }

    @Test
    fun a_chosen_school_is_the_only_one_asked() {
        state.value = LoginState(login = " ahmed ", school = School(slug = "al-noor", name = "Al-Noor"))
        forgot.open(); forgot.send()
        assertEquals(listOf<Pair<String?, String>>("al-noor" to "ahmed"), asked)
    }

    @Test
    fun problems_are_said_where_they_can_be_solved() {
        state.value = LoginState(login = "0001")
        fun answer(e: ApiError) { reply = CompletableDeferred(Result.failure(e)); forgot.open(); forgot.send() }

        answer(ApiError.Validation("Add your school's code.", mapOf("login" to "Add your school's code.")))
        assertNull(state.value.forgot)
        assertEquals("Add your school's code.", state.value.loginError)

        answer(ApiError.Offline())
        assertTrue(state.value.forgot!!.error!!, "internet" in state.value.forgot!!.error!!)
        assertNull("not shown as sent", state.value.forgot!!.answer)
        reply = CompletableDeferred(Result.success("Sent."))
        forgot.send()
        assertEquals("Sent.", state.value.forgot!!.answer)
        forgot.close()

        answer(ApiError.NotFound("Not found.")) // the website is older than the app
        assertEquals(ForgotPassword.AskOffice, state.value.forgot!!.answer)
    }
}

/** Without Android around it, so a made-up server on this computer may be asked. */
class ForgotRequestTest {
    @Test
    fun the_request_is_what_the_website_expects() {
        val server = MockWebServer()
        server.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody("""{"message":"Done."}"""))
        server.start()
        val message = runBlocking { ApiWriter(OkHttpClient(), server.url("/").toString()).askForPassword(School(slug = "al-noor", name = "Al-Noor"), "0001").getOrThrow() }
        val request = server.takeRequest()
        server.shutdown()
        assertEquals("Done.", message)
        assertEquals("POST /api/v1/auth/forgot", "${request.method} ${request.path}")
        assertEquals("""{"login":"0001","school":"al-noor"}""", request.body.readUtf8())
    }
}
