package store.taleemerp.core.network

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Attachment(val name: String, val url: String, val mime: String? = null, val size: Long? = null)

@Serializable
data class Totals(
    val present: Int = 0,
    val absent: Int = 0,
    val late: Int = 0,
    val leave: Int = 0,
    val total: Int = 0,
    val percent: Double? = null,
    val today: String? = null,
)

@Serializable
data class LastPaid(@SerialName("paid_on") val paidOn: String? = null, val amount: Double = 0.0)

@Serializable
data class FeeTotals(
    val balance: Double = 0.0,
    val overdue: Double = 0.0,
    @SerialName("next_due") val nextDue: String? = null,
    @SerialName("last_paid") val lastPaid: LastPaid? = null,
)

@Serializable
data class LatestResult(val exam: String, val percentage: Double? = null, val grade: String? = null, val result: String? = null, val position: Int? = null)

@Serializable
data class ChildSummaryBlock(val attendance: Totals = Totals(), val fees: FeeTotals? = null, val result: LatestResult? = null)

@Serializable
data class Modules(val fees: Boolean = false, val exams: Boolean = false, val homework: Boolean = false, val notices: Boolean = false)

@Serializable
data class SummaryChild(
    val id: Long,
    val name: String,
    @SerialName("admission_no") val admissionNo: String? = null,
    @SerialName("class") val className: String? = null,
    val status: String = "active",
    @SerialName("photo_url") val photoUrl: String? = null,
)

@Serializable
data class Period(
    val day: Int,
    @SerialName("period_id") val periodId: Long? = null,
    val period: String? = null,
    val time: String? = null,
    val subject: String? = null,
    val teacher: String? = null,
    val room: String? = null,
)

@Immutable
@Serializable
data class HomeworkItem(
    val id: Long,
    val title: String,
    val description: String? = null,
    val subject: String? = null,
    @SerialName("assigned_on") val assignedOn: String,
    @SerialName("due_on") val dueOn: String,
    val check: String? = null,
    val attachments: List<Attachment> = emptyList(),
    /** What the family may hand in: none, text, photo, document or any. */
    @SerialName("submission_type") val submissionType: String = "none",
    @SerialName("allow_resubmit") val allowResubmit: Boolean = true,
    val submission: Submission? = null,
) {
    val takesHandIn: Boolean get() = submissionType != "none"

    /** Whether the family can (still) send work for this homework. */
    val canHandIn: Boolean get() = takesHandIn && when (submission?.status) {
        null, "returned" -> true
        "completed" -> false
        else -> allowResubmit
    }
}

/** A hand-in as the teacher sees it: submitted, resubmitted, returned or completed. */
@Immutable
@Serializable
data class Submission(
    val id: Long,
    val status: String,
    val body: String? = null,
    val attachments: List<Attachment> = emptyList(),
    val version: Int = 1,
    @SerialName("submitted_at") val submittedAt: String? = null,
    val feedback: String? = null,
    @SerialName("reviewed_at") val reviewedAt: String? = null,
)

@Serializable
data class SubmissionResponse(val submission: Submission)

@Immutable
@Serializable
data class DiaryItem(
    val id: Long,
    val date: String,
    val subject: String? = null,
    val title: String? = null,
    val body: String,
    val teacher: String? = null,
    val attachments: List<Attachment> = emptyList(),
)

@Serializable
data class NoticeItem(
    val id: Long,
    val title: String,
    val body: String? = null,
    @SerialName("publish_on") val publishOn: String,
    @SerialName("is_pinned") val isPinned: Boolean = false,
    val attachment: Attachment? = null,
)

@Immutable
@Serializable
data class PortalSummary(
    val child: SummaryChild,
    val modules: Modules = Modules(),
    val today: String,
    val summary: ChildSummaryBlock = ChildSummaryBlock(),
    @SerialName("timetable_today") val timetableToday: List<Period> = emptyList(),
    @SerialName("homework_due") val homeworkDue: List<HomeworkItem> = emptyList(),
    @SerialName("homework_due_count") val homeworkDueCount: Int = 0,
    val diary: List<DiaryItem> = emptyList(),
    val notices: List<NoticeItem> = emptyList(),
)

@Immutable
@Serializable
data class DiaryPage(val data: List<DiaryItem> = emptyList(), @SerialName("next_before") val nextBefore: String? = null)

@Immutable
@Serializable
data class HomeworkPage(val today: String, val upcoming: List<HomeworkItem> = emptyList(), val past: List<HomeworkItem> = emptyList())

@Serializable
data class DayMark(val status: String, val remark: String? = null)

@Serializable
data class MissedPeriod(val date: String, val period: String? = null, val subject: String? = null)

@Immutable
@Serializable
data class AttendanceMonth(
    val month: String,
    val days: Map<String, DayMark> = emptyMap(),
    val monthTotals: Totals = Totals(),
    val sessionTotals: Totals? = null,
    val session: String? = null,
    val today: String,
    val missedPeriods: List<MissedPeriod>? = null,
)

@Serializable
data class SubjectMark(
    val subject: String,
    val total: Double? = null,
    val obtained: Double? = null,
    val absent: Boolean = false,
    val grade: String? = null,
    val pass: Boolean? = null,
    val entered: Boolean = true,
)

@Immutable
@Serializable
data class ExamResult(
    @SerialName("exam_id") val examId: Long,
    val exam: String,
    val session: String? = null,
    val date: String? = null,
    val obtained: Double? = null,
    val total: Double? = null,
    val percentage: Double? = null,
    val grade: String? = null,
    val result: String? = null,
    @SerialName("position_class") val positionClass: Int? = null,
    @SerialName("position_section") val positionSection: Int? = null,
    val remarks: String? = null,
    val subjects: List<SubjectMark> = emptyList(),
)

@Serializable
data class InvoiceLine(val name: String, val amount: Double = 0.0)

@Immutable
@Serializable
data class Invoice(
    val id: Long,
    @SerialName("invoice_no") val invoiceNo: String,
    val title: String? = null,
    val period: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    val total: Double = 0.0,
    val paid: Double = 0.0,
    val balance: Double = 0.0,
    val status: String = "unpaid",
    val items: List<InvoiceLine> = emptyList(),
)

@Serializable
data class Receipt(val group: String, @SerialName("receipt_no") val receiptNo: String, @SerialName("paid_on") val paidOn: String? = null, val amount: Double = 0.0, val method: String? = null)

@Immutable
@Serializable
data class FeesPage(val totals: FeeTotals = FeeTotals(), val invoices: List<Invoice> = emptyList(), val receipts: List<Receipt> = emptyList())

@Immutable
@Serializable
data class ListOf<T>(val data: List<T> = emptyList())
