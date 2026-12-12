package store.taleemerp.core.data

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
import store.taleemerp.core.network.SaveResult
import store.taleemerp.core.network.StaffRow
import store.taleemerp.core.network.StudentProfile
import store.taleemerp.core.network.StudentsPage

/** A notice being written in the app. */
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
    fun staff() = portal.load("api/v1/admin/staff", ListOf.serializer(StaffRow.serializer()))
    fun fees() = portal.load("api/v1/admin/fees", FeesBoard.serializer())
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
