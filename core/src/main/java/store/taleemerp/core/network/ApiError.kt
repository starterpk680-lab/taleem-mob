package store.taleemerp.core.network

import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** A problem talking to the server, in words a parent or teacher understands. */
sealed class ApiError(override val message: String) : Exception(message) {
    class Offline : ApiError("No internet connection. Check your mobile data or Wi-Fi and try again.")
    class Timeout : ApiError("The connection is very slow. Please try again.")
    class Unauthorized : ApiError("You have been signed out. Please sign in again.")
    class Forbidden(message: String) : ApiError(message)
    class NotFound(message: String) : ApiError(message)
    class Validation(message: String, val fields: Map<String, String>) : ApiError(message)
    class TooMany(message: String) : ApiError(message)
    class Locked(message: String, val code: String?) : ApiError(message)
    class Server : ApiError("TaleemERP is having a problem right now. Please try again in a few minutes.")
    class Unknown(message: String) : ApiError(message)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Turns any exception from a request into an [ApiError]. */
        fun from(t: Throwable): ApiError = when (t) {
            is ApiError -> t
            is SocketTimeoutException -> Timeout()
            is UnknownHostException -> Offline()
            is IOException -> Offline()
            is HttpException -> fromHttp(t.code(), t.response()?.errorBody()?.string())
            else -> Unknown(t.message ?: "Something went wrong.")
        }

        fun fromHttp(code: Int, body: String?): ApiError {
            val parsed = runCatching { body?.let { json.decodeFromString(ErrorBody.serializer(), it) } }.getOrNull()
            val msg = parsed?.message?.takeIf { it.isNotBlank() }
            return when (code) {
                401 -> Unauthorized()
                403 -> Forbidden(msg ?: "You do not have permission to do this.")
                404 -> NotFound(msg ?: "Not found.")
                422 -> {
                    val fields = parsed?.errors.orEmpty().mapValues { it.value.firstOrNull().orEmpty() }
                    Validation(fields.values.firstOrNull() ?: msg ?: "Please check the details and try again.", fields)
                }
                423 -> Locked(msg ?: "This school's access is paused.", parsed?.code)
                429 -> TooMany(msg ?: "Too many tries. Please wait a minute.")
                in 500..599 -> Server()
                else -> Unknown(msg ?: "Something went wrong (code $code).")
            }
        }
    }
}

/** Runs [block] and wraps the outcome. */
suspend fun <T> apiCall(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (t: Throwable) {
    Result.failure(ApiError.from(t))
}
