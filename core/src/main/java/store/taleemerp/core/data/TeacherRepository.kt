package store.taleemerp.core.data

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import store.taleemerp.core.network.CheckData
import store.taleemerp.core.network.Paged
import store.taleemerp.core.network.RegisterSheet
import store.taleemerp.core.network.SaveResult
import store.taleemerp.core.network.TeacherDiary
import store.taleemerp.core.network.TeacherHome
import store.taleemerp.core.network.TeacherHomework
import store.taleemerp.core.network.TeacherOptions

/** A diary entry being written. */
data class DiaryDraft(
    val id: Long? = null,
    val classId: Long? = null,
    val sectionId: Long? = null,
    val subjectId: Long? = null,
    val date: String,
    val title: String = "",
    val body: String = "",
    val publish: Boolean = true,
)

/** Homework being set. */
data class HomeworkDraft(
    val id: Long? = null,
    val classId: Long? = null,
    val sectionId: Long? = null,
    val subjectId: Long? = null,
    val title: String = "",
    val description: String = "",
    val assignedOn: String,
    val dueOn: String,
    val submissionType: String = "none",
    val allowResubmit: Boolean = true,
)

/** Teacher screens: reading (saved copy first) and saving (same rules as the website). */
class TeacherRepository(private val portal: PortalRepository, private val writer: ApiWriter) {
    fun home() = portal.load("api/v1/teacher/home", TeacherHome.serializer())
    fun options() = portal.load("api/v1/teacher/options", TeacherOptions.serializer())
    fun register(section: Long, date: String? = null) = portal.load("api/v1/teacher/attendance/$section" + (date?.let { "?date=$it" } ?: ""), RegisterSheet.serializer())
    fun diary(beforeId: Long? = null) = portal.load("api/v1/teacher/diary" + (beforeId?.let { "?before_id=$it" } ?: ""), Paged.serializer(TeacherDiary.serializer()))
    fun homework() = portal.load("api/v1/teacher/homework", Paged.serializer(TeacherHomework.serializer()))
    fun check(homework: Long) = portal.load("api/v1/teacher/homework/$homework/check", CheckData.serializer())

    /* Each save is built as a request first, so the screen can keep it in the outbox when there is no signal. */

    fun attendanceRequest(section: Long, date: String, marks: Map<Long, String>, reason: String?) = OutboxRequest(
        "POST", "api/v1/teacher/attendance/$section",
        json = buildJsonObject {
            put("date", date)
            put("marks", JsonObject(marks.mapKeys { it.key.toString() }.mapValues { (_, v) -> buildJsonObject { put("status", v) } }))
            reason?.takeIf { it.isNotBlank() }?.let { put("reason", it.trim()) }
        }.toString(),
    )

    fun diaryRequest(d: DiaryDraft, photos: List<ApiWriter.Upload>): OutboxRequest {
        val fields = mapOf(
            "class_id" to d.classId?.toString(), "section_id" to d.sectionId?.toString(), "subject_id" to d.subjectId?.toString(),
            "entry_date" to d.date, "title" to d.title.trim().ifBlank { null }, "body" to d.body.trim(),
            "status" to if (d.publish) "published" else "draft",
        )
        return when {
            d.id != null -> OutboxRequest("PUT", "api/v1/teacher/diary/${d.id}", json = fields.toJson().toString())
            photos.isNotEmpty() -> OutboxRequest("POST", "api/v1/teacher/diary", fields = fields, files = photos)
            else -> OutboxRequest("POST", "api/v1/teacher/diary", json = fields.toJson().toString())
        }
    }

    fun homeworkRequest(h: HomeworkDraft, files: List<ApiWriter.Upload>): OutboxRequest {
        val fields = mapOf(
            "class_id" to h.classId?.toString(), "section_id" to h.sectionId?.toString(), "subject_id" to h.subjectId?.toString(),
            "title" to h.title.trim(), "description" to h.description.trim().ifBlank { null },
            "assigned_on" to h.assignedOn, "due_on" to h.dueOn,
            "submission_type" to h.submissionType, "allow_resubmit" to if (h.allowResubmit) "1" else "0",
        )
        return when {
            h.id != null -> OutboxRequest("PUT", "api/v1/teacher/homework/${h.id}", json = fields.toJson().toString())
            files.isNotEmpty() -> OutboxRequest("POST", "api/v1/teacher/homework", fields = fields, files = files)
            else -> OutboxRequest("POST", "api/v1/teacher/homework", json = fields.toJson().toString())
        }
    }

    /** Done / late / not done for students who did the work in the notebook (null clears). */
    fun checksRequest(homework: Long, checks: Map<Long, String?>) = OutboxRequest(
        "POST", "api/v1/teacher/homework/$homework/check",
        json = buildJsonObject { put("checks", JsonObject(checks.mapKeys { it.key.toString() }.mapValues { (_, v) -> buildJsonObject { put("status", v?.let { JsonPrimitive(it) } ?: JsonNull) } })) }.toString(),
    )

    fun reviewRequest(submission: Long, complete: Boolean, feedback: String?) = OutboxRequest(
        "POST", "api/v1/teacher/submissions/$submission/review",
        json = buildJsonObject {
            put("action", if (complete) "complete" else "return")
            feedback?.takeIf { it.isNotBlank() }?.let { put("feedback", it.trim()) }
        }.toString(),
    )

    suspend fun save(req: OutboxRequest, key: String) = writer.send(req, SaveResult.serializer(), key)

    suspend fun deleteDiary(id: Long) = writer.json("DELETE", "api/v1/teacher/diary/$id", null, SaveResult.serializer())

    suspend fun deleteHomework(id: Long) = writer.json("DELETE", "api/v1/teacher/homework/$id", null, SaveResult.serializer())

    private fun Map<String, String?>.toJson() = JsonObject(mapValues { (_, v) -> v?.let { JsonPrimitive(it) } ?: JsonNull })
}
