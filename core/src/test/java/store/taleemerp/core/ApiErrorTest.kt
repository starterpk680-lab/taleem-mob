package store.taleemerp.core

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import store.taleemerp.core.network.ApiClient
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.TaleemApi
import store.taleemerp.core.network.apiCall
import java.nio.file.Files

class ApiErrorTest {
    private lateinit var server: MockWebServer
    private lateinit var api: TaleemApi

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        val client = ApiClient.okHttp(Files.createTempDirectory("cache").toFile(), "TaleemERP-Test", token = { "abc" })
        api = ApiClient.api(server.url("/").toString(), client)
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun validationErrorsBecomeFriendlyFieldMessages() = runTest {
        server.enqueue(MockResponse().setResponseCode(422).setBody("""{"message":"x","errors":{"login":["These credentials do not match our records."]}}"""))
        val r = apiCall { api.searchSchools("noor") }
        val e = r.exceptionOrNull() as ApiError.Validation
        assertEquals("These credentials do not match our records.", e.fields["login"])
    }

    @Test
    fun sendsTokenAndParsesSchools() = runTest {
        server.enqueue(MockResponse().setBody("""{"data":[{"slug":"al-noor","name":"Al-Noor","city":"Lahore","logo_url":null,"extra":1}]}"""))
        val schools = apiCall { api.searchSchools("noor") }.getOrThrow()
        assertEquals("al-noor", schools.data.first().slug)
        val req = server.takeRequest()
        assertEquals("Bearer abc", req.getHeader("Authorization"))
        assertEquals("application/json", req.getHeader("Accept"))
    }

    @Test
    fun lockedSchoolAndServerErrorsAreExplained() = runTest {
        server.enqueue(MockResponse().setResponseCode(423).setBody("""{"message":"Subscription ended","code":"subscription_blocked"}"""))
        val locked = apiCall { api.devices() }.exceptionOrNull()
        assertTrue(locked is ApiError.Locked && locked.code == "subscription_blocked")
        server.enqueue(MockResponse().setResponseCode(500))
        assertTrue(apiCall { api.devices() }.exceptionOrNull() is ApiError.Server)
    }
}
