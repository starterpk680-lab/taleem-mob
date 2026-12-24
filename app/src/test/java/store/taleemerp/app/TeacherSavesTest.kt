package store.taleemerp.app

import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.nio.file.Files
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import store.taleemerp.app.ui.school.SchoolViewModel
import store.taleemerp.app.ui.teacher.TeacherViewModel
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.data.PortalRepository
import store.taleemerp.core.data.SchoolRepository
import store.taleemerp.core.data.SnapshotStore
import store.taleemerp.core.data.TeacherRepository
import store.taleemerp.core.network.ApiClient

/** What a teacher typed or ticked is never lost, and an answer that comes late never opens a screen again. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [34])
class TeacherSavesTest {
    private class School : Dispatcher() {
        /** Holds back the answer to a save until it is let go. */
        @Volatile var gate = CountDownLatch(0)
        @Volatile var refuse = false
        val keys: MutableList<String> = Collections.synchronizedList(mutableListOf())
        val sent: MutableList<String> = Collections.synchronizedList(mutableListOf())

        override fun dispatch(request: RecordedRequest): MockResponse {
            val path = request.path!!
            if (request.method == "GET") return json(
                when {
                    path.endsWith("/marks") -> """{"exam":{"id":1,"name":"First term"},"paper":{"id":3,"class":"Class 5","subject":"English","total_marks":50},"students":[{"id":11,"name":"Ahmed","marks":null},{"id":12,"name":"Bilal","marks":30}]}"""
                    path.endsWith("/check") -> """{"homework":{"id":7,"title":"Essay","due_on":"2026-12-24","submission_type":"any"},"students":[{"id":11,"name":"Ahmed","submission":{"id":31,"status":"submitted"}},{"id":12,"name":"Bilal"}],"canCheck":true}"""
                    path.contains("/results") -> """{"exam":{"id":1,"name":"Mid-term"},"summary":{"students":2}}"""
                    path.endsWith("/exams") -> """{"exams":[]}"""
                    path.endsWith("/homework") -> """{"data":[]}"""
                    else -> """{"date":"2026-12-24"}"""
                },
            )
            keys += request.getHeader("Idempotency-Key").orEmpty()
            sent += request.body.readUtf8()
            gate.await(10, TimeUnit.SECONDS)
            return if (refuse) json("""{"message":"The results are published."}""", 422) else json("""{"message":"Saved."}""")
        }

        private fun json(body: String, code: Int = 200) = MockResponse().setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)
    }

    private val school = School()
    private val server = MockWebServer().apply { dispatcher = school }
    private lateinit var marks: SchoolViewModel
    private lateinit var teacher: TeacherViewModel

    @Before
    fun open() {
        server.start()
        val url = server.url("/").toString()
        val http = OkHttpClient()
        val portal = PortalRepository(ApiClient.raw(url, http), SnapshotStore(Files.createTempDirectory("snap").toFile())) { "school:1" }
        val writer = ApiWriter(http, url, retryDelaysMs = emptyList())
        marks = SchoolViewModel(SchoolRepository(portal, writer))
        teacher = TeacherViewModel(TeacherRepository(portal, writer), null, null)
    }

    @After
    fun close() { school.gate.countDown(); server.shutdown() }

    private fun until(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!done()) { assertTrue("waited for: $what", System.currentTimeMillis() < end); shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(5) }
    }

    private fun openPaper() { marks.openPaper(1, 3); until("the paper") { marks.marksSheet.value.data != null && !marks.marksSheet.value.loading } }
    private fun openCheck() { teacher.openCheck(7); until("the homework") { teacher.check.value.data != null && !teacher.check.value.loading } }

    @Test
    fun a_late_answer_does_not_open_the_paper_again() {
        openPaper()
        school.gate = CountDownLatch(1)
        marks.setMark(11, "41")
        marks.saveMarks()
        until("the save is on its way") { school.sent.size == 1 }
        marks.openPaper(null, null)
        school.gate.countDown()
        until("the message") { marks.notice.value?.text == "Marks saved." }
        assertNull("the teacher had left", marks.marks.value)
    }

    @Test
    fun a_refusal_after_leaving_is_told() {
        openPaper()
        school.gate = CountDownLatch(1)
        school.refuse = true
        marks.setMark(11, "41")
        marks.saveMarks()
        until("the save is on its way") { school.sent.size == 1 }
        marks.openPaper(null, null)
        school.gate.countDown()
        until("the message") { marks.notice.value != null }
        assertFalse(marks.notice.value!!.ok)
        assertNull(marks.marks.value)
    }

    @Test
    fun an_exam_that_was_left_does_not_open_again_when_its_results_are_calculated() {
        marks.openResults(1)
        until("the results") { marks.results.value.page != null }
        school.gate = CountDownLatch(1)
        marks.resultsAction("calculate")
        until("it is on its way") { school.sent.size == 1 }
        marks.openResults(null)
        school.gate.countDown()
        until("the message") { marks.notice.value?.text == "Saved." }
        assertNull("the owner had left", marks.results.value.examId)
    }

    @Test
    fun a_leave_application_cannot_be_answered_twice() {
        school.gate = CountDownLatch(1)
        marks.decide(4, true)
        marks.decide(4, true)
        until("it is on its way") { school.sent.size == 1 }
        assertEquals(setOf(4L), marks.deciding.value)
        school.gate.countDown()
        until("the message") { marks.notice.value != null }
        assertEquals(1, school.sent.size)
        until("it can be answered again") { marks.deciding.value.isEmpty() }
    }

    @Test
    fun marks_do_not_change_under_a_save_and_a_changed_mark_is_a_new_request() {
        openPaper()
        school.gate = CountDownLatch(1)
        school.refuse = true
        marks.setMark(11, "41")
        marks.saveMarks()
        marks.setMark(12, "50")
        marks.saveMarks()
        until("the save is on its way") { school.sent.size == 1 }
        assertEquals("nothing is typed under a save", setOf(11L), marks.marks.value!!.edits.keys)
        school.gate.countDown()
        until("the refusal") { marks.marks.value?.save?.error != null }
        assertEquals("what was typed is still there", 41.0, marks.marks.value!!.edits[11]!!.marks!!, 0.0)
        school.refuse = false
        marks.setMark(11, "42")
        marks.saveMarks()
        until("saved") { marks.marks.value!!.edits.isEmpty() }
        assertNotEquals(school.keys[0], school.keys[1])
    }

    @Test
    fun checking_one_hand_in_keeps_the_ticks_of_the_class() {
        openCheck()
        teacher.setCheck(12, "done")
        teacher.openReview(teacher.check.value.data!!.students.first())
        teacher.decide(complete = true)
        until("the review is saved") { teacher.review.value == null && !teacher.check.value.loading }
        assertEquals(mapOf<Long, String?>(12L to "done"), teacher.checkMarks.value)
    }

    @Test
    fun a_late_answer_does_not_open_the_homework_again() {
        openCheck()
        school.gate = CountDownLatch(1)
        teacher.setCheck(12, "done")
        teacher.saveChecks()
        until("the save is on its way") { school.sent.size == 1 }
        teacher.openCheck(null)
        school.gate.countDown()
        until("the message") { teacher.notice.value != null }
        assertNull(teacher.checkFor.value)
    }
}
