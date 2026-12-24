package store.taleemerp.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import store.taleemerp.core.designsystem.Lesson
import store.taleemerp.core.designsystem.LessonState
import store.taleemerp.core.designsystem.canBlur
import store.taleemerp.core.designsystem.lessonProgress
import store.taleemerp.core.designsystem.lessonStates
import store.taleemerp.core.designsystem.minutesLeft
import store.taleemerp.core.designsystem.withFreeTime

class PartsLogicTest {
    private val day = listOf(Lesson("08:00", "08:40", "English"), Lesson("08:40:00", "09:20:00", "Maths"), Lesson("09:20", "09:40", "Break", isBreak = true), Lesson("09:40", "10:20", "Urdu"))
    private fun at(h: Int, m: Int) = h * 60 + m

    @Test fun the_day_follows_the_clock() {
        val (done, now, later) = Triple(LessonState.Done, LessonState.Now, LessonState.Later)
        assertEquals(listOf(later, later, later, later), lessonStates(day, at(7, 59)))
        assertEquals(listOf(now, later, later, later), lessonStates(day, at(8, 0)))
        assertEquals("a lesson ends when the next one starts", listOf(done, now, later, later), lessonStates(day, at(8, 40)))
        assertEquals(listOf(done, done, now, later), lessonStates(day, at(9, 30)))
        assertEquals(listOf(done, done, done, done), lessonStates(day, at(10, 20)))
    }

    @Test fun progress_and_minutes_left() {
        assertEquals(0.5f, lessonProgress(day[0], at(8, 20)), 0.001f)
        assertEquals(20, minutesLeft(day[0], at(8, 20)))
        assertEquals(0f, lessonProgress(day[0], at(7, 0)), 0f)
        assertEquals(1f, lessonProgress(day[0], at(12, 0)), 0f)
        assertEquals(0, minutesLeft(day[0], at(12, 0)))
    }

    @Test fun a_lesson_without_times_is_never_shown_as_running() {
        val odd = listOf(Lesson(null, null, "Library"), Lesson("soon", "09:00", "Games"), Lesson("10:00", "09:00", "Wrong way round"))
        assertEquals(LessonState.Later, lessonStates(odd, at(8, 30))[0])
        assertEquals(LessonState.Later, lessonStates(odd, at(8, 30))[1])
        assertEquals(0f, lessonProgress(odd[2], at(9, 30)), 0f)
    }

    @Test fun time_without_a_lesson_is_shown_from_ten_minutes_on() {
        val lessons = listOf(Lesson("08:00", "08:40", "English"), Lesson("08:45", "09:20", "Maths"), Lesson("09:50", "10:20", "Urdu"), Lesson(null, null, "Games"), Lesson("10:00", "11:00", "At the same time"))
        assertEquals(listOf("English", "Maths", "No class", "Urdu", "Games", "At the same time"), withFreeTime(lessons).map { it.title })
        assertEquals("09:20" to "09:50", withFreeTime(lessons)[2].let { it.starts to it.ends })
        assertEquals(emptyList<Lesson>(), withFreeTime(emptyList()))
    }

    @Test fun only_newer_phones_with_enough_memory_blur() {
        val (small, big) = 3_900_000_000L to 5_600_000_000L // as phones with 4 and 6 GB report it
        assertTrue(canBlur(32, lowMemory = false, big, hardwareDrawn = true))
        assertFalse("a cheap phone scrolls better without", canBlur(34, lowMemory = false, small, hardwareDrawn = true))
        assertFalse("Android 12.0 does not renew the blur", canBlur(31, lowMemory = false, big, hardwareDrawn = true))
        assertFalse("little memory", canBlur(34, lowMemory = true, big, hardwareDrawn = true))
        assertFalse(canBlur(34, lowMemory = false, big, hardwareDrawn = false))
    }
}
