package store.taleemerp.app.ui.office

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import store.taleemerp.core.network.ClassOption
import store.taleemerp.core.network.IdLabel
import store.taleemerp.core.network.IdName
import store.taleemerp.core.network.Period
import store.taleemerp.core.network.WebPage

/* What the website's own pages say, as the app gets it (/api/v1/admin/…). */

/** PHP sends an empty list as [], a filled one as {…}. */
internal fun JsonElement?.asMap(): Map<String, JsonElement> = this as? JsonObject ?: emptyMap()

@Immutable
@Serializable
data class Subject(val id: Long, val name: String, val code: String = "", val type: String = "theory", @SerialName("is_optional") val isOptional: Boolean = false, val classes: Int = 0)

@Immutable
@Serializable
data class MayEdit(val create: Boolean = false, val edit: Boolean = false, val delete: Boolean = false)

@Immutable
@Serializable
data class SubjectsPage(val subjects: List<Subject> = emptyList(), val types: Map<String, String> = emptyMap(), val can: MayEdit = MayEdit())

@Immutable
@Serializable
data class BellPeriod(val id: Long, val name: String = "", @SerialName("starts_at") val starts: String = "", @SerialName("ends_at") val ends: String = "", @SerialName("is_break") val isBreak: Boolean = false)

@Immutable
@Serializable
data class TimetableCell(
    val id: Long, val day: Int, @SerialName("period_id") val periodId: Long,
    val subject: String? = null, val teacher: String? = null, val room: String? = null, val section: String? = null,
)

@Immutable
@Serializable
data class TimetableFilters(val section: Long? = null, val teacher: Long? = null)

@Immutable
@Serializable
data class TimetablePage(
    val sections: List<IdLabel> = emptyList(),
    val teachers: List<IdName> = emptyList(),
    val filters: TimetableFilters = TimetableFilters(),
    val periods: List<BellPeriod> = emptyList(),
    val days: JsonElement? = null,
    val entries: List<TimetableCell> = emptyList(),
) {
    /** The school's working days, 1 = Monday. */
    val dayNumbers: List<Int> get() = days.asMap().keys.mapNotNull { it.toIntOrNull() }.sorted().ifEmpty { (1..6).toList() }

    /** The lessons of [day] in the order of the bell; for a teacher the class stands where the teacher's name does otherwise. */
    fun lessons(day: Int): List<Period> {
        val bell = periods.withIndex().associate { (i, p) -> p.id to (i to p) }
        return entries.filter { it.day == day && it.periodId in bell }.sortedBy { bell.getValue(it.periodId).first }.map { e ->
            val p = bell.getValue(e.periodId).second
            Period(day, e.periodId, p.name, "${p.starts}–${p.ends}", e.subject ?: "Lesson", if (filters.teacher != null) e.section else e.teacher, e.room)
        }
    }
}

@Immutable
@Serializable
data class InvoiceStudent(val id: Long, val name: String, @SerialName("admission_no") val admissionNo: String? = null, @SerialName("father_name") val fatherName: String? = null)

@Immutable
@Serializable
data class InvoiceRow(
    val id: Long, @SerialName("invoice_no") val invoiceNo: String, val title: String? = null, @SerialName("due_date") val dueDate: String? = null,
    val total: Double = 0.0, val paid: Double = 0.0, val balance: Double = 0.0, val status: String = "unpaid", val overdue: Boolean = false,
    val student: InvoiceStudent? = null, @SerialName("class") val className: String = "",
)

@Immutable
@Serializable
data class InvoiceSums(val count: Int = 0, val total: Double = 0.0, val paid: Double = 0.0, val balance: Double = 0.0)

@Immutable
@Serializable
data class InvoicesPage(val items: WebPage<InvoiceRow> = WebPage(), val summary: InvoiceSums = InvoiceSums(), val classes: List<ClassOption> = emptyList())

@Immutable
@Serializable
data class InvoiceItem(val description: String = "", val amount: Double = 0.0, val discount: Double = 0.0, val net: Double = 0.0)

@Immutable
@Serializable
data class InvoicePayment(@SerialName("receipt_no") val receiptNo: String? = null, @SerialName("paid_on") val paidOn: String? = null, val amount: Double = 0.0)

@Immutable
@Serializable
data class InvoiceFacts(
    val id: Long, @SerialName("issue_date") val issueDate: String? = null, val discount: Double = 0.0, @SerialName("late_fee") val lateFee: Double = 0.0,
    @SerialName("cancel_reason") val cancelReason: String? = null, val items: List<InvoiceItem> = emptyList(),
)

@Immutable
@Serializable
data class InvoicePage(val invoice: InvoiceFacts, val payments: List<InvoicePayment> = emptyList())

@Immutable
@Serializable
data class FeeRun(val id: Long, val title: String? = null, val status: String = "", val total: Int = 0, val processed: Int = 0, val created: Int = 0, val skipped: Int = 0, val error: String? = null) {
    val finished: Boolean get() = status == "done" || status == "failed"
}

@Immutable
@Serializable
data class FeeDefaults(val period: String = "", @SerialName("issue_date") val issueDate: String = "", @SerialName("due_date") val dueDate: String = "")

@Immutable
@Serializable
data class GeneratePage(val session: IdName? = null, val classes: List<ClassOption> = emptyList(), val defaults: FeeDefaults = FeeDefaults(), val periodsDone: JsonElement? = null) {
    /** How many students have the fee of this month already. */
    fun made(period: String): Int = periodsDone.asMap()[period]?.jsonPrimitive?.let { it.intOrNull ?: it.contentOrNull?.toIntOrNull() } ?: 0
}

@Serializable
data class GenerateAnswer(val message: String? = null, val run: FeeRun)

@Immutable
@Serializable
data class SmsTemplate(val id: Long, val name: String, @SerialName("body_en") val english: String? = null, @SerialName("body_ur") val urdu: String? = null)

@Immutable
@Serializable
data class SmsGateway(val name: String = "", val cost: Double? = null)

/** [sms] null: the school has not set SMS up. */
@Immutable
@Serializable
data class ComposePage(val classes: List<ClassOption> = emptyList(), val templates: List<SmsTemplate> = emptyList(), val sms: SmsGateway? = null, val hasFees: Boolean = false)

@Immutable
@Serializable
data class SmsSample(val to: String? = null, val name: String? = null, val body: String = "")

@Immutable
@Serializable
data class SmsPreview(val count: Int = 0, val parts: Int = 0, val cost: Double? = null, val slow: String? = null, val samples: List<SmsSample> = emptyList(), val unknown: List<String> = emptyList())

@Immutable
@Serializable
data class PasswordRequest(val id: Long, val name: String, val role: String? = null, val children: String? = null, val login: String? = null, val phone: String? = null, @SerialName("asked_at") val askedAt: String? = null, val locked: Boolean = false)

@Immutable
@Serializable
data class PasswordRequestsPage(val requests: List<PasswordRequest> = emptyList())

/** A new password. Only ever in memory, until the box is closed. */
@Immutable
@Serializable
data class Credentials(val name: String, val login: String? = null, val password: String, val phone: String? = null, val url: String? = null) {
    val message: String get() = "Assalam-o-Alaikum $name, your new TaleemERP password is ready.\nUsername: ${login ?: ""}\nPassword: $password\n${url ?: ""}\nPlease do not share it with anyone.".replace("\n\n", "\n")
    override fun toString() = "Credentials($name)" // never in a log
}

@Serializable
data class CredentialsAnswer(val message: String? = null, val credentials: Credentials)

@Serializable
internal data class Done(val message: String? = null)
