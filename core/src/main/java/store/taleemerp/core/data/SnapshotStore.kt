package store.taleemerp.core.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import store.taleemerp.core.network.ApiClient
import java.io.File
import java.security.MessageDigest

/**
 * The last answer of each screen, saved on the phone (one small JSON file per
 * screen per account). Screens show it instantly — also offline — and only
 * replace it when the server sends something new. Removed on sign-out.
 */
class SnapshotStore(private val root: File) {
    @Serializable
    data class Snapshot(val etag: String? = null, val savedAt: Long, val body: String)

    private fun dir(account: String) = File(root, hash(account).take(16)).apply { mkdirs() }

    private fun file(account: String, key: String) = File(dir(account), hash(key).take(24) + ".json")

    suspend fun read(account: String, key: String): Snapshot? = withContext(Dispatchers.IO) {
        val f = file(account, key)
        if (!f.exists()) null else runCatching { ApiClient.json.decodeFromString(Snapshot.serializer(), f.readText()) }.getOrNull()
    }

    suspend fun write(account: String, key: String, snapshot: Snapshot) = withContext(Dispatchers.IO) {
        val f = file(account, key)
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(ApiClient.json.encodeToString(Snapshot.serializer(), snapshot))
        tmp.renameTo(f)
    }

    suspend fun clear(account: String) = withContext(Dispatchers.IO) { dir(account).deleteRecursively() }

    private fun hash(s: String): String = MessageDigest.getInstance("SHA-1").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
