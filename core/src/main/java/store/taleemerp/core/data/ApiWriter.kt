package store.taleemerp.core.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonElement
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import store.taleemerp.core.network.ApiClient
import store.taleemerp.core.network.ApiError
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Saves to the school (teacher screens): JSON or multipart with photos.
 * A dropped connection, timeout or server hiccup is retried with the same
 * Idempotency-Key, so a register or diary is never saved twice. Mistakes the
 * teacher must fix (422) come back at once with the website's own message.
 *
 * Everything runs on [work], not on the caller's thread. OkHttp hands over the answer as soon as its
 * first bytes arrive; waiting for the rest on the main thread froze the screen on slow internet.
 */
class ApiWriter(
    private val client: OkHttpClient,
    private val baseUrl: String,
    private val retryDelaysMs: List<Long> = listOf(1_500, 5_000),
    private val work: CoroutineDispatcher = Dispatchers.IO,
) {
    /** A file to send as files[] (already shrunk if it is a photo). */
    data class Upload(val file: File, val name: String, val mime: String)

    suspend fun <T> json(method: String, path: String, body: JsonElement?, serializer: KSerializer<T>, key: String? = null): Result<T> =
        send(path, key, serializer) { b -> b.method(method, body?.let { ApiClient.json.encodeToString(JsonElement.serializer(), it).toRequestBody("application/json".toMediaType()) } ?: if (method == "GET") null else ByteArray(0).toRequestBody(null)) }

    /** Multipart form: text fields (arrays as name[]) and files (as [fileField], files[] by default). */
    suspend fun <T> form(path: String, fields: Map<String, String?>, files: List<Upload>, serializer: KSerializer<T>, key: String? = null, method: String = "POST", fileField: String = "files[]"): Result<T> =
        send(path, key, serializer) { b ->
            val form = MultipartBody.Builder().setType(MultipartBody.FORM)
            fields.forEach { (k, v) -> if (v != null) form.addFormDataPart(k, v) }
            files.forEach { f -> form.addFormDataPart(fileField, f.name, f.file.asRequestBody(f.mime.toMediaType())) }
            b.method(method, form.build())
        }

    /** Sends a prepared request (the same one the outbox keeps when there is no signal). */
    suspend fun <T> send(req: OutboxRequest, serializer: KSerializer<T>, key: String?): Result<T> =
        if (req.fields != null) {
            form(req.path, req.fields, req.files, serializer, key, req.method)
        } else {
            send(req.path, key, serializer) { b -> b.method(req.method, req.json?.toRequestBody("application/json".toMediaType()) ?: if (req.method == "GET") null else ByteArray(0).toRequestBody(null)) }
        }

    private suspend fun <T> send(path: String, key: String?, serializer: KSerializer<T>, build: (Request.Builder) -> Request.Builder): Result<T> =
        withContext(work) { sendNow(path, key, serializer, build) }

    private suspend fun <T> sendNow(path: String, key: String?, serializer: KSerializer<T>, build: (Request.Builder) -> Request.Builder): Result<T> {
        var last: ApiError = ApiError.Offline()
        for (attempt in 0..retryDelaysMs.size) {
            if (attempt > 0) delay(retryDelaysMs[attempt - 1])
            try {
                val req = build(Request.Builder().url(baseUrl.trimEnd('/') + "/" + path.trimStart('/')).header("Accept", "application/json"))
                    .apply { if (key != null) header("Idempotency-Key", key) }.build()
                client.newCall(req).await().use { res ->
                    val text = res.body?.string().orEmpty()
                    if (!res.isSuccessful) throw ApiError.fromHttp(res.code, text)
                    return Result.success(ApiClient.json.decodeFromString(serializer, text.ifBlank { "{}" }))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                last = ApiError.from(t)
                // Without a key a retry could save twice, so only keyed requests are retried.
                if (key == null || !(last is ApiError.Offline || last is ApiError.Timeout || last is ApiError.Server)) break
            }
        }
        return Result.failure(last)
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
