package store.taleemerp.core.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.Response
import okio.Buffer
import okio.BufferedSink
import okio.ForwardingSink
import okio.buffer
import store.taleemerp.core.network.ApiClient
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.Submission
import store.taleemerp.core.network.SubmissionResponse
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Sends a hand-in as one multipart request with upload progress. A dropped
 * connection, a timeout or a server hiccup is retried a few times with the
 * same Idempotency-Key, so the teacher never gets the work twice. Mistakes
 * the user must fix (422) and access problems are not retried.
 */
class SubmissionUploader(
    private val client: OkHttpClient,
    private val baseUrl: String,
    private val retryDelaysMs: List<Long> = listOf(2_000, 6_000),
) {
    suspend fun send(draft: SubmissionDraft, onProgress: (Float) -> Unit = {}): Result<Submission> {
        var last: ApiError = ApiError.Offline()
        for (attempt in 0..retryDelaysMs.size) {
            if (attempt > 0) delay(retryDelaysMs[attempt - 1])
            onProgress(0f)
            try {
                return Result.success(once(draft, onProgress))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                last = ApiError.from(t)
                if (!retryable(last)) break
            }
        }
        return Result.failure(last)
    }

    /** The same hand-in as a plain request, for the outbox when there is no signal. */
    fun request(draft: SubmissionDraft) = OutboxRequest(
        "POST", "api/v1/portal/children/${draft.childId}/homework/${draft.homeworkId}/submission",
        fields = mapOf("body" to draft.body.trim()),
        files = draft.files.map { ApiWriter.Upload(File(it.path), it.name, it.mime) },
    )

    private fun retryable(e: ApiError) = e is ApiError.Offline || e is ApiError.Timeout || e is ApiError.Server

    private suspend fun once(draft: SubmissionDraft, onProgress: (Float) -> Unit): Submission {
        val form = MultipartBody.Builder().setType(MultipartBody.FORM)
        if (draft.body.isNotBlank()) form.addFormDataPart("body", draft.body.trim())
        draft.files.forEach { f -> form.addFormDataPart("files[]", f.name, File(f.path).asRequestBody(f.mime.toMediaType())) }
        if (draft.files.isEmpty() && draft.body.isBlank()) form.addFormDataPart("body", "")
        val url = baseUrl.trimEnd('/') + "/api/v1/portal/children/${draft.childId}/homework/${draft.homeworkId}/submission"
        val request = Request.Builder().url(url)
            .header("Idempotency-Key", draft.key)
            .post(ProgressBody(form.build(), onProgress))
            .build()
        val response = client.newCall(request).await()
        // The answer is read and parsed off the main thread; progress is still reported on the caller's.
        val sent = withContext(Dispatchers.IO) {
            response.use { res ->
                val text = res.body?.string().orEmpty()
                if (!res.isSuccessful) throw ApiError.fromHttp(res.code, text)
                ApiClient.json.decodeFromString(SubmissionResponse.serializer(), text).submission
            }
        }
        onProgress(1f)
        return sent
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

    /** Reports how much of the request body has been written to the network. */
    private class ProgressBody(private val inner: RequestBody, private val onProgress: (Float) -> Unit) : RequestBody() {
        override fun contentType(): MediaType? = inner.contentType()
        override fun contentLength(): Long = inner.contentLength()

        override fun writeTo(sink: BufferedSink) {
            val total = contentLength().coerceAtLeast(1)
            var sent = 0L
            var lastStep = -1
            val counting = object : ForwardingSink(sink) {
                override fun write(source: Buffer, byteCount: Long) {
                    super.write(source, byteCount)
                    sent += byteCount
                    val step = (sent * 100 / total).toInt()
                    if (step != lastStep) {
                        lastStep = step
                        // Kept just under 100% until the server has answered.
                        onProgress((sent.toFloat() / total).coerceAtMost(0.99f))
                    }
                }
            }.buffer()
            inner.writeTo(counting)
            counting.flush()
        }
    }
}
