package store.taleemerp.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import store.taleemerp.app.navigation.RoleNav
import store.taleemerp.app.ui.admin.StaffDayState
import store.taleemerp.core.network.ApiClient
import store.taleemerp.core.network.ExamResultsPage
import store.taleemerp.core.network.StaffDay

class StaffResultsTest {
    @Test
    fun countsPresentLateAndHalfDayAsPresent() {
        val s = StaffDayState(rows = listOf("present", "late", "half_day", "absent", "leave").mapIndexed { i, st -> i.toLong() to StaffDay(i.toLong(), "S$i", status = st) }.toMap())
        assertEquals(3, s.present)
    }

    @Test
    fun readsTheWebsiteResultsPage() {
        val p = ApiClient.json.decodeFromString(ExamResultsPage.serializer(), """
            {"exam":{"id":3,"name":"Mid-term","published":false,"published_at":null},"classes":[{"id":1,"name":"Class 3"}],"classId":1,
             "subjects":[{"paper_id":1,"name":"English","total":100}],
             "results":[{"id":9,"student_id":2,"name":"Ahmed","admission_no":"A-1","roll_no":1,"section":"A","obtained":160.0,"total":200.0,"percentage":80.0,
               "grade":"A+","result":"pass","failed_subjects":0,"position_class":1,"position_section":1,"marks":{"1":90},"failed":[],"attendance":null,"remarks":null}],
             "summary":{"students":1,"pass":1,"fail":0,"incomplete":0,"average":80.0,"highest":80.0,"calculated_at":"2026-12-12T10:00:00+05:00"},
             "can":{"calculate":true,"publish":true,"print":true,"remarks":true}}
        """.trimIndent())
        assertEquals(80.0, p.results[0].percentage!!, 0.0)
        assertTrue(p.can.publish)
    }

    @Test
    fun staffAttendanceIsAnAppScreenForAdmins() {
        val items = RoleNav.items("staff", true, emptyList(), listOf("attendance"))
        assertTrue(items.any { it.key == "staff-attendance" && !it.web })
    }
}
