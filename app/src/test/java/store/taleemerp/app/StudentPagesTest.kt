package store.taleemerp.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import store.taleemerp.app.ui.admin.AdminViewModel
import store.taleemerp.core.data.AdminRepository
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.data.PortalRepository
import store.taleemerp.core.data.SnapshotStore
import store.taleemerp.core.network.ApiClient
import java.nio.file.Files
import java.util.concurrent.TimeUnit

/** The student list against a real (local) web server: pages, a failed page, and a new search while a page loads. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class StudentPagesTest {
    private val server = MockWebServer()
    private val dir = Files.createTempDirectory("snap").toFile()

    @Volatile private var secondPageFails = false

    @Before
    fun start() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val url = request.requestUrl!!
                val page = url.queryParameter("page")!!.toInt()
                if (url.queryParameter("q") == "sara") return MockResponse().setBody("""{"data":[{"id":900,"name":"Sara Ali"}],"next_page":null,"total":1}""")
                if (page == 2 && secondPageFails) return MockResponse().setResponseCode(500)
                val rows = (1..25).joinToString(",") { val id = (page - 1) * 25 + it; """{"id":$id,"name":"Student $id"}""" }
                return MockResponse().setBody("""{"data":[$rows],"next_page":${if (page < 3) page + 1 else "null"},"total":75}""")
                    .apply { if (page == 2) setBodyDelay(400, TimeUnit.MILLISECONDS) }
            }
        }
        server.start()
    }

    @After
    fun stop() {
        server.shutdown()
        dir.deleteRecursively()
    }

    private fun model(): AdminViewModel {
        val url = server.url("/").toString()
        val http = OkHttpClient()
        return AdminViewModel(AdminRepository(PortalRepository(ApiClient.raw(url, http), SnapshotStore(dir)) { "school:1" }, ApiWriter(http, url)), null)
    }

    private fun waitFor(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 15_000
        while (!done()) {
            check(System.currentTimeMillis() < end) { "Timed out: $what" }
            ShadowLooper.idleMainLooper()
            Thread.sleep(10)
        }
    }

    @Test
    fun pages_are_added_once_and_a_failed_page_can_be_tried_again() {
        val vm = model()
        vm.search()
        waitFor("first page") { vm.students.value.data?.size == 25 && !vm.studentsPaging.value.loading }
        assertTrue(vm.studentsPaging.value.more)

        secondPageFails = true
        vm.moreStudents()
        assertTrue(vm.studentsPaging.value.loading)
        waitFor("failure") { vm.studentsPaging.value.failed }
        assertEquals("the list stays", 25, vm.students.value.data!!.size)
        assertTrue("Show more is still offered", vm.studentsPaging.value.more)

        secondPageFails = false
        vm.moreStudents()
        vm.moreStudents() // a second ask while loading does nothing
        waitFor("second page") { vm.students.value.data!!.size == 50 }
        waitFor("ready") { !vm.studentsPaging.value.loading }
        vm.moreStudents()
        waitFor("last page") { vm.students.value.data!!.size == 75 }
        assertFalse(vm.studentsPaging.value.more)
        assertEquals((1L..75L).toList(), vm.students.value.data!!.map { it.id })
    }

    @Test
    fun a_page_of_the_old_search_never_lands_in_the_new_list() {
        val vm = model()
        vm.search()
        waitFor("first page") { vm.students.value.data?.size == 25 && !vm.studentsPaging.value.loading }
        vm.moreStudents() // answers after 400 ms
        vm.search("sara")
        waitFor("new search") { vm.students.value.data?.singleOrNull()?.name == "Sara Ali" }
        val until = System.currentTimeMillis() + 900
        waitFor("old page has arrived") { System.currentTimeMillis() > until }
        assertEquals(listOf("Sara Ali"), vm.students.value.data!!.map { it.name })
        assertFalse(vm.studentsPaging.value.more)
    }
}
