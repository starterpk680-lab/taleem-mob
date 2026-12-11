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

    suspend fun saveAttendance(section: Long, date: String, marks: Map<Long, String>, reason: String?, key: String) = writer.json(
        "POST", "api/v1/teacher/attendance/$section",
        buildJsonObject {
            put("date", date)
            put("marks", JsonObject(marks.mapKeys { it.key.toString() }.mapValues { (_, v) -> buildJsonObject { put("status", v) } }))
            reason?.takeIf { it.isNotBlank() }?.let { put("reason", it.trim()) }
        },
        SaveResult.serializer(), key,
    )

    suspend fun saveDiary(d: DiaryDraft, photos: List<ApiWriter.Upload>, key: String): Result<SaveResult> {
        val fields = mapOf(
            "class_id" to d.classId?.toString(), "section_id" to d.sectionId?.toString(), "subject_id" to d.subjectId?.toString(),
            "entry_date" to d.date, "title" to d.title.trim().ifBlank { null }, "body" to d.body.trim(),
            "status" to if (d.publish) "published" else "draft",
        )
        return when {
            d.id != null -> writer.json("PUT", "api/v1/teacher/diary/${d.id}", fields.toJson(), SaveResult.serializer(), key)
            photos.isNotEmpty() -> writer.form("api/v1/teacher/diary", fields, photos, SaveResult.serializer(), key)
            else -> writer.json("POST", "api/v1/teacher/diary", fields.toJson(), SaveResult.serializer(), key)
        }
    }

    suspend fun deleteDiary(id: Long) = writer.json("DELETE", "api/v1/teacher/diary/$id", null, SaveResult.serializer())

    suspend fun saveHomework(h: HomeworkDraft, files: List<ApiWriter.Upload>, key: String): Result<SaveResult> {
        val fields = mapOf(
            "class_id" to h.classId?.toString(), "section_id" to h.sectionId?.toString(), "subject_id" to h.subjectId?.toString(),
            "title" to h.title.trim(), "description" to h.description.trim().ifBlank { null },
            "assigned_on" to h.assignedOn, "due_on" to h.dueOn,
            "submission_type" to h.submissionType, "allow_resubmit" to if (h.allowResubmit) "1" else "0",
        )
        return when {
            h.id != null -> writer.json("PUT", "api/v1/teacher/homework/${h.id}", fields.toJson(), SaveResult.serializer(), key)
            files.isNotEmpty() -> writer.form("api/v1/teacher/homework", fields, files, SaveResult.serializer(), key)
            else -> writer.json("POST", "api/v1/teacher/homework", fields.toJson(), SaveResult.serializer(), key)
        }
    }

    suspend fun deleteHomework(id: Long) = writer.json("DELETE", "api/v1/teacher/homework/$id", null, SaveResult.serializer())

    /** Done / late / not done for students who did the work in the notebook (null clears). */
    suspend fun saveChecks(homework: Long, checks: Map<Long, String?>, key: String) = writer.json(
        "POST", "api/v1/teacher/homework/$homework/check",
        buildJsonObject { put("checks", JsonObject(checks.mapKeys { it.key.toString() }.mapValues { (_, v) -> buildJsonObject { put("status", v?.let { JsonPrimitive(it) } ?: JsonNull) } })) },
        SaveResult.serializer(), key,
    )

    suspend fun review(submission: Long, complete: Boolean, feedback: String?, key: String) = writer.json(
        "POST", "api/v1/teacher/submissions/$submission/review",
        buildJsonObject {
            put("action", if (complete) "complete" else "return")
            feedback?.takeIf { it.isNotBlank() }?.let { put("feedback", it.trim()) }
        },
        SaveResult.serializer(), key,
    )

    private fun Map<String, String?>.toJson() = JsonObject(mapValues { (_, v) -> v?.let { JsonPrimitive(it) } ?: JsonNull })
}
