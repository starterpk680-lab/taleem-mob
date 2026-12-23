package store.taleemerp.core.network

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/* The website's fee pages as JSON (Phase 3): collect fee, receipts, expenses. */

@Serializable
data class FeeSearchStudent(
    val id: Long,
    val name: String,
    @SerialName("admission_no") val admissionNo: String? = null,
    @SerialName("father_name") val fatherName: String? = null,
    @SerialName("class") val className: String? = null,
    val balance: Double = 0.0,
)

@Immutable
@Serializable
data class FeeSearch(val students: List<FeeSearchStudent> = emptyList())

@Serializable
data class OpenFeeInvoice(
    val id: Long,
    @SerialName("invoice_no") val invoiceNo: String? = null,
    val title: String? = null,
    @SerialName("due_date") val dueDate: String? = null,
    val total: Double = 0.0,
    val paid: Double = 0.0,
    @SerialName("late_fee") val lateFee: Double = 0.0,
    val balance: Double = 0.0,
    val overdue: Boolean = false,
)

@Immutable
@Serializable
data class FamilyChild(
    val id: Long,
    val name: String,
    @SerialName("admission_no") val admissionNo: String? = null,
    @SerialName("class") val className: String? = null,
    val status: String? = null,
    val invoices: List<OpenFeeInvoice> = emptyList(),
)

@Serializable
data class GuardianRef(val name: String? = null, val relation: String? = null)

@Serializable
data class CollectCan(val discount: Boolean = false, val message: Boolean = false)

@Serializable
data class RecentReceipt(
    @SerialName("receipt_no") val receiptNo: String? = null,
    @SerialName("receipt_group") val receiptGroup: String? = null,
    val student: String? = null,
    val amount: Double = 0.0,
    val status: String? = null,
    val at: String? = null,
)

/** GET /api/v1/admin/fees/collect?student= */
@Immutable
@Serializable
data class CollectPage(
    val family: List<FamilyChild> = emptyList(),
    val guardian: GuardianRef? = null,
    val methods: Map<String, String> = emptyMap(),
    val today: String? = null,
    val recent: List<RecentReceipt> = emptyList(),
    val can: CollectCan = CollectCan(),
)

@Serializable
data class CollectedReceipt(
    val group: String,
    val amount: Double = 0.0,
    val discount: Double = 0.0,
    @SerialName("student_id") val studentId: Long? = null,
    val student: String? = null,
    @SerialName("paid_on") val paidOn: String? = null,
    val balance: Double = 0.0,
    @SerialName("pdf_url") val pdfUrl: String? = null,
)

@Serializable
data class CollectResult(val message: String? = null, val receipt: CollectedReceipt? = null)

@Serializable
data class FeeReminder(val text: String = "", val phone: String? = null, val whatsapp: String? = null)

@Serializable
data class PaymentStudent(val id: Long, val name: String, @SerialName("admission_no") val admissionNo: String? = null)

@Serializable
data class PaymentRow(
    val id: Long,
    @SerialName("receipt_no") val receiptNo: String? = null,
    @SerialName("receipt_group") val receiptGroup: String,
    @SerialName("paid_on") val paidOn: String? = null,
    val amount: Double = 0.0,
    val discount: Double = 0.0,
    val method: String? = null,
    val reference: String? = null,
    val status: String = "valid",
    @SerialName("reverse_reason") val reverseReason: String? = null,
    val student: PaymentStudent? = null,
    val by: String? = null,
    @SerialName("pdf_url") val pdfUrl: String? = null,
)

/** A Laravel page of rows (paginate()). */
@Immutable
@Serializable
data class WebPage<T>(
    val data: List<T> = emptyList(),
    @SerialName("current_page") val currentPage: Int = 1,
    @SerialName("last_page") val lastPage: Int = 1,
    val total: Int = 0,
)

@Serializable
data class PaymentTotals(val amount: Double = 0.0, val discount: Double = 0.0, val count: Int = 0)

@Serializable
data class ReverseCan(val reverse: Boolean = false)

/** GET /api/v1/admin/fees/payments */
@Serializable
data class PaymentsPage(
    val items: WebPage<PaymentRow> = WebPage(),
    val totals: PaymentTotals = PaymentTotals(),
    val can: ReverseCan = ReverseCan(),
)

@Serializable
data class ExpenseRow(
    val id: Long,
    @SerialName("spent_on") val spentOn: String? = null,
    val amount: Double = 0.0,
    val category: String? = null,
    val payee: String? = null,
    val method: String? = null,
    val reference: String? = null,
    val description: String? = null,
    val status: String = "approved",
    @SerialName("reject_reason") val rejectReason: String? = null,
    val attachment: String? = null,
    val by: String? = null,
)

@Serializable
data class ExpenseTotals(val approved: Double = 0.0, val pending: Double = 0.0)

@Serializable
data class CategoryTotal(val name: String, val total: Double = 0.0)

@Serializable
data class ExpenseCategoryRef(val id: Long, val name: String, @SerialName("is_active") val isActive: Boolean = true)

@Serializable
data class ExpenseCan(val create: Boolean = false, val edit: Boolean = false, val delete: Boolean = false, val approve: Boolean = false)

/** GET /api/v1/admin/expenses */
@Immutable
@Serializable
data class ExpensesPage(
    val items: WebPage<ExpenseRow> = WebPage(),
    val totals: ExpenseTotals = ExpenseTotals(),
    val byCategory: List<CategoryTotal> = emptyList(),
    val categories: List<ExpenseCategoryRef> = emptyList(),
    val methods: Map<String, String> = emptyMap(),
    val approval: Boolean = false,
    val can: ExpenseCan = ExpenseCan(),
)

@Serializable
data class ExpenseSaved(val message: String? = null)
