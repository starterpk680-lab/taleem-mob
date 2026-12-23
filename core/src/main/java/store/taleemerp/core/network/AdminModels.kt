package store.taleemerp.core.network

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/* Owner / admin app data (GET /api/v1/admin/...). */

@Serializable
data class AdminDashboard(
    val date: String,
    val branch: IdName? = null,
    val session: IdName? = null,
    val stats: AdminStats = AdminStats(),
    val attendance: AttendanceToday? = null,
    val fees: FeesSummary? = null,
    @SerialName("hand_ins_waiting") val handInsWaiting: Int? = null,
    val can: AdminCan = AdminCan(),
)

@Serializable
data class AdminStats(
    val students: Int? = null,
    @SerialName("admissions_month") val admissionsMonth: Int? = null,
    val staff: Int? = null,
)

@Immutable
@Serializable
data class AttendanceToday(
    val sections: Int = 0,
    val taken: Int = 0,
    val present: Int = 0,
    val absent: Int = 0,
    val leave: Int = 0,
    val percent: Double? = null,
    val pending: List<IdLabel> = emptyList(),
    val staff: StaffToday? = null,
)

@Serializable
data class StaffToday(val present: Int = 0, val total: Int = 0)

@Serializable
data class FeesSummary(
    val today: Double = 0.0,
    val month: Double = 0.0,
    val outstanding: Double = 0.0,
    @SerialName("overdueStudents") val overdueStudents: Int = 0,
    @SerialName("expensesMonth") val expensesMonth: Double? = null,
    @SerialName("pendingExpenses") val pendingExpenses: Int = 0,
)

@Serializable
data class AdminCan(
    val students: Boolean = false,
    val staff: Boolean = false,
    val attendance: Boolean = false,
    @SerialName("mark_attendance") val markAttendance: Boolean = false,
    val fees: Boolean = false,
    val notices: Boolean = false,
    @SerialName("post_notice") val postNotice: Boolean = false,
)

@Serializable
data class StudentRow(
    val id: Long,
    val name: String,
    @SerialName("admission_no") val admissionNo: String? = null,
    @SerialName("father_name") val fatherName: String? = null,
    @SerialName("class") val className: String? = null,
    @SerialName("roll_no") val rollNo: Int? = null,
    val photo: String? = null,
)

@Immutable
@Serializable
data class StudentsPage(
    val data: List<StudentRow> = emptyList(),
    @SerialName("next_page") val nextPage: Int? = null,
    val total: Int = 0,
    val classes: List<ClassOption> = emptyList(),
)

@Serializable
data class GuardianContact(val name: String, val relation: String? = null, val phone: String? = null, @SerialName("alt_phone") val altPhone: String? = null, val primary: Boolean = false)

@Serializable
data class EmergencyContact(val name: String? = null, val phone: String? = null)

@Serializable
data class OpenInvoice(
    @SerialName("invoice_no") val invoiceNo: String? = null,
    val title: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    val balance: Double = 0.0,
    val overdue: Boolean = false,
)

@Immutable
@Serializable
data class StudentProfile(
    val id: Long,
    val name: String,
    @SerialName("admission_no") val admissionNo: String? = null,
    @SerialName("father_name") val fatherName: String? = null,
    val gender: String? = null,
    @SerialName("date_of_birth") val dateOfBirth: String? = null,
    @SerialName("admission_date") val admissionDate: String? = null,
    @SerialName("class") val className: String? = null,
    @SerialName("roll_no") val rollNo: Int? = null,
    val phone: String? = null,
    val address: String? = null,
    val photo: String? = null,
    val guardians: List<GuardianContact> = emptyList(),
    val emergency: EmergencyContact? = null,
    val attendance: Totals? = null,
    val fees: FeeTotals? = null,
    @SerialName("open_invoices") val openInvoices: List<OpenInvoice> = emptyList(),
    val result: LatestResult? = null,
)

@Serializable
data class StaffRow(
    val id: Long,
    val name: String,
    @SerialName("employee_no") val employeeNo: String? = null,
    val designation: String? = null,
    val department: String? = null,
    val phone: String? = null,
    val today: String? = null,
)

@Serializable
data class TodayReceipt(@SerialName("receipt_no") val receiptNo: String? = null, val student: String? = null, val amount: Double = 0.0, val method: String? = null, val at: String? = null)

@Serializable
data class OverdueFamily(
    @SerialName("student_id") val studentId: Long,
    val name: String? = null,
    @SerialName("admission_no") val admissionNo: String? = null,
    @SerialName("class") val className: String? = null,
    val balance: Double = 0.0,
    @SerialName("oldest_due") val oldestDue: String? = null,
    val invoices: Int = 0,
    val guardian: String? = null,
    val phone: String? = null,
)

@Immutable
@Serializable
data class FeesBoard(val summary: FeesSummary? = null, val today: List<TodayReceipt> = emptyList(), val overdue: List<OverdueFamily> = emptyList())

@Immutable
@Serializable
data class AdminNotice(
    val id: Long,
    val title: String,
    val body: String,
    val audience: String,
    @SerialName("audience_label") val audienceLabel: String? = null,
    val classes: List<String> = emptyList(),
    val pinned: Boolean = false,
    @SerialName("publish_on") val publishOn: String,
    @SerialName("expires_on") val expiresOn: String? = null,
    val state: String = "live",
    val author: String? = null,
    val attachments: List<Attachment> = emptyList(),
)

@Serializable
data class NoticeCan(val create: Boolean = false, val delete: Boolean = false)

@Immutable
@Serializable
data class NoticesBoard(
    val data: List<AdminNotice> = emptyList(),
    val audiences: List<ValueLabel> = emptyList(),
    val classes: List<IdName> = emptyList(),
    val today: String = "",
    val can: NoticeCan = NoticeCan(),
)

/* ------------------------------------------------------------------ Admission (Phase 2) */

@Serializable
data class AdmissionSession(val id: Long, val name: String)

@Serializable
data class AdmissionSection(val id: Long, val name: String, val capacity: Int? = null)

@Immutable
@Serializable
data class AdmissionClass(val id: Long, val name: String, val sections: List<AdmissionSection> = emptyList())

@Serializable
data class AdmissionFeeHead(val id: Long, val name: String, val code: String? = null, val frequency: String? = null)

@Serializable
data class AdmissionSettings(
    @SerialName("require_b_form") val requireBForm: Boolean = false,
    @SerialName("require_photo") val requirePhoto: Boolean = false,
)

@Serializable
data class AdmissionUsage(val used: Int = 0, val limit: Int? = null)

/** The website's admission form options (GET /api/v1/admin/students/new). */
@Immutable
@Serializable
data class AdmissionForm(
    val session: AdmissionSession? = null,
    val classes: List<AdmissionClass> = emptyList(),
    val feeHeads: List<AdmissionFeeHead> = emptyList(),
    /** { classId: { feeHeadId: amount } }; the website sends [] when there are none. */
    val classDefaults: kotlinx.serialization.json.JsonElement? = null,
    val settings: AdmissionSettings = AdmissionSettings(),
    val usage: AdmissionUsage? = null,
) {
    /** Class fee structure for one class: fee head id → amount. */
    fun defaultsFor(classId: Long): Map<Long, Double> {
        val all = classDefaults as? kotlinx.serialization.json.JsonObject ?: return emptyMap()
        val row = all[classId.toString()] as? kotlinx.serialization.json.JsonObject ?: return emptyMap()
        return row.mapNotNull { (k, v) -> k.toLongOrNull()?.let { id -> (v as? kotlinx.serialization.json.JsonPrimitive)?.content?.toDoubleOrNull()?.let { id to it } } }.toMap()
    }

    /** True when the school's plan has no room for another student. */
    val full: Boolean get() = usage?.limit?.let { usage.used >= it } ?: false
}

@Serializable
data class AdmittedStudent(
    val id: Long,
    val name: String,
    @SerialName("admission_no") val admissionNo: String? = null,
    @SerialName("class") val className: String? = null,
    @SerialName("roll_no") val rollNo: Int? = null,
)

@Serializable
data class AdmitResult(val message: String? = null, val student: AdmittedStudent? = null)
