package store.taleemerp.gateway

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import store.taleemerp.core.update.AppUpdater
import store.taleemerp.core.update.Release
import store.taleemerp.core.update.UpdateState
import java.io.File
import java.security.MessageDigest

/**
 * Updating from the website, which keeps only the newest file under one name. (Both apps use
 * AppUpdater; tested here because this module has Android in its tests.)
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class AppUpdateTest {
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private lateinit var server: MockWebServer
    private lateinit var updater: AppUpdater

    /** What the website says, and the file it really gives. */
    private var says = release(101, "version 101")
    private var file = "version 101"
    private var infoWorks = true

    @Before fun setUp() {
        context.getSharedPreferences("updates", Context.MODE_PRIVATE).edit().clear().commit()
        File(context.cacheDir, "updates").deleteRecursively()
        server = MockWebServer().apply {
            dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse = when {
                    request.path!!.startsWith("/downloads/") -> MockResponse().setBody(file)
                    !infoWorks -> MockResponse().setResponseCode(503)
                    else -> MockResponse().setBody("""{"version_code":${says.versionCode},"version_name":"1.0.${says.versionCode}","sha256":"${says.sha256}","url":"${server.url("/downloads/taleem-sms.apk?v=${says.versionCode}")}"}""")
                }
            }
            start()
        }
        updater = AppUpdater(context, server.url("/").toString(), "sms", currentVersion = 100, authority = "x")
    }

    @After fun tearDown() = server.shutdown()

    private fun release(code: Int, content: String) =
        Release(code, "1.0.$code", url = "", sha256 = MessageDigest.getInstance("SHA-256").digest(content.toByteArray()).joinToString("") { "%02x".format(it) })

    private fun publish(code: Int) {
        says = release(code, "version $code")
        file = "version $code"
    }

    private fun offered(): Release = runBlocking {
        updater.check()
        (updater.state.value as UpdateState.Available).release
    }

    private fun download(r: Release): UpdateState = runBlocking { updater.download(r); updater.state.value }

    /** The file that will be installed, or a clear failure. */
    private fun UpdateState.installs(): String = when (this) {
        is UpdateState.Ready -> file.readText()
        is UpdateState.NeedsPermission -> file.readText()
        else -> "not installed: $this"
    }

    /** 26 Dec: the phone knew the old version, a newer one was uploaded, then "Update" was tapped. */
    @Test fun a_version_that_was_uploaded_after_the_last_check_is_installed() {
        val old = offered()
        publish(102)
        assertEquals("version 102", download(old).installs())
    }

    @Test fun try_again_looks_at_the_website_again() {
        val r = offered()
        file = "half a file"
        val failed = download(r)
        assertTrue("$failed", failed is UpdateState.Failed && failed.message.contains("damaged"))
        publish(103)
        assertEquals("version 103", download((failed as UpdateState.Failed).release!!).installs())
    }

    @Test fun a_damaged_file_is_never_installed() {
        val r = offered()
        file = "something else"
        repeat(2) { assertTrue(download(r) is UpdateState.Failed) }
    }

    @Test fun the_known_version_is_used_when_the_website_cannot_say() {
        val r = offered()
        infoWorks = false
        assertEquals("version 101", download(r).installs())
    }
}
