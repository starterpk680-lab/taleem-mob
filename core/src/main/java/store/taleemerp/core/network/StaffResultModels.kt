package store.taleemerp.core.network

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/* Phase 4: staff attendance and exam results (the website's own pages as JSON). */

@Serializable
data class StaffDay(
    val id: Long,
    val name: String,
    @SerialName("employee_no") val employeeNo: String? = null,
    val designation: String? = null,
    @SerialName("is_teacher") val isTeacher: Boolean = false,
    val status: String? = null,
    @SerialName("check_in") val checkIn: String? = null,
    @SerialName("check_out") val checkOut: String? = null,
    val remark: String? = null,
)

/** GET /api/v1/admin/staff-attendance?date= */
@Immutable
@Serializable
data class StaffAttendancePage(
    val date: String,
    val today: String? = null,
    val workingDay: Boolean = true,
    val staff: List<StaffDay> = emptyList(),
    val statuses: Map<String, String> = emptyMap(),
    val marked: Boolean = false,
    val canMark: Boolean = false,
)

@Serializable
data class StaffSaved(val message: String? = null, val present: Int = 0, val total: Int = 0)

@Serializable
data class ResultExam(val id: Long, val name: String, val published: Boolean = false, @SerialName("published_at") val publishedAt: String? = null)

@Serializable
data class ResultRow(
    val id: Long,
    @SerialName("student_id") val studentId: Long,
    val name: String? = null,
    @SerialName("admission_no") val admissionNo: String? = null,
    @SerialName("roll_no") val rollNo: Int? = null,
    val section: String? = null,
    val obtained: Double? = null,
    val total: Double? = null,
    val percentage: Double? = null,
    val grade: String? = null,
    val result: String? = null,
    @SerialName("failed_subjects") val failedSubjects: Int? = null,
    @SerialName("position_class") val positionClass: Int? = null,
)

@Serializable
data class ResultSummary(
    val students: Int = 0,
    val pass: Int = 0,
    val fail: Int = 0,
    val incomplete: Int = 0,
    val average: Double? = null,
    val highest: Double? = null,
    @SerialName("calculated_at") val calculatedAt: String? = null,
)

@Serializable
data class ResultCan(val calculate: Boolean = false, val publish: Boolean = false, val print: Boolean = false, val remarks: Boolean = false)

/** GET /api/v1/admin/exams/{exam}/results?class= */
@Immutable
@Serializable
data class ExamResultsPage(
    val exam: ResultExam,
    val classes: List<IdName> = emptyList(),
    val classId: Long? = null,
    val results: List<ResultRow> = emptyList(),
    val summary: ResultSummary = ResultSummary(),
    val can: ResultCan = ResultCan(),
)
