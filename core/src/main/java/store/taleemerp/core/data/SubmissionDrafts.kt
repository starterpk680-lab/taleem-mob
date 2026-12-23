package store.taleemerp.core.data

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import store.taleemerp.core.network.ApiClient
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID

/** One file waiting to be handed in, kept inside the app's private storage. */
@Serializable
data class DraftFile(val path: String, val name: String, val mime: String, val size: Long) {
    val isImage: Boolean get() = mime.startsWith("image/")
}

/**
 * A hand-in being prepared. It is saved on the phone after every change, so
 * nothing is lost if the network drops, the app is closed, or Android stops
 * the app while the camera is open. [key] is sent as the Idempotency-Key: a
 * retry of the same draft is never saved twice by the server.
 */
@Immutable
@Serializable
data class SubmissionDraft(
    val childId: Long,
    val homeworkId: Long,
    val key: String = SubmissionDrafts.newKey(),
    val body: String = "",
    val files: List<DraftFile> = emptyList(),
    val updatedAt: Long = 0,
) {
    val isEmpty: Boolean get() = body.isBlank() && files.isEmpty()
}

class SubmissionDrafts(private val root: File) {
    companion object {
        const val MAX_FILES = 5

        /** Up to 8 MB each, like the server. */
        const val MAX_BYTES = 8L * 1024 * 1024

        fun newKey(): String = UUID.randomUUID().toString()
    }

    private fun accountDir(account: String) = File(root, hash(account).take(16))

    private fun dir(account: String, child: Long, homework: Long) = File(accountDir(account), "$child-$homework")

    private fun meta(account: String, child: Long, homework: Long) = File(dir(account, child, homework), "draft.json")

    suspend fun read(account: String, child: Long, homework: Long): SubmissionDraft? = withContext(Dispatchers.IO) {
        val f = meta(account, child, homework)
        if (!f.exists()) return@withContext null
        val d = runCatching { ApiClient.json.decodeFromString(SubmissionDraft.serializer(), f.readText()) }.getOrNull() ?: return@withContext null
        // Files removed from storage (e.g. the user cleared app data) are dropped quietly.
        d.copy(files = d.files.filter { File(it.path).exists() })
    }

    suspend fun write(account: String, draft: SubmissionDraft): SubmissionDraft = withContext(Dispatchers.IO) {
        val d = draft.copy(updatedAt = System.currentTimeMillis())
        val f = meta(account, d.childId, d.homeworkId).apply { parentFile?.mkdirs() }
        val tmp = File(f.parentFile, "draft.json.tmp")
        tmp.writeText(ApiClient.json.encodeToString(SubmissionDraft.serializer(), d))
        tmp.renameTo(f)
        d
    }

    /** A new empty file inside the draft's folder (for a shrunk photo or a copied PDF). */
    fun newFile(account: String, child: Long, homework: Long, extension: String): File =
        File(dir(account, child, homework).apply { mkdirs() }, "f-" + UUID.randomUUID().toString().take(12) + "." + extension)

    /** Copies [input] into the draft folder; refuses files bigger than [MAX_BYTES]. */
    suspend fun copyIn(account: String, child: Long, homework: Long, input: InputStream, name: String, mime: String, extension: String): DraftFile = withContext(Dispatchers.IO) {
        val out = newFile(account, child, homework, extension)
        var total = 0L
        input.use { src ->
            out.outputStream().use { dst ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = src.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > MAX_BYTES) {
                        dst.close()
                        out.delete()
                        throw IllegalArgumentException("This file is bigger than 8 MB.")
                    }
                    dst.write(buf, 0, n)
                }
            }
        }
        DraftFile(out.absolutePath, name, mime, total)
    }

    suspend fun removeFile(file: DraftFile) = withContext(Dispatchers.IO) { File(file.path).delete() }

    suspend fun delete(account: String, child: Long, homework: Long) = withContext(Dispatchers.IO) { dir(account, child, homework).deleteRecursively() }

    /** Homework ids of a child that have unsent work on this phone. */
    suspend fun pending(account: String, child: Long): Set<Long> = withContext(Dispatchers.IO) {
        accountDir(account).listFiles().orEmpty()
            .filter { it.isDirectory && it.name.startsWith("$child-") && File(it, "draft.json").exists() }
            .mapNotNull { it.name.substringAfter('-').toLongOrNull() }
            .toSet()
    }

    suspend fun clear(account: String) = withContext(Dispatchers.IO) { accountDir(account).deleteRecursively() }

    private fun hash(s: String): String = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
