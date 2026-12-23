package store.taleemerp.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.util.ImageShrinker
import java.io.File
import java.util.UUID

/** Deletes temporary files in the background: the main thread never waits for the phone's storage. */
object Discard {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun file(f: File) {
        scope.launch { f.delete() }
    }
}

/**
 * Photos and PDFs a teacher attaches to a diary entry or homework. Photos are
 * shrunk and turned upright first (saves data on 2G); files stay in the app's
 * cache until they are sent.
 */
class TeacherFiles(private val context: Context) {
    private val dir get() = File(context.cacheDir, "teacher-uploads").apply { mkdirs() }

    /** Where the camera app saves the next photo (inside the app; no camera permission). */
    fun newCameraTarget(): Pair<File, Uri> {
        val f = File(File(context.cacheDir, "camera").apply { mkdirs() }, "t-${System.currentTimeMillis()}.jpg")
        return f to androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.files", f)
    }

    suspend fun photo(uri: Uri): ApiWriter.Upload = withContext(Dispatchers.IO) {
        val out = File(dir, "p-${UUID.randomUUID().toString().take(10)}.jpg")
        if (!ImageShrinker.shrink({ context.contentResolver.openInputStream(uri) }, out)) {
            out.delete()
            throw IllegalArgumentException("This picture could not be read. Try another photo.")
        }
        ApiWriter.Upload(out, ((name(uri) ?: "photo").substringBeforeLast('.').take(60)) + ".jpg", "image/jpeg")
    }

    suspend fun cameraPhoto(file: File): ApiWriter.Upload = withContext(Dispatchers.IO) {
        try {
            val out = File(dir, "c-${UUID.randomUUID().toString().take(10)}.jpg")
            if (!file.exists() || file.length() == 0L || !ImageShrinker.shrink({ file.inputStream() }, out)) {
                out.delete()
                throw IllegalArgumentException("The photo was not saved. Please take it again.")
            }
            ApiWriter.Upload(out, "photo-${out.nameWithoutExtension.takeLast(5)}.jpg", "image/jpeg")
        } finally {
            file.delete()
        }
    }

    suspend fun pdf(uri: Uri): ApiWriter.Upload = withContext(Dispatchers.IO) {
        val type = context.contentResolver.getType(uri)
        if (type != null && type != "application/pdf") throw IllegalArgumentException("Please choose a PDF file.")
        val out = File(dir, "d-${UUID.randomUUID().toString().take(10)}.pdf")
        val input = context.contentResolver.openInputStream(uri) ?: throw IllegalArgumentException("This file could not be opened.")
        input.use { src -> out.outputStream().use { src.copyTo(it) } }
        if (out.length() > 5L * 1024 * 1024) {
            out.delete()
            throw IllegalArgumentException("This PDF is bigger than 5 MB.")
        }
        ApiWriter.Upload(out, (name(uri) ?: "document.pdf").let { if (it.endsWith(".pdf", true)) it else "$it.pdf" }.take(80), "application/pdf")
    }

    fun forget(files: List<ApiWriter.Upload>) = files.forEach { Discard.file(it.file) }

    private fun name(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull()
}
