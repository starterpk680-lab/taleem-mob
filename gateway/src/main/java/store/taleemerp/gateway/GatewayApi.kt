package store.taleemerp.gateway

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

@Serializable data class DeviceInfo(val brand: String, val model: String, val android: String, @SerialName("app_version") val appVersion: String)

@Serializable data class SimInfo(val slot: Int, val carrier: String? = null, val number: String? = null)

@Serializable data class PairRequest(val code: String, val device: DeviceInfo, val sims: List<SimInfo>)

@Serializable data class PairedSchool(val name: String, val slug: String)

@Serializable data class PairedPhone(val id: Long, val name: String)

@Serializable data class PairResponse(val token: String, val phone: PairedPhone, val school: PairedSchool, @SerialName("poll_seconds") val pollSeconds: Int = 30)

@Serializable
data class Heartbeat(
    val battery: Int?,
    val charging: Boolean?,
    val network: String?,
    val sims: List<SimInfo>,
    @SerialName("app_version") val appVersion: String,
    /** Lets the website show "SMS permission is off on this phone". */
    @SerialName("sms_allowed") val smsAllowed: Boolean,
    /** Firebase address, so the website can wake this phone when SMS is queued. */
    @SerialName("push_token") val pushToken: String? = null,
    /** "push" = sleeps and is woken for SMS (battery saver); "always" = stays awake. */
    @SerialName("wake_mode") val wakeMode: String? = null,
    /** false = Data Saver / the phone's data settings block this app's internet in the background. */
    @SerialName("bg_data") val backgroundData: Boolean? = null,
    /** The last wake-up and what happened, as shown in the app. */
    @SerialName("last_wake") val lastWake: String? = null,
    /** This phone's key, so waiting SMS can come inside the wake-up, encrypted (PushCrypto). */
    @SerialName("push_key") val pushKey: String? = null,
)

@Serializable
data class GatewayState(
    val school: String = "",
    val phone: String = "",
    val paused: Boolean = false,
    val active: Boolean = true,
    @SerialName("daily_limit") val dailyLimit: Int = 200,
    @SerialName("sent_today") val sentToday: Int = 0,
    val waiting: Int = 0,
    @SerialName("sim_slot") val simSlot: Int? = null,
    @SerialName("poll_seconds") val pollSeconds: Int = 30,
    /** The website can wake this phone with a push (Firebase is set up on the website). */
    @SerialName("can_wake") val canWake: Boolean = false,
    /** Outside the school's sending hours (no SMS at night): when they start, e.g. "7:00 AM". */
    @SerialName("quiet_until_label") val quietUntil: String? = null,
)

@Serializable data class SmsJob(val id: Long, val to: String, val body: String, val segments: Int = 1, @SerialName("sim_slot") val simSlot: Int? = null)

@Serializable
data class JobsResponse(
    val jobs: List<SmsJob> = emptyList(),
    val school: String = "",
    val phone: String = "",
    val paused: Boolean = false,
    val active: Boolean = true,
    @SerialName("daily_limit") val dailyLimit: Int = 200,
    @SerialName("sent_today") val sentToday: Int = 0,
    val waiting: Int = 0,
    @SerialName("sim_slot") val simSlot: Int? = null,
    @SerialName("poll_seconds") val pollSeconds: Int = 30,
    /** The website can wake this phone with a push (Firebase is set up on the website). */
    @SerialName("can_wake") val canWake: Boolean = false,
) {
    val state get() = GatewayState(school, phone, paused, active, dailyLimit, sentToday, waiting, simSlot, pollSeconds, canWake)
}

@Serializable data class SmsResult(val id: Long, val status: String, val error: String? = null, val reason: String? = null)

@Serializable data class ReportRequest(val results: List<SmsResult>)

@Serializable data class JobsRequest(val limit: Int)

@Serializable private data class ErrorBody(val message: String? = null)

/** What went wrong talking to the school. */
sealed class GatewayError(message: String) : Exception(message) {
    class NoInternet : GatewayError("No internet. The phone will keep trying.")
    /** The phone was removed on the website (or its key is no longer valid). */
    class Disconnected : GatewayError("This phone was removed from the school's SMS settings. Connect it again with a new code.")
    class Refused(message: String) : GatewayError(message)
    class Server : GatewayError("TaleemERP is having a problem right now. The phone will keep trying.")
}

class GatewayApi(private val baseUrl: String, client: OkHttpClient? = null, address: store.taleemerp.core.network.ServerAddress? = null) {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }
    private val http = (client ?: OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).callTimeout(45, TimeUnit.SECONDS).retryOnConnectionFailure(true).build())
        .let { c -> address?.client(c) ?: c }

    suspend fun pair(req: PairRequest): PairResponse = call("POST", "api/v1/gateway/pair", null, json.encodeToString(PairRequest.serializer(), req), PairResponse.serializer())

    suspend fun heartbeat(token: String, h: Heartbeat): GatewayState = call("POST", "api/v1/gateway/heartbeat", token, json.encodeToString(Heartbeat.serializer(), h), GatewayState.serializer())

    suspend fun jobs(token: String, limit: Int): JobsResponse = call("POST", "api/v1/gateway/jobs", token, json.encodeToString(JobsRequest.serializer(), JobsRequest(limit)), JobsResponse.serializer())

    suspend fun report(token: String, results: List<SmsResult>) {
        call("POST", "api/v1/gateway/report", token, json.encodeToString(ReportRequest.serializer(), ReportRequest(results)), GatewayState.serializer())
    }

    suspend fun unpair(token: String) {
        call("DELETE", "api/v1/gateway/pair", token, null, ErrorBody.serializer())
    }

    private suspend fun <T> call(method: String, path: String, token: String?, body: String?, serializer: KSerializer<T>): T = withContext(Dispatchers.IO) {
        val b = Request.Builder().url(baseUrl.trimEnd('/') + "/" + path)
            .header("Accept", "application/json")
            .header("User-Agent", "TaleemERP-SMS/${BuildConfig.VERSION_NAME}")
        token?.let { b.header("Authorization", "Bearer $it") }
        b.method(method, body?.toRequestBody("application/json".toMediaType()) ?: if (method == "DELETE") ByteArray(0).toRequestBody(null) else null)
        val res = try {
            http.newCall(b.build()).execute()
        } catch (_: IOException) {
            throw GatewayError.NoInternet()
        }
        res.use {
            val text = it.body?.string().orEmpty()
            when {
                it.isSuccessful -> json.decodeFromString(serializer, text.ifBlank { "{}" })
                it.code == 401 -> throw GatewayError.Disconnected()
                it.code >= 500 -> throw GatewayError.Server()
                else -> throw GatewayError.Refused(runCatching { json.decodeFromString(ErrorBody.serializer(), text).message }.getOrNull() ?: "The school did not accept this (code ${it.code}).")
            }
        }
    }
}
