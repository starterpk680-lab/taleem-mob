package store.taleemerp.gateway

import store.taleemerp.core.network.ServerAddress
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
import kotlinx.coroutines.sync.withLock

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
 * Sends the school's SMS from this phone: asks the school for waiting SMS, sends them
 * from the SIM one by one, and reports what happened. A small notification shows while
 * it runs, as Android requires.
 *
 * Two ways to run:
 * - Battery saver (default when the website can wake the phone): started by the website's
 *   silent push (or the 15-minute check-in), sends what is waiting, waits a little for
 *   delivery reports and more SMS, then stops. Nothing runs while there is nothing to send.
 * - Always on: keeps running and checking (every 5 s with work, 30 s idle), awake all day.
 */
class GatewayService : Service() {
    companion object {
        internal const val CHANNEL = "sending"
        private const val NOTE_ID = 1
        private const val HEARTBEAT_MS = 2 * 60_000L
        private const val AWAKE_MS = 20 * 60_000L // longer than any single loop (the longest is HOLD_MS)

        /** Not let in by the website (school paused…): ask again this often. */
        private const val HOLD_MS = 15 * 60_000L

        private val _status = MutableStateFlow(LiveStatus())
        val status: StateFlow<LiveStatus> = _status.asStateFlow()

        /** How long a woken phone stays up with nothing to send (delivery reports, a second batch). */
        private const val LINGER_MS = 45_000L

        /** After deep sleep the internet comes back a little after the wake-up: wait this long for it. */
        private const val NETWORK_WAIT_MS = 30_000L

        /** Battery saver: keep retrying a bad connection this long before sleeping until the next wake-up. */
        private const val GIVE_UP_MS = 2 * 60_000L

        private const val EXTRA_WOKEN = "woken"


        /** The person switched sending on. */
        fun start(context: Context) {
            GatewayStore(context).stopped = false
            CheckInWorker.schedule(context)
            ContextCompat.startForegroundService(context, Intent(context, GatewayService::class.java))
        }

        /**
         * The website asked this phone to wake up (silent push). Returns false when Android
         * did not allow starting; then the check-in worker sends instead (unless told not to).
         */
        fun wake(context: Context, fallbackToWorker: Boolean = true, woken: Boolean = false): Boolean {
            val store = GatewayStore(context)
            if (!store.paired || store.stopped) return false
            return try {
                ContextCompat.startForegroundService(context, Intent(context, GatewayService::class.java).putExtra(EXTRA_WOKEN, woken))
                true
            } catch (e: Exception) {
                store.log.add("Refused", "Android did not let sending start (${e.javaClass.simpleName})")
                if (fallbackToWorker) CheckInWorker.runNow(context)
                false
            }
        }

        fun stop(context: Context) {
            GatewayStore(context).stopped = true
            CheckInWorker.cancel(context)
            context.stopService(Intent(context, GatewayService::class.java))
        }

        /** Notification for the check-in worker when Android runs it as urgent work. */
        fun workerForegroundInfo(context: Context): androidx.work.ForegroundInfo {
            channel(context)
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Checking for school SMS")
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
            // Only used before Android 12 (later versions run urgent work as a job, without this notification).
            return androidx.work.ForegroundInfo(3, n)
        }

        internal fun channel(context: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL, "Sending SMS", NotificationManager.IMPORTANCE_LOW).apply { description = "Shows while this phone sends the school's SMS" },
            )
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Pauses of the sending loop; a new wake-up while running ends the current one (see LoopPause). */
    private val pause = LoopPause()

    private suspend fun nap(ms: Long) {
        pause.nap(ms)
    }

    /** Waits up to [ms] for working internet, or less when a wake-up arrives (its SMS need no internet). */
    private suspend fun napOnline(ms: Long) {
        pause.napWhile { NetworkWait.await(this, ms) }
    }
    private var loop: Job? = null
    private lateinit var store: GatewayStore
    private lateinit var phone: PhoneInfo
    private lateinit var sender: SmsSender
    private val ledger by lazy { DeliveryLedger(this) }
    private val held by lazy { HeldSms(PushedJobs(this), ledger) }
    private val pace by lazy { SmsPace(this) }
    private val api by lazy { GatewayApi(BuildConfig.API_BASE_URL, address = ServerAddress.get(this, BuildConfig.API_BASE_URL)) }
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
        ServiceCompat.startForeground(this, NOTE_ID, note("Connecting to the school…"), type)
        if (!store.paired || store.stopped) {
            stopSelf()
            return START_NOT_STICKY
        }
        // Some phones (TECNO, Infinix, Xiaomi) cancel the 15-minute check-in while the app sleeps; put it back.
        CheckInWorker.schedule(this)
        if (store.startRefusedAt != 0L) store.startRefusedAt = 0L
        val woken = intent?.getBooleanExtra(EXTRA_WOKEN, false) == true
        if (loop?.isActive != true) {
            loop = scope.launch { run(woken) }
        } else {
            // Already running, maybe in a 30-60 s pause: a new wake-up (often carrying SMS) ends the pause now.
            pause.kick()
        }
        return START_STICKY
    }

    /**
     * Swiped away from recent apps: on many phones that also stops this service. Ask Android
     * to run the check-in soon, which starts sending again (always on) or sends what is waiting.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!store.stopped && store.paired) CheckInWorker.runNow(this)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        // Stopped by the phone, not by the person, while "always on": come back through the check-in.
        if (::store.isInitialized && !store.stopped && !store.saver && store.paired) CheckInWorker.runNow(this)
        scope.cancel()
        wake?.takeIf { it.isHeld }?.release()
        runCatching { awake?.takeIf { it.isHeld }?.release() }
        runCatching { wifi?.takeIf { it.isHeld }?.release() }
        if (::store.isInitialized && loop != null) store.log.add("Stopped", if (store.stopped) "by a person" else if (store.saver) "asleep" else "")
        _status.value = _status.value.copy(running = false)
        super.onDestroy()
    }

    /**
     * The key for the website. A Keystore that does not answer (seen after restarts and updates) is
     * asked again; the school is never forgotten for it. Null: give up for now, the check-in tries again.
     */
    private suspend fun readKey(): String? {
        val from = System.currentTimeMillis()
        var wait = 2_000L
        while (store.paired && !store.stopped) {
            store.pairing()?.let {
                store.readable()
                GatewayNotes.keyReadable(this)
                _status.value = _status.value.copy(problem = null)
                return it.token
            }
            _status.value = _status.value.copy(problem = GatewayNotes.keyUnreadable(this, store))
            refreshNote()
            if (store.saver && System.currentTimeMillis() - from >= GIVE_UP_MS) return null
            stayAwake()
            nap(wait)
            wait = (wait * 2).coerceAtMost(60_000L)
        }
        return null
    }

    /** The website must hear the new Firebase address soon. */
    @Volatile private var tellAddress = false

    private fun address(work: suspend AddressKeeper.() -> Boolean) {
        scope.launch { if (AddressKeeper(store, GatewayPush.address(this@GatewayService)).work()) tellAddress = true }
    }

    private suspend fun run(woken: Boolean) {
        _status.value = _status.value.copy(running = true, problem = null)
        store.log.add("Started", if (woken) "by a wake-up" else "")
        val startedAt = System.currentTimeMillis()
        // Woken for SMS: ask for them first (one call), and say hello with phone details a little later.
        var lastBeat = if (woken) startedAt - HEARTBEAT_MS + 15_000L else 0L
        var backoff = 3_000L
        var smsWasAllowed = phone.smsAllowed()
        var idleSince = 0L
        var failures = 0
        var failingSince = 0L
        // The newest wake-up this run has answered. One that arrives while this is already running
        // is answered too, so the website never stays on "Connecting to the school…".
        var answeredWake = if (woken) 0L else store.lastWakeAt
        // SMS that came inside the wake-up: sent now, whatever the internet does.
        if (sendPushed()) answeredWake = store.lastWakeAt
        val token = readKey()
        if (token == null) {
            _status.value = _status.value.copy(running = false)
            stopSelf()
            return
        }
        if (!NetworkWait.online(this)) {
            showNote(NetworkWait.blockedReason(this) ?: "Waiting for internet…")
            napOnline(NETWORK_WAIT_MS)
        }
        address { refresh(always = true) } // beside the sending, which must not wait for Google
        while (true) {
            // More SMS may arrive inside a wake-up while this is already running.
            if (PushedJobs(this).all().isNotEmpty() && sendPushed()) answeredWake = store.lastWakeAt
            stayAwake()
            if (System.currentTimeMillis() - store.lastCheckAt !in 0..60_000L) store.lastCheckAt = System.currentTimeMillis()
            if (tellAddress) {
                tellAddress = false
                lastBeat = 0L
            }
            try {
                // Without SMS permission nothing is collected (it would only sit on this phone);
                // the website is told so it can show the school what to do.
                val smsAllowed = phone.smsAllowed()
                if (smsAllowed != smsWasAllowed) lastBeat = 0L
                smsWasAllowed = smsAllowed
                if (!smsAllowed) {
                    if (System.currentTimeMillis() - lastBeat > HEARTBEAT_MS) {
                        update(beat(token), GatewayText.NO_PERMISSION)
                        lastBeat = System.currentTimeMillis()
                    }
                    _status.value = _status.value.copy(problem = GatewayText.NO_PERMISSION)
                    refreshNote()
                    if (store.saver && sleepIfIdle(idleSince.also { if (it == 0L) idleSince = System.currentTimeMillis() })) return
                    delay(10_000L)
                    continue
                }
                // A self-test is named at once: the website measures how fast this phone answers.
                if (System.currentTimeMillis() - lastBeat > HEARTBEAT_MS || store.wakeCheck > 0L) {
                    val s = beat(token)
                    lastBeat = System.currentTimeMillis()
                    update(s, null)
                }
                // Reports kept from a bad connection go first, so the website never re-queues an SMS that was sent.
                if (ledger.pending().isNotEmpty() && runCatching { ledger.flush(api, token, pace) }.getOrDefault(false)) {
                    // "…reported when the internet works" is now done: say so, and tell the website soon.
                    val done = GatewayText.markReported(store.lastWakeResult)
                    if (done != store.lastWakeResult) {
                        store.lastWakeResult = done
                        lastBeat = 0L
                    }
                }
                val r = held.collect(api, token, limit = 10, parts = pace.free())
                update(r.state, null)
                val wakeAt = store.lastWakeAt
                if (wakeAt > answeredWake) {
                    answeredWake = wakeAt
                    store.lastWakeResult = GatewayText.answered(store.answeredIn(System.currentTimeMillis()), sending = r.jobs.size, waiting = r.state.waiting)
                    lastBeat = 0L // the website sees the answer within seconds, before this phone sleeps again
                }
                backoff = 3_000L
                failures = 0
                failingSince = 0L
                if (r.jobs.isEmpty()) {
                    flushDelivered(token)
                    // Battery saver: nothing (more) to send, so go back to sleep until the next wake-up.
                    if (store.saver) {
                        if (idleSince == 0L) idleSince = System.currentTimeMillis()
                        if (System.currentTimeMillis() - idleSince >= LINGER_MS) {
                            flushDelivered(token)
                            _status.value = _status.value.copy(running = false, problem = null)
                            stopSelf()
                            return
                        }
                        nap(5_000L)
                        continue
                    }
                    nap(r.pollSeconds.coerceIn(5, 120) * 1000L)
                    continue
                }
                idleSince = 0L
                failures = 0
                val noSignal = sendBatch(token, r.jobs)
                if (noSignal) nap(120_000L) else delay(1_000L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is GatewayError.Disconnected || e is GatewayError.NotLetIn) {
                    if (store.refused(e as GatewayError, System.currentTimeMillis())) {
                        _status.value = LiveStatus(running = false, problem = e.message)
                        GatewayNotes.removed(this)
                        CheckInWorker.cancel(this)
                        stopSelf()
                        return
                    }
                    _status.value = _status.value.copy(problem = store.hold)
                    store.log.add("Refused", "by the website: ${store.hold}")
                    refreshNote()
                    if (store.lastWakeAt > answeredWake) {
                        answeredWake = store.lastWakeAt
                        store.lastWakeResult = "The website did not let this phone in: ${store.hold}"
                    }
                    if (store.saver) { // the 15-minute check-in asks again
                        _status.value = _status.value.copy(running = false)
                        stopSelf()
                        return
                    }
                    nap(HOLD_MS)
                    continue
                }
                val why = (if (e is GatewayError.NoInternet) NetworkWait.blockedReason(this) else null) ?: e.message ?: "Could not reach the school."
                failures++
                if (failingSince == 0L) failingSince = System.currentTimeMillis()
                if (failures == 1) store.log.add("No contact", why)
                _status.value = _status.value.copy(problem = if (failures > 1) "$why (try $failures)" else why)
                refreshNote()
                // Battery saver: do not stay up fighting a bad connection for long; the website wakes
                // the phone again (every 5 minutes while SMS is waiting) and the check-in also tries.
                if (store.saver && failures >= 3 && System.currentTimeMillis() - failingSince >= GIVE_UP_MS) {
                    if (store.lastWakeAt > answeredWake) store.lastWakeResult = "Could not reach the school: $why"
                    _status.value = _status.value.copy(running = false)
                    stopSelf()
                    return
                }
                // Short waits at first (a woken phone's internet often returns within seconds), longer later.
                if (e is GatewayError.NoInternet) napOnline(backoff) else nap(backoff)
                backoff = (backoff * 2).coerceAtMost(60_000L)
            }
        }
    }

    /** Battery saver: stops the service once it has been idle long enough; returns true when stopped. */
    private fun sleepIfIdle(since: Long): Boolean {
        if (since == 0L || System.currentTimeMillis() - since < LINGER_MS) return false
        _status.value = _status.value.copy(running = false)
        stopSelf()
        return true
    }

    /**
     * Sends the batch; returns true when the SIM had no signal (the rest go back for later). Android's
     * limit (also when it is only likely, SmsPace.NEAR_LIMIT) is no problem to show: the website hands out more when there is room (SmsPace).
     */
    private suspend fun sendBatch(token: String, jobs: List<SmsJob>): Boolean {
        val results = try {
            sendJobs(jobs).also { ledger.queue(it) }
        } finally {
            held.finished(jobs)
        }
        val problem = results.lastOrNull { it.status == "retry" && it.reason != "limit" && pace.waitMs() == 0L }
        val delivered = SmsResults.drainDelivered().map { SmsResult(it, "delivered") }
        reportSafely(token, delivered)
        if (problem != null) _status.value = _status.value.copy(problem = problem.error)
        return problem != null
    }

    private suspend fun sendJobs(jobs: List<SmsJob>): List<SmsResult> {
        var results = emptyList<SmsResult>()
        holdWake {
            results = SmsBatch(ledger, pace, sender::parts, send = sender::send).run(jobs) { res ->
                val s = _status.value
                when (res.status) {
                    "sent" -> _status.value = s.copy(sentHere = s.sentHere + 1)
                    "failed" -> _status.value = s.copy(failedHere = s.failedHere + 1)
                }
                refreshNote()
            }
        }
        return results
    }

    /**
     * SMS that came inside the wake-up are sent first, before anything needs the internet, so
     * they go out even when the phone blocks this app's background internet. Results go to the
     * outbox and are reported as soon as the website can be reached.
     */
    private suspend fun sendPushed(): Boolean = PushedJobs.sending.withLock {
        val pushed = PushedJobs(this).all()
        if (pushed.isEmpty() || !phone.smsAllowed()) return@withLock false
        showNote("Sending ${pushed.size} SMS…")
        val results = sendJobs(pushed)
        ledger.queue(results)
        PushedJobs(this).remove(pushed.map { it.id })
        val sent = results.count { it.status == "sent" }
        store.lastWakeResult = GatewayText.pushedResult(sent, pushed.size, runCatching { pairingToken()?.let { ledger.flush(api, it, pace) } == true }.getOrDefault(false))
        true
    }

    private fun pairingToken(): String? = store.pairing()?.token

    private suspend fun flushDelivered(token: String) {
        val delivered = SmsResults.drainDelivered()
        if (delivered.isNotEmpty()) reportSafely(token, delivered.map { SmsResult(it, "delivered") })
    }

    /**
     * Results go into the phone's outbox first, then to the website. Anything the website has
     * not confirmed stays in the outbox and is sent on the next contact, so it is never lost.
     */
    private suspend fun reportSafely(token: String, results: List<SmsResult>) {
        ledger.queue(results)
        repeat(3) { attempt ->
            try {
                if (ledger.flush(api, token, pace)) return
            } catch (e: GatewayError.Disconnected) {
                throw e
            } catch (e: GatewayError.NotLetIn) {
                throw e
            } catch (_: Exception) {
                delay(5_000L * (attempt + 1))
            }
        }
    }

    private suspend fun beat(token: String): GatewayState {
        val h = phone.heartbeat(store)
        return api.heartbeat(token, h).also { store.told(h) }
    }

    private fun update(s: GatewayState, problem: String?) {
        store.heard(s)
        if (s.pushTokenBad) address { replace() }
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
        showNote(s.problem ?: GatewayText.summary(s.state, s.sentHere))
    }

    private fun showNote(text: String) {
        runCatching { getSystemService(NotificationManager::class.java)?.notify(NOTE_ID, note(text)) }
    }

    private fun note(text: String): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0))
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(this, R.color.brand_primary))
            .setContentTitle("Sending school SMS" + (store.known()?.schoolName?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            // Android 12+ hides it for the first 10 seconds. A wake-up is often done by then, and Google
            // slows down wake-ups that show nothing.
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}

/** Notifications about problems a person should know of, also when only the check-in runs. */
object GatewayNotes {
    private const val REMOVED_ID = 2
    private const val KEY_ID = 4
    private const val KEY_LOST_ID = 5
    private const val SENDING_ID = 6
    private const val KEY_LASTS_MS = 15 * 60_000L

    /** SMS from a wake-up that go out without the service: Google wants to see something for a wake-up. */
    fun sending(context: Context, count: Int) = show(context, SENDING_ID, "Sending school SMS", if (count == 1) "1 SMS" else "$count SMS")

    fun sendingDone(context: Context) = cancel(context, SENDING_ID)

    fun removed(context: Context) = show(context, REMOVED_ID, "SMS phone disconnected", GatewayError.REMOVED)

    /**
     * Only when it lasts: most phones answer again within seconds. After a day it says to connect
     * again, as a notification of its own, so the phone makes a sound once more. Returns the text.
     */
    fun keyUnreadable(context: Context, store: GatewayStore, now: Long = System.currentTimeMillis()): String {
        val ms = store.unreadable(now)
        val text = GatewayText.keyProblem(ms)
        if (ms >= GatewayText.KEY_LOST_MS) {
            cancel(context, KEY_ID)
            show(context, KEY_LOST_ID, "Connect this phone again", text)
        } else if (ms >= KEY_LASTS_MS) {
            show(context, KEY_ID, "School SMS are waiting", text)
        }
        return text
    }

    fun keyReadable(context: Context) = cancel(context, KEY_ID, KEY_LOST_ID)

    private fun cancel(context: Context, vararg ids: Int) {
        runCatching { ContextCompat.getSystemService(context, NotificationManager::class.java)?.let { m -> ids.forEach(m::cancel) } }
    }

    private fun show(context: Context, id: Int, title: String, text: String) {
        GatewayService.channel(context)
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0))
        val n = NotificationCompat.Builder(context, GatewayService.CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .build()
        runCatching { ContextCompat.getSystemService(context, NotificationManager::class.java)?.notify(id, n) }
    }
}

/** Plain-language lines (kept apart so they can be tested). */
object GatewayText {
    const val KEY_UNREADABLE = "This phone cannot read the school's key right now. It keeps trying by itself and stays connected. If this does not go away, restart the phone."
    const val KEY_LOST = "This phone could not read the school's key for a whole day. Tap \"Disconnect from school\" and connect it again with a new code from the website (SMS settings). Waiting SMS are not lost."
    const val KEY_LOST_MS = 24 * 60 * 60_000L

    /** What to do about a key that cannot be read, depending on how long that has been so. */
    fun keyProblem(ms: Long): String = if (ms >= KEY_LOST_MS) KEY_LOST else KEY_UNREADABLE

    const val START_REFUSED = "Android does not let sending stay on in the background, so waiting SMS go out about every 15 minutes. Open \"Keep this phone ready\" and allow battery use without limits."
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

    private const val NOT_REPORTED = ". Results are reported when the internet works."

    /** After a wake-up that carried SMS: "Sent 2 of 2 SMS from the wake-up and reported them." */
    fun pushedResult(sent: Int, total: Int, reported: Boolean): String =
        "Sent $sent of $total SMS from the wake-up" + if (reported) " and reported them." else NOT_REPORTED

    /** The outbox reached the website later: "…reported when the internet works." becomes "… and reported them." */
    fun markReported(result: String): String =
        if (result.endsWith(NOT_REPORTED)) result.removeSuffix(NOT_REPORTED) + " and reported them." else result

    /** After a plain wake-up, once the phone reached the school. [waiting]: still on the website, without those being sent now. */
    fun answered(secs: Long, sending: Int, waiting: Int): String =
        "Answered in $secs s, " + when {
            sending > 0 && waiting > 0 -> "sending $sending SMS, $waiting more waiting."
            sending > 0 -> "sending $sending SMS."
            waiting > 0 -> "$waiting SMS waiting."
            else -> "nothing waiting."
        }

    /** "18 Dec, 10:17 pm · Answered in 3 s, nothing waiting." (null before the first wake-up). */
    fun lastWake(at: Long, result: String, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): String? {
        if (at <= 0L) return null
        val f = java.text.SimpleDateFormat("d MMM, h:mm a", java.util.Locale.ENGLISH).apply { timeZone = zone }
        return f.format(java.util.Date(at)) + (if (result.isNotBlank()) " · $result" else "")
    }

    /** Why it goes slowly, for under that line. */
    fun slowWhy(s: GatewayState?): String =
        if (s?.pacedBy == "school") "This is the speed set on the website (SMS settings)." else "Android lets one app send only about 30 SMS parts in 30 minutes."

    /** "25 Dec, 3:00 PM" */
    fun time(at: Long, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): String =
        java.text.SimpleDateFormat("d MMM, h:mm a", java.util.Locale.ENGLISH).apply { timeZone = zone }.format(java.util.Date(at))

    /** Android's SMS limit: "Sending slowly: 142 waiting, done at about 11:40 AM" (null when nothing waits for it). */
    fun slow(s: GatewayState?): String? =
        if (s == null || !s.paced || s.waiting <= 0 || s.quietUntil != null) null
        else "Sending slowly: ${s.waiting} waiting" + (s.doneAbout?.let { ", done at about $it" } ?: "")

    fun summary(s: GatewayState?, sentHere: Int): String = when {
        s == null -> "Connecting to the school…"
        s.quietUntil != null && s.waiting > 0 -> "Night hours: ${s.waiting} SMS wait until ${s.quietUntil} · ${s.sentToday} of ${s.dailyLimit} sent today"
        s.quietUntil != null -> "Night hours until ${s.quietUntil} · ${s.sentToday} of ${s.dailyLimit} sent today"
        slow(s) != null -> "${slow(s)} · ${s.sentToday} of ${s.dailyLimit} sent today"
        s.waiting > 0 -> "Sending… ${s.waiting} waiting · ${s.sentToday} of ${s.dailyLimit} sent today"
        else -> "Ready · ${s.sentToday} of ${s.dailyLimit} sent today"
    }

}
