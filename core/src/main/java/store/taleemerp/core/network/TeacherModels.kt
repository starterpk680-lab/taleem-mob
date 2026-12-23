package store.taleemerp.core.network

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/* Teacher app data (GET /api/v1/teacher/...). */

@Immutable
@Serializable
data class TeacherHome(
    val date: String,
    @SerialName("working_day") val workingDay: Boolean = true,
    val periods: List<TeacherPeriod> = emptyList(),
    val registers: List<Register> = emptyList(),
    @SerialName("attendance_mode") val attendanceMode: String = "daily",
    @SerialName("hand_ins_waiting") val handInsWaiting: Int = 0,
    @SerialName("diary_today") val diaryToday: Int = 0,
    val can: TeacherCan = TeacherCan(),
)

@Serializable
data class TeacherCan(val attendance: Boolean = false, val diary: Boolean = false, val homework: Boolean = false)

@Serializable
data class TeacherPeriod(
    val period: String? = null,
    val starts: String? = null,
    val ends: String? = null,
    val subject: String? = null,
    @SerialName("class") val className: String? = null,
    @SerialName("section_id") val sectionId: Long? = null,
    val room: String? = null,
    @SerialName("period_id") val periodId: Long? = null,
    /** Period attendance already taken today. */
    val taken: Boolean = false,
)

@Serializable
data class Register(
    @SerialName("section_id") val sectionId: Long,
    val label: String,
    val strength: Int = 0,
    val sheet: SheetCounts? = null,
)

@Serializable
data class SheetCounts(
    val present: Int = 0,
    val absent: Int = 0,
    val late: Int = 0,
    val leave: Int = 0,
    val locked: Boolean = false,
    val by: String? = null,
    val at: String? = null,
)

@Serializable
data class IdName(val id: Long, val name: String)

@Serializable
data class IdLabel(val id: Long, val label: String)

@Serializable
data class ValueLabel(val value: String, val label: String)

@Immutable
@Serializable
data class ClassOption(val id: Long, val name: String, val sections: List<IdName> = emptyList())

@Immutable
@Serializable
data class TeacherOptions(
    val today: String,
    @SerialName("has_session") val hasSession: Boolean = true,
    @SerialName("diary_classes") val diaryClasses: List<ClassOption> = emptyList(),
    @SerialName("homework_classes") val homeworkClasses: List<ClassOption> = emptyList(),
    val subjects: List<IdName> = emptyList(),
    @SerialName("submission_types") val submissionTypes: List<ValueLabel> = emptyList(),
)

@Immutable
@Serializable
data class RegisterSheet(
    val date: String,
    @SerialName("working_day") val workingDay: Boolean = true,
    val section: IdLabel,
    val students: List<RosterStudent> = emptyList(),
    val sheet: SheetCounts? = null,
    @SerialName("can_mark") val canMark: Boolean = true,
    @SerialName("needs_reason") val needsReason: Boolean = false,
    @SerialName("allow_late") val allowLate: Boolean = true,
    @SerialName("period_mode") val periodMode: Boolean = false,
    @SerialName("other_sections") val otherSections: List<IdLabel> = emptyList(),
)

@Serializable
data class RosterStudent(
    val id: Long,
    val name: String,
    @SerialName("roll_no") val rollNo: Int? = null,
    @SerialName("father_name") val fatherName: String? = null,
    val photo: String? = null,
    val status: String? = null,
    val remark: String? = null,
)

@Immutable
@Serializable
data class TeacherDiary(
    val id: Long,
    @SerialName("class_id") val classId: Long,
    @SerialName("section_id") val sectionId: Long? = null,
    @SerialName("subject_id") val subjectId: Long? = null,
    @SerialName("class") val className: String? = null,
    val section: String? = null,
    val subject: String? = null,
    val date: String,
    val title: String? = null,
    val body: String,
    val status: String,
    @SerialName("publish_at") val publishAt: String? = null,
    val author: String? = null,
    val attachments: List<Attachment> = emptyList(),
    @SerialName("can_manage") val canManage: Boolean = false,
)

@Immutable
@Serializable
data class Paged<T>(val data: List<T> = emptyList(), @SerialName("next_before_id") val nextBeforeId: Long? = null)

@Immutable
@Serializable
data class TeacherHomework(
    val id: Long,
    val title: String,
    val description: String? = null,
    @SerialName("class_id") val classId: Long,
    @SerialName("section_id") val sectionId: Long? = null,
    @SerialName("subject_id") val subjectId: Long? = null,
    @SerialName("class") val className: String? = null,
    val section: String? = null,
    val subject: String? = null,
    @SerialName("assigned_on") val assignedOn: String? = null,
    @SerialName("due_on") val dueOn: String,
    val author: String? = null,
    @SerialName("submission_type") val submissionType: String = "none",
    @SerialName("allow_resubmit") val allowResubmit: Boolean = true,
    val done: Int = 0,
    val waiting: Int = 0,
    @SerialName("handed_in") val handedIn: Int = 0,
    val attachments: List<Attachment> = emptyList(),
    @SerialName("can_manage") val canManage: Boolean = false,
) {
    val label: String get() = listOfNotNull(className?.let { c -> section?.let { "$c $it" } ?: c }, subject).joinToString(" · ")
}

@Immutable
@Serializable
data class CheckData(
    val homework: CheckHomework,
    val students: List<CheckStudent> = emptyList(),
    @SerialName("submissionCounts") val counts: SubmissionCounts = SubmissionCounts(),
    @SerialName("canCheck") val canCheck: Boolean = false,
)

@Immutable
@Serializable
data class CheckHomework(
    val id: Long,
    val title: String,
    val description: String? = null,
    @SerialName("class") val className: String? = null,
    val section: String? = null,
    val subject: String? = null,
    @SerialName("due_on") val dueOn: String,
    @SerialName("submission_type") val submissionType: String = "none",
    val attachments: List<Attachment> = emptyList(),
)

@Serializable
data class SubmissionCounts(val waiting: Int = 0, val returned: Int = 0, val completed: Int = 0, val total: Int = 0)

@Serializable
data class CheckStudent(
    val id: Long,
    val name: String,
    @SerialName("roll_no") val rollNo: Int? = null,
    val section: String? = null,
    val status: String? = null,
    val remark: String? = null,
    val submission: TeacherSubmission? = null,
)

@Immutable
@Serializable
data class TeacherSubmission(
    val id: Long,
    val status: String,
    val body: String? = null,
    val version: Int = 1,
    val by: String? = null,
    @SerialName("submitted_at") val submittedAt: String? = null,
    val late: Boolean = false,
    val feedback: String? = null,
    val attachments: List<Attachment> = emptyList(),
    val history: List<SubmissionEvent> = emptyList(),
) {
    val awaitingReview: Boolean get() = status == "submitted" || status == "resubmitted"
}

@Immutable
@Serializable
data class SubmissionEvent(
    val action: String,
    val by: String? = null,
    val note: String? = null,
    val at: String? = null,
    val attachments: List<Attachment> = emptyList(),
)

/** What every save returns: the website's own message. */
@Serializable
data class SaveResult(val message: String? = null)
