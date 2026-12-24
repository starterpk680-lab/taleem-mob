package store.taleemerp.core.data

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import store.taleemerp.core.network.AdminExamsPage
import store.taleemerp.core.network.Borrower
import store.taleemerp.core.network.CertificatesPage
import store.taleemerp.core.network.ChildLibrary
import store.taleemerp.core.network.ClassesPage
import store.taleemerp.core.network.EventsPage
import store.taleemerp.core.network.InventoryPage
import store.taleemerp.core.network.LeavePage
import store.taleemerp.core.network.LibraryPage
import store.taleemerp.core.network.MarksSaved
import store.taleemerp.core.network.MarksSheet
import store.taleemerp.core.network.PeriodSheet
import store.taleemerp.core.network.ReportPage
import store.taleemerp.core.network.ReportsIndex
import store.taleemerp.core.network.SaveResult
import store.taleemerp.core.network.TeacherExams
import java.net.URLEncoder

/**
 * Marks, period attendance, leave, calendar, library and the owner's views.
 * Lists keep a saved copy (they open without signal); saves can wait in the outbox.
 */
class SchoolRepository(private val portal: PortalRepository, private val writer: ApiWriter) {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    // Teacher: marks
    fun teacherExams() = portal.load("api/v1/teacher/exams", TeacherExams.serializer())
    fun marksSheet(exam: Long, paper: Long) = portal.load("api/v1/teacher/exams/$exam/papers/$paper/marks", MarksSheet.serializer())

    /** Marks as the website's grid sends them: blank = not entered yet. */
    fun marksRequest(exam: Long, paper: Long, entries: Map<Long, MarkEntry>) = OutboxRequest(
        "POST", "api/v1/teacher/exams/$exam/papers/$paper/marks",
        json = buildJsonObject {
            put("entries", JsonArray(entries.map { (id, e) -> buildJsonObject { put("student_id", id); put("marks", e.marks?.let { JsonPrimitive(it) } ?: JsonNull); put("is_absent", e.absent) } }))
        }.toString(),
    )
    suspend fun saveMarks(req: OutboxRequest, key: String) = writer.send(req, MarksSaved.serializer(), key)

    // Teacher: period attendance
    fun periodSheet(section: Long, period: Long, date: String) = portal.load("api/v1/teacher/periods/$section/$period?date=$date", PeriodSheet.serializer())
    fun periodRequest(section: Long, period: Long, date: String, marks: Map<Long, String>) = OutboxRequest(
        "POST", "api/v1/teacher/periods/$section/$period",
        json = buildJsonObject { put("date", date); put("marks", JsonObject(marks.mapKeys { it.key.toString() }.mapValues { JsonPrimitive(it.value) })) }.toString(),
    )
    suspend fun save(req: OutboxRequest, key: String) = writer.send(req, SaveResult.serializer(), key)

    // Leave
    fun leave() = portal.load("api/v1/leave", LeavePage.serializer())
    fun leaveRequest(typeId: Long, from: String, to: String, halfDay: Boolean, reason: String) = OutboxRequest(
        "POST", "api/v1/leave",
        json = buildJsonObject { put("leave_type_id", typeId); put("from_date", from); put("to_date", to); put("half_day", halfDay); put("reason", reason.trim()) }.toString(),
    )
    suspend fun decideLeave(id: Long, approve: Boolean, note: String?) = writer.json(
        "POST", "api/v1/leave/$id/decide", buildJsonObject { put("decision", if (approve) "approve" else "reject"); note?.takeIf { it.isNotBlank() }?.let { put("note", it.trim()) } }, SaveResult.serializer(),
    )
    suspend fun cancelLeave(id: Long) = writer.json("POST", "api/v1/leave/$id/cancel", null, SaveResult.serializer())

    // Calendar
    fun staffEvents(month: String) = portal.load("api/v1/events?month=$month", EventsPage.serializer())
    fun familyEvents(month: String) = portal.load("api/v1/portal/events?month=$month", EventsPage.serializer())

    // Library
    fun childLibrary(child: Long) = portal.load("api/v1/portal/children/$child/library", ChildLibrary.serializer())
    fun library(search: String) = portal.load("api/v1/library" + (search.trim().takeIf { it.isNotEmpty() }?.let { "?search=${enc(it)}" } ?: ""), LibraryPage.serializer())
    suspend fun borrowers(q: String) = writer.json("GET", "api/v1/library/borrowers?q=${enc(q)}", null, ListSerializer(Borrower.serializer()))
    suspend fun issueBook(book: Long, who: Borrower, issuedOn: String, dueOn: String, key: String) = writer.json(
        "POST", "api/v1/library/issues",
        buildJsonObject { put("book_id", book); put("borrower_type", who.type); put("borrower_id", who.id); put("issued_on", issuedOn); put("due_on", dueOn) }, SaveResult.serializer(), key,
    )
    suspend fun returnBook(issue: Long, on: String, key: String) = writer.json("POST", "api/v1/library/issues/$issue/return", buildJsonObject { put("returned_on", on) }, SaveResult.serializer(), key)

    // Owner views
    fun certificates() = portal.load("api/v1/admin/certificates", CertificatesPage.serializer())
    fun inventory() = portal.load("api/v1/admin/inventory", InventoryPage.serializer())
    fun classes() = portal.load("api/v1/admin/classes", ClassesPage.serializer())
    fun exams() = portal.load("api/v1/admin/exams", AdminExamsPage.serializer())

    /* -------- Results (Phase 4): the website's own calculate / publish. */
    suspend fun examResults(exam: Long, classId: Long?) =
        writer.json("GET", "api/v1/admin/exams/$exam/results" + (classId?.let { "?class=$it" } ?: ""), null, store.taleemerp.core.network.ExamResultsPage.serializer())

    suspend fun calculateResults(exam: Long) = writer.json("POST", "api/v1/admin/exams/$exam/results/calculate", null, store.taleemerp.core.network.SaveResult.serializer())

    suspend fun publishResults(exam: Long, publish: Boolean) =
        writer.json("POST", "api/v1/admin/exams/$exam/" + (if (publish) "publish" else "unpublish"), null, store.taleemerp.core.network.SaveResult.serializer())
    fun reports() = portal.load("api/v1/admin/reports", ReportsIndex.serializer())
    /** A report of the website. Without days the school's own choice counts (mostly this month). */
    fun report(key: String, from: String? = null, to: String? = null) = portal.load("api/v1/admin/reports/$key" + if (from != null && to != null) "?from=$from&to=$to" else "", ReportPage.serializer())
}

/** One student's mark: a number, or absent (blank = not entered). */
data class MarkEntry(val marks: Double?, val absent: Boolean)
