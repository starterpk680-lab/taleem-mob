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
    /** SMS parts this phone sends in 30 minutes (SmsPace); always 28. */
    @SerialName("sms_pace") val smsPace: Int? = null,
    /** Wake-ups of the last 7 days and how many Google delivered late (WakeCounts). */
    val wakes: Wakes? = null,
    /** The daily self-test that woke this phone; the website records how fast it was named here. */
    @SerialName("wake_check") val wakeCheck: Long? = null,
)

@Serializable data class Wakes(val total: Int, val lowered: Int)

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
    /** Google no longer knows this phone's Firebase address: get a new one. */
    @SerialName("push_token_bad") val pushTokenBad: Boolean = false,
    /** SMS wait because of Android's limit, and until about when ("11:40 AM"). */
    val paced: Boolean = false,
    @SerialName("done_about_label") val doneAbout: String? = null,
    /** "school": it is the speed chosen on the website, not Android's limit. */
    @SerialName("paced_by") val pacedBy: String? = null,
    /** The last wake-up was answered in time (null: never woken), and when one last was. */
    @SerialName("wake_ok") val wakeOk: Boolean? = null,
    @SerialName("wake_ok_label") val wakeOkAt: String? = null,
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
    @SerialName("push_token_bad") val pushTokenBad: Boolean = false,
    val paced: Boolean = false,
    @SerialName("done_about_label") val doneAbout: String? = null,
    @SerialName("paced_by") val pacedBy: String? = null,
    @SerialName("wake_ok") val wakeOk: Boolean? = null,
    @SerialName("wake_ok_label") val wakeOkAt: String? = null,
) {
    val state get() = GatewayState(school, phone, paused, active, dailyLimit, sentToday, waiting, simSlot, pollSeconds, canWake, pushTokenBad = pushTokenBad, paced = paced, doneAbout = doneAbout, pacedBy = pacedBy, wakeOk = wakeOk, wakeOkAt = wakeOkAt)
}

/**
 * What happened to one SMS. [status]: sent, delivered, failed, retry (try later), not_tried (never
 * started, costs nothing). [reason]: no_signal, radio_off, no_permission, limit, unconfirmed.
 */
@Serializable data class SmsResult(val id: Long, val status: String, val error: String? = null, val reason: String? = null)

@Serializable data class ReportRequest(val results: List<SmsResult>, @SerialName("wait_seconds") val waitSeconds: Int? = null)

@Serializable data class JobsRequest(val limit: Int, val parts: Int? = null, val held: List<Long>? = null)

@Serializable private data class ErrorBody(val message: String? = null, val code: String? = null)

/** What went wrong talking to the school. */
sealed class GatewayError(message: String) : Exception(message) {
    class NoInternet : GatewayError("No internet. The phone will keep trying.")
    /**
     * "This phone is not known here." [sure]: the website itself said so (phone_removed). Without that
     * it may be an older website or the hosting. Never forget the school on this alone: GatewayStore.refused.
     */
    class Disconnected(val sure: Boolean = false) : GatewayError(REMOVED)
    /** Known, but not let in right now (school paused, key lost on the way): the connection stays. */
    class NotLetIn(val code: String?, message: String) : GatewayError(message)
    class Refused(message: String) : GatewayError(message)
    class Server : GatewayError("TaleemERP is having a problem right now. The phone will keep trying.")

    companion object {
        const val REMOVED = "This phone was removed from the school's SMS settings. Connect it again with a new code."
    }
}

class GatewayApi(private val baseUrl: String, client: OkHttpClient? = null, address: store.taleemerp.core.network.ServerAddress? = null) {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }
    private val http = (client ?: OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).callTimeout(45, TimeUnit.SECONDS).retryOnConnectionFailure(true).build())
        .let { c -> address?.client(c) ?: c }

    suspend fun pair(req: PairRequest): PairResponse = call("POST", "api/v1/gateway/pair", null, json.encodeToString(PairRequest.serializer(), req), PairResponse.serializer())

    suspend fun heartbeat(token: String, h: Heartbeat): GatewayState = call("POST", "api/v1/gateway/heartbeat", token, json.encodeToString(Heartbeat.serializer(), h), GatewayState.serializer())

    /**
     * [parts]: how many SMS parts may go now (Android's limit, SmsPace). [held]: the SMS this phone still
     * has; the website gives back every other one. Use HeldSms.collect, which knows them.
     */
    suspend fun jobs(token: String, limit: Int, parts: Int? = null, held: List<Long>? = null): JobsResponse = call("POST", "api/v1/gateway/jobs", token, json.encodeToString(JobsRequest.serializer(), JobsRequest(limit, parts, held)), JobsResponse.serializer())

    /** [waitSeconds]: this phone may not send before that (Android's limit). */
    suspend fun report(token: String, results: List<SmsResult>, waitSeconds: Int? = null) {
        call("POST", "api/v1/gateway/report", token, json.encodeToString(ReportRequest.serializer(), ReportRequest(results, waitSeconds?.takeIf { it > 0 })), GatewayState.serializer())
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
                it.code >= 500 -> throw GatewayError.Server()
                else -> {
                    val body = runCatching { json.decodeFromString(ErrorBody.serializer(), text) }.getOrNull()
                    throw when {
                        it.code == 401 && (body?.code == null || body.code == "phone_removed") -> GatewayError.Disconnected(sure = body?.code != null)
                        token != null && (it.code == 401 || it.code == 403) ->
                            GatewayError.NotLetIn(body?.code, body?.message ?: "The website does not let this phone in right now (code ${it.code}).")
                        else -> GatewayError.Refused(body?.message ?: "The school did not accept this (code ${it.code}).")
                    }
                }
            }
        }
    }
}
