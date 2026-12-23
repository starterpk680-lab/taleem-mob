package store.taleemerp.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import store.taleemerp.core.data.DraftFile
import store.taleemerp.core.data.SubmissionDrafts
import store.taleemerp.core.util.ImageShrinker
import java.io.File

/**
 * Brings photos and PDFs into a hand-in draft. Photos (camera or gallery)
 * are shrunk and turned upright before they are saved; PDFs are copied as
 * they are. Only the app's own folders are used, so no storage or camera
 * permission is needed.
 */
class HandInFiles(private val context: Context, private val drafts: SubmissionDrafts) {
    private val cameraDir by lazy { File(context.cacheDir, "camera").apply { mkdirs() } } // made on first use, not while the app starts

    /** Where the camera app should save the next photo, and the address to give it. */
    fun newCameraTarget(): Pair<File, Uri> {
        val f = File(cameraDir, "photo-${System.currentTimeMillis()}.jpg")
        return f to FileProvider.getUriForFile(context, "${context.packageName}.files", f)
    }

    suspend fun importPhoto(account: String, child: Long, homework: Long, uri: Uri): DraftFile = withContext(Dispatchers.IO) {
        val out = drafts.newFile(account, child, homework, "jpg")
        val ok = ImageShrinker.shrink({ context.contentResolver.openInputStream(uri) }, out)
        if (!ok) {
            out.delete()
            throw IllegalArgumentException("This picture could not be read. Try another photo.")
        }
        val n = (displayName(uri) ?: "photo").substringBeforeLast('.').take(60)
        DraftFile(out.absolutePath, "$n.jpg", "image/jpeg", out.length())
    }

    /** A photo just taken with the camera: shrink it, then remove the full-size original. */
    suspend fun importCameraPhoto(account: String, child: Long, homework: Long, file: File): DraftFile = withContext(Dispatchers.IO) {
        try {
            val out = drafts.newFile(account, child, homework, "jpg")
            if (!file.exists() || file.length() == 0L || !ImageShrinker.shrink({ file.inputStream() }, out)) {
                out.delete()
                throw IllegalArgumentException("The photo was not saved. Please take it again.")
            }
            DraftFile(out.absolutePath, "photo-${out.nameWithoutExtension.takeLast(6)}.jpg", "image/jpeg", out.length())
        } finally {
            file.delete()
        }
    }

    suspend fun importPdf(account: String, child: Long, homework: Long, uri: Uri): DraftFile = withContext(Dispatchers.IO) {
        val type = context.contentResolver.getType(uri)
        if (type != null && type != "application/pdf") throw IllegalArgumentException("Please choose a PDF file.")
        val input = context.contentResolver.openInputStream(uri) ?: throw IllegalArgumentException("This file could not be opened.")
        val name = (displayName(uri) ?: "document.pdf").let { if (it.endsWith(".pdf", true)) it else "$it.pdf" }.take(80)
        drafts.copyIn(account, child, homework, input, name, "application/pdf", "pdf")
    }

    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()
}
