package store.taleemerp.core.util

import store.taleemerp.core.data.DraftFile
import store.taleemerp.core.data.SubmissionDrafts

/** The same rules the server applies, checked on the phone first so nothing is sent in vain. */
object HandInRules {
    fun problem(type: String, body: String, files: List<DraftFile>): String? {
        if (files.size > SubmissionDrafts.MAX_FILES) return "You can attach up to ${SubmissionDrafts.MAX_FILES} files."
        return when (type) {
            "none" -> "This homework is checked in class. Nothing needs to be sent."
            "text" -> if (body.isBlank()) "Please write the answer." else null
            "photo" -> if (files.isEmpty() || files.any { !it.isImage }) "Please add at least one photo of the work." else null
            "document" -> if (files.isEmpty()) "Please attach the file (PDF or photo)." else null
            else -> if (body.isBlank() && files.isEmpty()) "Write an answer or attach a photo or file." else null
        }
    }

    fun allowsText(type: String) = type == "text" || type == "any"

    fun allowsPhotos(type: String) = type == "photo" || type == "document" || type == "any"

    fun allowsPdf(type: String) = type == "document" || type == "any"

    fun hint(type: String) = when (type) {
        "text" -> "Write the answer below."
        "photo" -> "Take clear photos of the notebook pages."
        "document" -> "Attach the PDF, or photos of the pages."
        else -> "Write an answer, or add photos or a PDF."
    }

    /** Label for the status the teacher set. */
    fun statusLabel(status: String) = when (status) {
        "submitted" -> "Handed in"
        "resubmitted" -> "Handed in again"
        "returned" -> "Returned for correction"
        "completed" -> "Completed"
        else -> status
    }
}
