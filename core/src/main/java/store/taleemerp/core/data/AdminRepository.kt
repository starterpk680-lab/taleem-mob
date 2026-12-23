package store.taleemerp.core.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import store.taleemerp.core.network.AdminDashboard
import store.taleemerp.core.network.AdmissionForm
import store.taleemerp.core.network.AdmitResult
import store.taleemerp.core.network.FeesBoard
import store.taleemerp.core.network.ListOf
import store.taleemerp.core.network.NoticesBoard
import store.taleemerp.core.network.ReportPage
import store.taleemerp.core.network.SaveResult
import store.taleemerp.core.network.StaffRow
import store.taleemerp.core.network.StudentProfile
import store.taleemerp.core.network.StudentsPage

/** A notice being written in the app. */
@Immutable
data class NoticeDraft(
    val title: String = "",
    val body: String = "",
    val audience: String = "everyone",
    val classIds: Set<Long> = emptySet(),
    val pinned: Boolean = false,
    val publishOn: String,
)

/** Owner / admin screens. */
class AdminRepository(private val portal: PortalRepository, private val writer: ApiWriter) {
    fun dashboard() = portal.load("api/v1/admin/dashboard", AdminDashboard.serializer())

    /** Search results are not worth keeping offline except the plain first page. */
    fun students(q: String, classId: Long?, page: Int) = portal.load(
        "api/v1/admin/students?" + listOfNotNull(
            q.trim().takeIf { it.isNotEmpty() }?.let { "q=" + java.net.URLEncoder.encode(it, "UTF-8") },
            classId?.let { "class_id=$it" },
            "page=$page",
        ).joinToString("&"),
        StudentsPage.serializer(),
    )

    fun student(id: Long) = portal.load("api/v1/admin/students/$id", StudentProfile.serializer())

    /** The admission form's options (classes, sections, fee structure, school rules). */
    fun admissionForm() = portal.load("api/v1/admin/students/new", AdmissionForm.serializer())

    /** Admits a student through the website's own admission (same checks). [key] stops a double tap admitting twice. */
    suspend fun admit(fields: Map<String, String?>, photo: ApiWriter.Upload?, key: String) =
        writer.form("api/v1/admin/students", fields, listOfNotNull(photo), AdmitResult.serializer(), key, fileField = "photo")
    /* -------- Fees (Phase 3): the website's collect fee, receipts and expenses. Money screens always ask the school (no old copy). */

    suspend fun feeSearch(q: String) =
        writer.json("GET", "api/v1/admin/fees/collect/search?q=" + java.net.URLEncoder.encode(q, "UTF-8"), null, store.taleemerp.core.network.FeeSearch.serializer())

    suspend fun collectPage(studentId: Long?) =
        writer.json("GET", "api/v1/admin/fees/collect" + (studentId?.let { "?student=$it" } ?: ""), null, store.taleemerp.core.network.CollectPage.serializer())

    /** lines: invoice id → (amount, discount). [key] stops a double tap taking the money twice. */
    suspend fun collect(lines: Map<Long, Pair<Double, Double>>, paidOn: String, method: String, reference: String?, note: String?, discountReason: String?, key: String) =
        writer.json("POST", "api/v1/admin/fees/collect", buildJsonObject {
            put("lines", buildJsonObject {
                lines.forEach { (id, l) -> put(id.toString(), buildJsonObject { put("amount", l.first); put("discount", l.second) }) }
            })
            put("paid_on", paidOn)
            put("method", method)
            reference?.takeIf { it.isNotBlank() }?.let { put("reference", it.trim()) }
            note?.takeIf { it.isNotBlank() }?.let { put("note", it.trim()) }
            discountReason?.takeIf { it.isNotBlank() }?.let { put("discount_reason", it.trim()) }
        }, store.taleemerp.core.network.CollectResult.serializer(), key)

    suspend fun feeReminder(studentId: Long) =
        writer.json("GET", "api/v1/admin/fees/students/$studentId/message", null, store.taleemerp.core.network.FeeReminder.serializer())

    suspend fun payments(search: String, from: String, to: String, page: Int) =
        writer.json(
            "GET",
            "api/v1/admin/fees/payments?from=$from&to=$to&page=$page" + (if (search.isBlank()) "" else "&search=" + java.net.URLEncoder.encode(search.trim(), "UTF-8")),
            null, store.taleemerp.core.network.PaymentsPage.serializer(),
        )

    suspend fun reverseReceipt(group: String, reason: String, key: String) =
        writer.json("POST", "api/v1/admin/fees/receipts/" + java.net.URLEncoder.encode(group, "UTF-8") + "/reverse", buildJsonObject { put("reason", reason.trim()) }, SaveResult.serializer(), key)

    suspend fun expenses(from: String, to: String, page: Int) =
        writer.json("GET", "api/v1/admin/expenses?from=$from&to=$to&page=$page", null, store.taleemerp.core.network.ExpensesPage.serializer())

    suspend fun addExpense(fields: Map<String, String?>, bill: ApiWriter.Upload?, key: String) =
        writer.form("api/v1/admin/expenses", fields, listOfNotNull(bill), store.taleemerp.core.network.ExpenseSaved.serializer(), key, fileField = "attachment")

    suspend fun decideExpense(id: Long, approve: Boolean, reason: String?, key: String) =
        writer.json("POST", "api/v1/admin/expenses/$id/decide", buildJsonObject {
            put("decision", if (approve) "approve" else "reject")
            reason?.takeIf { it.isNotBlank() }?.let { put("reason", it.trim()) }
        }, SaveResult.serializer(), key)

    fun staff() = portal.load("api/v1/admin/staff", ListOf.serializer(StaffRow.serializer()))

    /* -------- Staff attendance (Phase 4) */
    suspend fun staffAttendance(date: String) =
        writer.json("GET", "api/v1/admin/staff-attendance?date=$date", null, store.taleemerp.core.network.StaffAttendancePage.serializer())

    /** rows: employee id → (status, check in, check out, remark). Times and remarks set on the website are sent back unchanged. */
    suspend fun saveStaffAttendance(date: String, rows: Map<Long, store.taleemerp.core.network.StaffDay>, key: String) =
        writer.json("POST", "api/v1/admin/staff-attendance", buildJsonObject {
            put("date", date)
            put("rows", buildJsonObject {
                rows.forEach { (id, r) ->
                    put(id.toString(), buildJsonObject {
                        put("status", r.status ?: "present")
                        r.checkIn?.let { put("check_in", it) }
                        r.checkOut?.let { put("check_out", it) }
                        r.remark?.let { put("remark", it) }
                    })
                }
            })
        }, store.taleemerp.core.network.StaffSaved.serializer(), key)
    fun fees() = portal.load("api/v1/admin/fees", FeesBoard.serializer())

    /** The website's report "Fee collection": one row per month for a range longer than two months. */
    fun feeReport(from: String, to: String) = portal.load("api/v1/admin/reports/fee-collection?from=$from&to=$to", ReportPage.serializer())
    fun notices() = portal.load("api/v1/admin/notices", NoticesBoard.serializer())

    fun noticeRequest(n: NoticeDraft) = OutboxRequest(
        "POST", "api/v1/admin/notices",
        json = buildJsonObject {
            put("title", n.title.trim())
            put("body", n.body.trim())
            put("audience", n.audience)
            if (n.audience == "classes") put("class_ids", JsonArray(n.classIds.map { JsonPrimitive(it) }))
            put("is_pinned", n.pinned)
            put("publish_on", n.publishOn)
        }.toString(),
    )

    suspend fun save(req: OutboxRequest, key: String) = writer.send(req, SaveResult.serializer(), key)

    suspend fun deleteNotice(id: Long) = writer.json("DELETE", "api/v1/admin/notices/$id", null, SaveResult.serializer())
}
