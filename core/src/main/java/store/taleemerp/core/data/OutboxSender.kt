package store.taleemerp.core.data

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import store.taleemerp.core.network.ApiError
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Sends what is waiting in the outbox, oldest first, each with its own
 * school account's sign-in. Stops at the first connection problem (try again
 * later); a refusal from the school (e.g. 422) is kept and shown to the
 * person instead of being retried forever.
 */
class OutboxSender(
    private val outbox: Outbox,
    private val client: OkHttpClient,
    private val baseUrl: String,
    private val tokenFor: suspend (account: String) -> String?,
) {
    data class Result(val sent: List<OutboxItem>, val refused: List<OutboxItem>, val stillWaiting: Int, val offline: Boolean)

    suspend fun flush(): Result {
        outbox.load()
        val sent = mutableListOf<OutboxItem>()
        val refused = mutableListOf<OutboxItem>()
        var offline = false
        for (item in outbox.items.value.filter { !it.refused }) {
            val token = tokenFor(item.account)
            if (token == null) {
                outbox.update(item.id) { it.copy(refused = true, lastError = "You signed out of this school, so it cannot be sent.") }
                refused += item
                continue
            }
            try {
                send(item, token)
                outbox.remove(item.id)
                sent += item
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                val err = ApiError.from(t)
                if (err is ApiError.Offline || err is ApiError.Timeout || err is ApiError.Server || err is ApiError.TooMany) {
                    outbox.update(item.id) { it.copy(attempts = it.attempts + 1, lastError = err.message) }
                    offline = true
                    break // no point trying the rest right now
                }
                outbox.update(item.id) { it.copy(attempts = it.attempts + 1, refused = true, lastError = err.message) }
                refused += item
            }
        }
        return Result(sent, refused, outbox.items.value.count { !it.refused }, offline)
    }

    private suspend fun send(item: OutboxItem, token: String) {
        val b = Request.Builder().url(baseUrl.trimEnd('/') + "/" + item.path.trimStart('/'))
            .header("Accept", "application/json")
            .header("Authorization", "Bearer $token")
            .header("Idempotency-Key", item.key)
        item.branchId?.let { b.header("X-Branch-Id", it.toString()) }
        val body = when {
            item.fields != null -> MultipartBody.Builder().setType(MultipartBody.FORM).apply {
                item.fields.forEach { (k, v) -> if (v != null) addFormDataPart(k, v) }
                item.files.forEach { f -> addFormDataPart("files[]", f.name, File(f.path).asRequestBody(f.mime.toMediaType())) }
            }.build()
            item.json != null -> item.json.toRequestBody("application/json".toMediaType())
            else -> ByteArray(0).toRequestBody(null)
        }
        client.newCall(b.method(item.method, body).build()).await().use { res ->
            if (!res.isSuccessful) throw ApiError.fromHttp(res.code, res.body?.string().orEmpty())
        }
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { runCatching { cancel() } }
        enqueue(object : Callback {
            override fun onResponse(call: Call, response: Response) = cont.resume(response)
            override fun onFailure(call: Call, e: IOException) {
                if (!cont.isCancelled) cont.resumeWithException(e)
            }
        })
    }
}
