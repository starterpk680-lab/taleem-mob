package store.taleemerp.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.Attachment
import java.io.File

/**
 * Opens a homework/diary/notice attachment: downloads it once with the
 * sign-in token (files are private to the school), keeps it in the app's
 * cache, and hands it to a PDF viewer / gallery on the phone.
 */
class AttachmentOpener(private val context: Context, private val http: OkHttpClient) {
    private val dir by lazy { File(context.cacheDir, "attachments").apply { mkdirs() } } // made on first use, not while the app starts

    suspend fun open(a: Attachment, fresh: Boolean = false): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = fetch(a, fresh)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val mime = a.mime ?: context.contentResolver.getType(uri) ?: guessMime(a.name)
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            withContext(Dispatchers.Main) {
                try {
                    context.startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    throw ApiError.Unknown("No app on this phone can open this file type.")
                }
            }
        }.recoverCatching { throw ApiError.from(it) }
    }

    /** Shares a file (e.g. a fee receipt PDF) to WhatsApp or any other app the person picks. */
    suspend fun share(a: Attachment, text: String? = null): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = fetch(a, fresh = true)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val send = Intent(Intent.ACTION_SEND).setType(a.mime ?: guessMime(a.name)).putExtra(Intent.EXTRA_STREAM, uri)
                .apply { if (text != null) putExtra(Intent.EXTRA_TEXT, text) }
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            withContext(Dispatchers.Main) {
                context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION))
            }
        }.recoverCatching { throw ApiError.from(it) }
    }

    private fun fetch(a: Attachment, fresh: Boolean): File {
            val safeName = a.name.replace(Regex("[^A-Za-z0-9._ -]"), "_").take(80).ifBlank { "file" }
            val file = File(dir, a.url.hashCode().toUInt().toString(16) + "-" + safeName)
            if (fresh || !file.exists() || file.length() == 0L) {
                http.newCall(Request.Builder().url(a.url).build()).execute().use { res ->
                    if (!res.isSuccessful) throw ApiError.fromHttp(res.code, null)
                    val tmp = File(dir, file.name + ".part")
                    res.body!!.byteStream().use { input -> tmp.outputStream().use { input.copyTo(it) } }
                    file.delete()
                    tmp.renameTo(file)
                }
            }
            return file
    }

    private fun guessMime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "pdf" -> "application/pdf"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "doc", "docx" -> "application/msword"
        else -> "*/*"
    }
}
