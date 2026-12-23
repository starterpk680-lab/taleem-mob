package store.taleemerp.core.data

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import store.taleemerp.core.network.ApiClient
import java.io.File
import java.util.UUID

/** A file that goes with a saved request (copied into the outbox so it cannot disappear). */
@Serializable
data class OutboxFile(val path: String, val name: String, val mime: String)

/**
 * A save that could not reach the school (no signal). It is kept on the
 * phone and sent later with the same Idempotency-Key, so the school never
 * gets it twice, even if the first try did arrive.
 */
@Immutable
@Serializable
data class OutboxItem(
    val id: String = UUID.randomUUID().toString(),
    val account: String,
    val branchId: Long? = null,
    val kind: String,           // attendance, diary, homework, checks, review, handin, notice
    val title: String,          // what the person sees, e.g. "Attendance · Class 3 A"
    val method: String = "POST",
    val path: String,
    val json: String? = null,   // JSON body, or
    val fields: Map<String, String?>? = null, // multipart fields (+ files)
    val files: List<OutboxFile> = emptyList(),
    val key: String,
    /** Links the item to what it is about, e.g. "handin:<child>:<homework>" so that screen can show "waiting to send". */
    val ref: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val attempts: Int = 0,
    val lastError: String? = null,
    /** The school refused it (e.g. the register was locked meanwhile): it will not be retried. */
    val refused: Boolean = false,
)

/** What a screen hands over when saving: the request exactly as it would be sent now. */
@Immutable
data class OutboxRequest(
    val method: String,
    val path: String,
    val json: String? = null,
    val fields: Map<String, String?>? = null,
    val files: List<ApiWriter.Upload> = emptyList(),
)

class Outbox(private val root: File) {
    private val lock = Mutex()
    private val _items = MutableStateFlow<List<OutboxItem>>(emptyList())

    /** Everything waiting (all accounts), oldest first. */
    val items: StateFlow<List<OutboxItem>> = _items.asStateFlow()

    private val index get() = File(root, "outbox.json")

    suspend fun load() = lock.withLock { _items.value = read() }

    private suspend fun read(): List<OutboxItem> = withContext(Dispatchers.IO) {
        runCatching { ApiClient.json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(OutboxItem.serializer()), index.readText()) }.getOrDefault(emptyList())
    }

    private suspend fun write(list: List<OutboxItem>) = withContext(Dispatchers.IO) {
        root.mkdirs()
        val tmp = File(root, "outbox.json.tmp")
        tmp.writeText(ApiClient.json.encodeToString(kotlinx.serialization.builtins.ListSerializer(OutboxItem.serializer()), list))
        tmp.renameTo(index)
        _items.value = list
    }

    /** Keeps [req] for later. Files are copied into the outbox (the originals may be cleaned up). */
    suspend fun add(account: String, branchId: Long?, kind: String, title: String, req: OutboxRequest, key: String, ref: String? = null): OutboxItem = lock.withLock {
        // The same save tapped twice (same key) is kept once.
        read().firstOrNull { it.key == key && it.account == account }?.let { return@withLock it }
        val id = UUID.randomUUID().toString()
        val files = withContext(Dispatchers.IO) {
            val dir = File(root, id).apply { mkdirs() }
            req.files.map { f -> val to = File(dir, f.file.name); f.file.copyTo(to, overwrite = true); OutboxFile(to.absolutePath, f.name, f.mime) }
        }
        val item = OutboxItem(id, account, branchId, kind, title, req.method, req.path, req.json, req.fields, files, key, ref)
        write(read() + item)
        item
    }

    suspend fun update(id: String, change: (OutboxItem) -> OutboxItem) = lock.withLock {
        write(read().map { if (it.id == id) change(it) else it })
    }

    suspend fun remove(id: String) = lock.withLock {
        write(read().filterNot { it.id == id })
        withContext(Dispatchers.IO) { File(root, id).deleteRecursively() }
    }

    /** Signing out of a school drops what was waiting for it. */
    suspend fun clear(account: String) = lock.withLock {
        val (gone, keep) = read().partition { it.account == account }
        write(keep)
        withContext(Dispatchers.IO) { gone.forEach { File(root, it.id).deleteRecursively() } }
    }

    fun pendingFor(account: String?): List<OutboxItem> = _items.value.filter { it.account == account }
}

/** What happened to a save: it reached the school, it is waiting on the phone for signal, or it failed. */
sealed interface SaveOutcome<out T> {
    data class Sent<T>(val value: T) : SaveOutcome<T>
    data object Queued : SaveOutcome<Nothing>
    data class Failed(val error: Throwable) : SaveOutcome<Nothing>
}

/**
 * Tries to send now. With no signal (or a connection so slow it times out),
 * the exact same request goes into the [Outbox] and [schedule] asks Android
 * to send it as soon as there is a connection, even if the app is closed.
 * A mistake the person must fix (422 etc.) is shown straight away instead.
 */
class OfflineSaver(
    val outbox: Outbox,
    private val current: suspend () -> Pair<String, Long?>?,
    private val schedule: () -> Unit,
) {
    suspend fun <T> save(kind: String, title: String, req: OutboxRequest, key: String, ref: String? = null, send: suspend () -> Result<T>): SaveOutcome<T> {
        val r = send()
        r.getOrNull()?.let { return SaveOutcome.Sent(it) }
        val e = r.exceptionOrNull() ?: return SaveOutcome.Failed(IllegalStateException())
        if (e !is store.taleemerp.core.network.ApiError.Offline && e !is store.taleemerp.core.network.ApiError.Timeout) return SaveOutcome.Failed(e)
        val (account, branch) = current() ?: return SaveOutcome.Failed(e)
        outbox.add(account, branch, kind, title, req, key, ref)
        schedule()
        return SaveOutcome.Queued
    }

    /** Asks for a send now (e.g. when the app opens or the person taps "Send now"). */
    fun kick() = schedule()

    /** Message shown when something was kept for later. */
    companion object {
        const val QUEUED = "No signal — saved on this phone. It will be sent automatically when there is internet."
    }
}
