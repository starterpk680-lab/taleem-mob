package store.taleemerp.core.network

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/* ------------------------------------------------------------ Marks entry (teacher) */

@Immutable
@Serializable
data class TeacherExams(val exams: List<TeacherExam> = emptyList())

@Immutable
@Serializable
data class TeacherExam(val id: Long, val name: String, val published: Boolean = false, val from: String? = null, val to: String? = null, val papers: List<TeacherPaper> = emptyList())

@Serializable
data class TeacherPaper(
    val id: Long,
    @SerialName("class") val className: String? = null,
    val subject: String? = null,
    val date: String? = null,
    @SerialName("total_marks") val totalMarks: Double = 0.0,
    val entered: Int = 0,
    val students: Int = 0,
)

@Immutable
@Serializable
data class MarksSheet(val exam: MarksExam, val paper: MarksPaper, val students: List<MarksStudent> = emptyList())

@Serializable
data class MarksExam(val id: Long, val name: String, val published: Boolean = false)

@Serializable
data class MarksPaper(
    val id: Long,
    @SerialName("class") val className: String? = null,
    val subject: String? = null,
    @SerialName("total_marks") val totalMarks: Double = 0.0,
    @SerialName("pass_marks") val passMarks: Double? = null,
    val date: String? = null,
)

@Serializable
data class MarksStudent(
    val id: Long,
    val name: String,
    @SerialName("roll_no") val rollNo: Int? = null,
    val section: String? = null,
    val marks: Double? = null,
    @SerialName("is_absent") val isAbsent: Boolean = false,
    val remark: String? = null,
)

@Serializable
data class MarksSaved(val saved: Int = 0, val at: String? = null)

/* ------------------------------------------------------------ Period attendance (teacher) */

@Immutable
@Serializable
data class PeriodSheet(
    val date: String,
    val section: IdLabel,
    val period: PeriodInfo,
    val students: List<PeriodStudent> = emptyList(),
    val sheet: PeriodTaken? = null,
    val canMark: Boolean = false,
    val allowLate: Boolean = true,
)

@Serializable
data class PeriodInfo(val id: Long, val name: String? = null, val time: String? = null, val subject: String? = null)

@Serializable
data class PeriodStudent(val id: Long, val name: String, @SerialName("roll_no") val rollNo: Int? = null, val status: String? = null, val daily: String? = null)

@Serializable
data class PeriodTaken(val by: String? = null, val at: String? = null)

/* ------------------------------------------------------------ Leave (staff) */

@Immutable
@Serializable
data class LeavePage(
    val items: List<LeaveItem> = emptyList(),
    val pendingCount: Int = 0,
    val types: List<LeaveTypeRow> = emptyList(),
    val me: LeaveMe? = null,
    val can: LeaveCan = LeaveCan(),
    val today: String = "",
)

@Serializable
data class LeaveItem(
    val id: Long,
    val employee: LeaveEmployee? = null,
    val type: String? = null,
    val from: String,
    val to: String,
    val days: Double = 0.0,
    @SerialName("half_day") val halfDay: Boolean = false,
    val reason: String? = null,
    val status: String,
    @SerialName("decided_by") val decidedBy: String? = null,
    @SerialName("decision_note") val decisionNote: String? = null,
    val mine: Boolean = false,
)

@Serializable
data class LeaveEmployee(val id: Long, val name: String, val designation: String? = null)

@Serializable
data class LeaveTypeRow(val id: Long, val name: String, @SerialName("days_per_year") val daysPerYear: Double = 0.0, @SerialName("is_paid") val isPaid: Boolean = true, @SerialName("is_active") val isActive: Boolean = true)

@Immutable
@Serializable
data class LeaveMe(val id: Long, val name: String, val balance: List<LeaveBalance> = emptyList())

@Serializable
data class LeaveBalance(val type: String, val allowed: Double = 0.0, val used: Double = 0.0, val pending: Double = 0.0, val remaining: Double = 0.0, val paid: Boolean = true)

@Serializable
data class LeaveCan(val approve: Boolean = false, val apply: Boolean = false)

/* ------------------------------------------------------------ Calendar */

@Immutable
@Serializable
data class EventsPage(
    val month: String,
    val events: List<EventItem> = emptyList(),
    val types: Map<String, String> = emptyMap(),
    val today: String = "",
    val can: EventCan = EventCan(),
)

@Serializable
data class EventItem(
    val id: Long,
    val title: String,
    val type: String = "event",
    val description: String? = null,
    @SerialName("starts_on") val startsOn: String,
    @SerialName("ends_on") val endsOn: String,
    @SerialName("start_time") val startTime: String? = null,
    @SerialName("end_time") val endTime: String? = null,
    val location: String? = null,
    val audience: String? = null,
)

@Serializable
data class EventCan(val create: Boolean = false, val delete: Boolean = false)

/* ------------------------------------------------------------ Library */

@Immutable
@Serializable
data class ChildLibrary(val today: String = "", val data: List<ChildBook> = emptyList())

@Serializable
data class ChildBook(
    val id: Long,
    val title: String? = null,
    val author: String? = null,
    @SerialName("issued_on") val issuedOn: String,
    @SerialName("due_on") val dueOn: String,
    @SerialName("returned_on") val returnedOn: String? = null,
    val overdue: Boolean = false,
    val fine: Double = 0.0,
)

@Immutable
@Serializable
data class LibraryPage(
    val books: LaravelPage<LibraryBookRow> = LaravelPage(),
    val issues: List<LibraryIssueRow> = emptyList(),
    val stats: LibraryStats = LibraryStats(),
    val can: LibraryCan = LibraryCan(),
    val today: String = "",
)

@Immutable
@Serializable
data class LaravelPage<T>(val data: List<T> = emptyList(), @SerialName("current_page") val currentPage: Int = 1, @SerialName("last_page") val lastPage: Int = 1, val total: Int = 0)

@Serializable
data class LibraryBookRow(val id: Long, val title: String, val author: String? = null, @SerialName("accession_no") val accessionNo: String? = null, val copies: Int = 0, val out: Int = 0, val available: Int = 0)

@Serializable
data class LibraryIssueRow(
    val id: Long,
    val book: String? = null,
    val borrower: String? = null,
    @SerialName("borrower_type") val borrowerType: String? = null,
    @SerialName("issued_on") val issuedOn: String,
    @SerialName("due_on") val dueOn: String,
    val overdue: Boolean = false,
    val fine: Double = 0.0,
)

@Serializable
data class LibraryStats(val titles: Int = 0, val copies: Int = 0, val out: Int = 0, val overdue: Int = 0)

@Serializable
data class LibraryCan(val issue: Boolean = false)

@Serializable
data class Borrower(val type: String, val id: Long, val name: String, val detail: String? = null)

/* ------------------------------------------------------------ Owner views */

@Serializable
data class CertificatesPage(val issued: LaravelPage<CertificateRow> = LaravelPage())

@Serializable
data class CertificateRow(val id: Long, @SerialName("serial_no") val serialNo: String? = null, val title: String? = null, val student: String? = null, @SerialName("issued_on") val issuedOn: String? = null, val by: String? = null)

@Immutable
@Serializable
data class InventoryPage(val items: List<InventoryRow> = emptyList(), val lowCount: Int = 0)

@Serializable
data class InventoryRow(val id: Long, val name: String, val category: String? = null, val unit: String? = null, val location: String? = null, @SerialName("min_stock") val minStock: Double = 0.0, val stock: Double = 0.0, val low: Boolean = false)

@Immutable
@Serializable
data class ClassesPage(val classes: List<ClassRow> = emptyList())

@Immutable
@Serializable
data class ClassRow(val id: Long, val name: String, val status: String? = null, val sections: List<SectionRow> = emptyList())

@Serializable
data class SectionRow(val id: Long, val name: String, val room: String? = null, val capacity: Int? = null, @SerialName("class_teacher") val classTeacher: String? = null)

@Immutable
@Serializable
data class AdminExamsPage(val exams: List<AdminExamRow> = emptyList())

@Serializable
data class AdminExamRow(
    val id: Long,
    val name: String,
    @SerialName("type_label") val typeLabel: String? = null,
    @SerialName("start_date") val startDate: String? = null,
    @SerialName("end_date") val endDate: String? = null,
    @SerialName("published_at") val publishedAt: String? = null,
    val papers: Int = 0,
    val results: Int = 0,
    @SerialName("marks_entered") val marksEntered: Int = 0,
)

@Immutable
@Serializable
data class ReportsIndex(val groups: List<ReportGroup> = emptyList())

@Immutable
@Serializable
data class ReportGroup(val key: String, val label: String, val reports: List<ReportLink> = emptyList())

@Serializable
data class ReportLink(val key: String, val title: String, val description: String? = null)

@Serializable
data class ReportPage(val report: ReportMeta, val result: ReportResult = ReportResult())

@Serializable
data class ReportMeta(val key: String, val title: String, val description: String? = null)

@Immutable
@Serializable
data class ReportResult(val columns: List<ReportColumn> = emptyList(), val rows: List<JsonObject> = emptyList(), val totals: JsonObject? = null, val note: String? = null)

@Serializable
data class ReportColumn(val key: String, val label: String, val type: String = "text")
