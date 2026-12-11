package store.taleemerp.gateway

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.net.wifi.WifiManager
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the screen shows about sending. */
data class LiveStatus(
    val running: Boolean = false,
    val state: GatewayState? = null,
    val sentHere: Int = 0,
    val failedHere: Int = 0,
    val lastContact: Long? = null,
    val problem: String? = null,
)

/**
 * Keeps sending while the phone is on: asks the school for waiting SMS
 * (every 5 seconds when there is work, every 30 seconds when idle), sends
 * them from the SIM one by one, and reports what happened. A small
 * notification stays while it runs, as Android requires.
 */
class GatewayService : Service() {
    companion object {
        private const val CHANNEL = "sending"
        private const val NOTE_ID = 1
        private const val GAP_BETWEEN_SMS_MS = 2_500L // carriers block phones that send too fast
        private const val HEARTBEAT_MS = 2 * 60_000L
        private const val AWAKE_MS = 15 * 60_000L // longer than any single loop (at most a few minutes)

        private val _status = MutableStateFlow(LiveStatus())
        val status: StateFlow<LiveStatus> = _status.asStateFlow()

        fun start(context: Context) {
            GatewayStore(context).stopped = false
            ContextCompat.startForegroundService(context, Intent(context, GatewayService::class.java))
        }

        fun stop(context: Context) {
            GatewayStore(context).stopped = true
            context.stopService(Intent(context, GatewayService::class.java))
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loop: Job? = null
    private lateinit var store: GatewayStore
    private lateinit var phone: PhoneInfo
    private lateinit var sender: SmsSender
    private val api = GatewayApi(BuildConfig.API_BASE_URL)
    private var wake: PowerManager.WakeLock? = null
    private var awake: PowerManager.WakeLock? = null
    private var wifi: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = GatewayStore(this)
        phone = PhoneInfo(this)
        sender = SmsSender(this, phone)
        channel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, NOTE_ID, note("Starting…"), type)
        val pairing = store.pairing()
        if (pairing == null || store.stopped) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (loop?.isActive != true) loop = scope.launch { run(pairing.token) }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        wake?.takeIf { it.isHeld }?.release()
        runCatching { awake?.takeIf { it.isHeld }?.release() }
        runCatching { wifi?.takeIf { it.isHeld }?.release() }
        _status.value = _status.value.copy(running = false)
        super.onDestroy()
    }

    private suspend fun run(token: String) {
        _status.value = _status.value.copy(running = true, problem = null)
        var lastBeat = 0L
        var backoff = 15_000L
        var smsWasAllowed = phone.smsAllowed()
        while (true) {
            stayAwake()
            try {
                // Without SMS permission nothing is collected (it would only sit on this phone);
                // the website is told so it can show the school what to do.
                val smsAllowed = phone.smsAllowed()
                if (smsAllowed != smsWasAllowed) lastBeat = 0L
                smsWasAllowed = smsAllowed
                if (!smsAllowed) {
                    if (System.currentTimeMillis() - lastBeat > HEARTBEAT_MS) {
                        update(api.heartbeat(token, phone.heartbeat()), GatewayText.NO_PERMISSION)
                        lastBeat = System.currentTimeMillis()
                    }
                    _status.value = _status.value.copy(problem = GatewayText.NO_PERMISSION)
                    refreshNote()
                    delay(10_000L)
                    continue
                }
                if (System.currentTimeMillis() - lastBeat > HEARTBEAT_MS) {
                    val s = api.heartbeat(token, phone.heartbeat())
                    lastBeat = System.currentTimeMillis()
                    update(s, null)
                }
                val r = api.jobs(token, limit = 10)
                update(r.state, null)
                backoff = 15_000L
                if (r.jobs.isEmpty()) {
                    flushDelivered(token)
                    delay(r.pollSeconds.coerceIn(5, 120) * 1000L)
                    continue
                }
                val noSignal = sendBatch(token, r.jobs)
                delay(if (noSignal) 120_000L else 1_000L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: GatewayError.Disconnected) {
                store.clear()
                _status.value = LiveStatus(running = false, problem = e.message)
                notifyProblem(e.message ?: "Disconnected")
                stopSelf()
                return
            } catch (e: Exception) {
                _status.value = _status.value.copy(problem = e.message ?: "Could not reach the school.")
                refreshNote()
                delay(backoff)
                backoff = (backoff * 2).coerceAtMost(120_000L)
            }
        }
    }

    /** Sends the batch; returns true when the SIM had no signal (the rest go back for later). */
    private suspend fun sendBatch(token: String, jobs: List<SmsJob>): Boolean {
        val results = mutableListOf<SmsResult>()
        var noSignal = false
        holdWake {
            for ((i, job) in jobs.withIndex()) {
                if (noSignal) {
                    results += SmsResult(job.id, "retry", "No mobile signal on the SIM.")
                    continue
                }
                val res = sender.send(job)
                results += res
                when (res.status) {
                    "sent" -> _status.value = _status.value.copy(sentHere = _status.value.sentHere + 1)
                    "failed" -> _status.value = _status.value.copy(failedHere = _status.value.failedHere + 1)
                    "retry" -> noSignal = true
                }
                refreshNote()
                if (i < jobs.lastIndex) delay(GAP_BETWEEN_SMS_MS)
            }
        }
        val delivered = SmsResults.drainDelivered().map { SmsResult(it, "delivered") }
        reportSafely(token, results + delivered)
        if (noSignal) _status.value = _status.value.copy(problem = results.lastOrNull { it.status == "retry" }?.error)
        return noSignal
    }

    private suspend fun flushDelivered(token: String) {
        val delivered = SmsResults.drainDelivered()
        if (delivered.isNotEmpty()) reportSafely(token, delivered.map { SmsResult(it, "delivered") })
    }

    /** A report that fails is tried again a few times; anything left is put back on the website after 10 minutes. */
    private suspend fun reportSafely(token: String, results: List<SmsResult>) {
        if (results.isEmpty()) return
        repeat(4) { attempt ->
            try {
                results.chunked(100).forEach { api.report(token, it) }
                return
            } catch (e: GatewayError.Disconnected) {
                throw e
            } catch (_: Exception) {
                delay(5_000L * (attempt + 1))
            }
        }
        results.filter { it.status == "delivered" }.forEach { SmsResults.delivered.add(it.id) }
    }

    private fun update(s: GatewayState, problem: String?) {
        _status.value = _status.value.copy(running = true, state = s, lastContact = System.currentTimeMillis(), problem = problem ?: GatewayText.stateProblem(s))
        refreshNote()
    }

    /**
     * Keeps the processor and Wi-Fi on while sending is switched on. Without this,
     * Android sleeps between checks once the screen is off (TECNO, Infinix, Xiaomi
     * and others do it within a minute), the phone stops checking in and the website
     * shows it as offline. The school phone is a dedicated, usually charging phone.
     * The lock is renewed on every loop with a timeout, so it can never stay on by mistake.
     */
    @Suppress("DEPRECATION")
    private fun stayAwake() {
        runCatching {
            val a = awake ?: getSystemService(PowerManager::class.java)?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "taleem:gateway")
                ?.apply { setReferenceCounted(false) }?.also { awake = it }
            a?.acquire(AWAKE_MS)
        }
        runCatching {
            val w = wifi ?: applicationContext.getSystemService(WifiManager::class.java)?.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "taleem:gateway")
                ?.apply { setReferenceCounted(false) }?.also { wifi = it }
            if (w != null && !w.isHeld) w.acquire()
        }
    }

    private suspend fun holdWake(block: suspend () -> Unit) {
        val pm = getSystemService(PowerManager::class.java)
        val w = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "taleem:sms")?.also { wake = it; it.acquire(10 * 60_000L) }
        try {
            block()
        } finally {
            w?.takeIf { it.isHeld }?.release()
        }
    }

    private fun refreshNote() {
        val s = _status.value
        val text = s.problem ?: GatewayText.summary(s.state, s.sentHere)
        runCatching { getSystemService(NotificationManager::class.java)?.notify(NOTE_ID, note(text)) }
    }

    private fun note(text: String): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0))
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(this, R.color.brand_primary))
            .setContentTitle("Sending school SMS" + (store.pairing()?.schoolName?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun notifyProblem(text: String) {
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("SMS phone disconnected")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .build()
        runCatching { getSystemService(NotificationManager::class.java)?.notify(2, n) }
    }

    private fun channel(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL, "Sending SMS", NotificationManager.IMPORTANCE_LOW).apply { description = "Shows while this phone sends the school's SMS" },
        )
    }
}

/** Plain-language lines (kept apart so they can be tested). */
object GatewayText {
    const val NO_PERMISSION = "SMS permission is off. Open the app and allow SMS so this phone can send."

    /** Reads the 8-digit code from the website's QR (a link ending in ?c=12345678) or from typed text. */
    fun codeFrom(raw: String): String? {
        val t = raw.trim()
        Regex("[?&]c=(\\d{8})(?:&|$)").find(t)?.let { return it.groupValues[1] }
        val digits = t.filter { !it.isWhitespace() && it != '-' }
        return digits.takeIf { it.length == 8 && it.all(Char::isDigit) }
    }

    fun stateProblem(s: GatewayState): String? = when {
        !s.active -> "Sending is switched off on the website (SMS settings)."
        s.paused -> "Paused on the website. Press Resume in SMS settings to send again."
        s.sentToday >= s.dailyLimit -> "Today's limit of ${s.dailyLimit} SMS is reached. Sending starts again tomorrow."
        else -> null
    }

    fun summary(s: GatewayState?, sentHere: Int): String = when {
        s == null -> "Connecting to the school…"
        s.waiting > 0 -> "Sending… ${s.waiting} waiting · ${s.sentToday} of ${s.dailyLimit} sent today"
        else -> "Ready · ${s.sentToday} of ${s.dailyLimit} sent today"
    }

}
