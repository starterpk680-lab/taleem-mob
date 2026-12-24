package store.taleemerp.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import store.taleemerp.app.ui.parent.hours
import store.taleemerp.app.ui.parent.resultMessage
import store.taleemerp.app.ui.parent.toDo
import store.taleemerp.app.ui.parent.whereabouts
import store.taleemerp.app.ui.teacher.dayNow
import store.taleemerp.app.ui.teacher.lessonsOf
import store.taleemerp.core.network.ChildSummaryBlock
import store.taleemerp.core.network.ExamResult
import store.taleemerp.core.network.HomeworkItem
import store.taleemerp.core.network.Period
import store.taleemerp.core.network.PortalSummary
import store.taleemerp.core.network.SubjectMark
import store.taleemerp.core.network.Submission
import store.taleemerp.core.network.SummaryChild
import store.taleemerp.core.network.TeacherHome
import store.taleemerp.core.network.TeacherPeriod
import store.taleemerp.core.network.Totals

/** What the homes say about the day follows the clock and never claims more than the school sent. */
class SchoolDayTest {
    private val day = "2026-12-24"
    private fun at(h: Int, m: Int = 0) = h * 60 + m
    private fun child(status: String?, periods: List<Period> = listOf(Period(4, time = "08:00–08:40"), Period(4, time = "12:20–13:00")), today: String = day) =
        PortalSummary(SummaryChild(1, "Ahmed Raza"), today = today, summary = ChildSummaryBlock(Totals(today = status)), timetableToday = periods)

    @Test fun a_child_is_at_school_only_until_the_last_lesson_is_over() {
        assertEquals("Ahmed is at school", whereabouts(child("present"), "Ahmed", day, at(9)))
        assertEquals("Ahmed was at school today", whereabouts(child("present"), "Ahmed", day, at(13)))
        assertEquals("no timetable, no claim", "Ahmed is present today", whereabouts(child("present", emptyList()), "Ahmed", day, at(20)))
        assertEquals("You are at school", whereabouts(child("present"), null, day, at(9)))
    }

    @Test fun other_marks_and_a_saved_copy_of_yesterday() {
        assertEquals("Ahmed came late today", whereabouts(child("late"), "Ahmed", day, at(9)))
        assertEquals("Ahmed is absent today", whereabouts(child("absent"), "Ahmed", day, at(9)))
        assertEquals("You are on leave today", whereabouts(child("leave"), null, day, at(9)))
        assertEquals("Attendance is not taken yet", whereabouts(child(null), "Ahmed", day, at(9)))
        assertEquals("Ahmed was at school on 23 Dec", whereabouts(child("present", today = "2026-12-23"), "Ahmed", day, at(9)))
        assertEquals("Ahmed was absent on 23 Dec", whereabouts(child("absent", today = "2026-12-23"), "Ahmed", day, at(9)))
    }

    @Test fun homework_is_to_do_until_it_is_handed_in_or_checked() {
        fun work(check: String? = null, status: String? = null) = HomeworkItem(1, "Essay", assignedOn = day, dueOn = day, check = check, submission = status?.let { Submission(1, it) })
        assertTrue(work().toDo)
        assertTrue("sent back", work(status = "returned").toDo)
        assertTrue(work(check = "not_done").toDo)
        assertFalse(work(check = "done").toDo)
        assertFalse(work(status = "submitted").toDo)
        assertFalse(work(status = "completed").toDo)
    }

    @Test fun a_shared_result_says_what_was_published() {
        val r = ExamResult(1, "First term", "2026-27", null, 403.0, 500.0, 80.6, "A", "pass", 2, null, "Good effort", listOf(SubjectMark("English", 100.0, 87.0, grade = "A"), SubjectMark("Islamiyat", 100.0, null, absent = true)))
        assertEquals("Ahmed Raza, First term, 2026-27\n403 of 500, 80.6%, Grade A, Pass\n2nd in class\n\nEnglish: 87 of 100, A\nIslamiyat: Absent", resultMessage("Ahmed Raza", r))
        assertEquals("nothing is made up", "First term", resultMessage(null, ExamResult(1, "First term")))
    }

    @Test fun lesson_times_as_the_website_sends_them() {
        assertEquals("08:00" to "08:40", Period(1, time = "08:00–08:40").hours())
        assertEquals("a period without times", null to null, Period(1, time = "–").hours())
        assertEquals(null to null, Period(1).hours())
    }

    private val lessons = listOf(TeacherPeriod("1", "08:00", "08:40", "Maths", "Class 3 A", 11), TeacherPeriod("3", "09:20", "10:00", "Urdu", "Class 5 B", 12))
    private fun teacher(periods: List<TeacherPeriod> = lessons, date: String = day, school: Boolean = true) = TeacherHome(date, school, periods)

    @Test fun the_teachers_header_follows_the_clock() {
        fun said(h: TeacherHome, now: Int) = dayNow(h, day, now).let { "${it.label} | ${it.title}" }
        assertEquals("Next, at 08:00 | Maths, Class 3 A", said(teacher(), at(7)))
        assertEquals("Now, until 08:40 | Maths, Class 3 A", said(teacher(), at(8, 39)))
        assertEquals("Next, at 09:20 | Urdu, Class 5 B", said(teacher(), at(8, 40)))
        assertEquals("Today | No more lessons", said(teacher(), at(10)))
        assertEquals("Today | No lessons on your timetable", said(teacher(emptyList()), at(9)))
        assertEquals("Today | Not a school day", said(teacher(school = false), at(9)))
        assertEquals("a saved copy says nothing about now", "Wed, 23 Dec | Pull down for today", said(teacher(date = "2026-12-23"), at(8, 10)))
    }

    @Test fun free_time_between_lessons_is_a_thin_row() {
        val line = lessonsOf(lessons)
        assertEquals(listOf("Maths", "Free", "Urdu"), line.map { it.title })
        assertEquals(listOf(false, true, false), line.map { it.isBreak })
        assertEquals("08:40" to "09:20", line[1].starts to line[1].ends)
    }
}
