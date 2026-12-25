package store.taleemerp.gateway

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Wake-ups from the website through Firebase Cloud Messaging: the same always-open
 * Google Play connection WhatsApp uses. In battery saver the app sleeps; when the school
 * queues SMS, the website sends a silent high-priority push, Android wakes this app for
 * a moment, it sends what is waiting and sleeps again. Nothing runs in between.
 *
 * Firebase is started from the build's settings (no google-services file in Git).
 * A build without them still works: the app then stays awake ("Always on").
 */
object GatewayPush {
    val inBuild: Boolean get() = BuildConfig.FIREBASE_APP_ID.isNotBlank() && BuildConfig.FIREBASE_SENDER_ID.isNotBlank()

    fun init(context: Context): Boolean {
        if (!inBuild) return false
        return runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(
                    context,
                    FirebaseOptions.Builder()
                        .setApiKey(BuildConfig.FIREBASE_API_KEY)
                        .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                        .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                        .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
                        .build(),
                )
            }
        }.isSuccess
    }

    fun address(context: Context) = object : PushAddress {
        override suspend fun current(): String? = ask(context)

        override suspend fun forget() {
            if (!init(context)) return
            runCatching {
                suspendCancellableCoroutine<Unit> { cont -> FirebaseMessaging.getInstance().deleteToken().addOnCompleteListener { cont.resume(Unit) } }
            }
        }
    }

    private suspend fun ask(context: Context): String? {
        if (!init(context)) return null
        return runCatching {
            suspendCancellableCoroutine<String?> { cont ->
                FirebaseMessaging.getInstance().token
                    .addOnSuccessListener { cont.resume(it) }
                    .addOnFailureListener { cont.resume(null) }
            }
        }.getOrNull()
    }
}

/** Receives the website's silent wake-ups and new Firebase addresses. */
class GatewayMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        GatewayStore(this).pushToken = token
        CheckInWorker.runNow(this) // tell the website the new address
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val type = message.data["type"]
        if (type != "sms_wake" && type != "sms_jobs") return
        val store = GatewayStore(this)
        val late = WakeCounts.lowered(message)
        WakeCounts(this).add(late)
        val check = message.data["check"]?.toLongOrNull()
        if (check != null) store.wakeCheck = check
        store.log.add("Wake-up", (if (type == "sms_jobs") "with SMS inside" else if (check != null) "daily self-test" else "without SMS") + if (late) ", delayed by Android" else "")
        // The status text is written before the wake-up time: the service answers the newest
        // wake-up time, so its answer can never be overwritten by this older "Received…" text.
        val receivedAt = System.currentTimeMillis()
        val high = message.priority == RemoteMessage.PRIORITY_HIGH
        if (type == "sms_jobs") {
            // The SMS themselves, encrypted with this phone's key: kept, then sent without needing internet.
            val jobs = store.pushKey?.let { PushCrypto.open(it, message.data["n"], message.data["c"]) }
            if (jobs != null && jobs.isNotEmpty() && PushedJobs(this).add(jobs)) {
                store.lastWakeResult = "Received ${jobs.size} SMS. Sending…"
                store.lastWakeAt = receivedAt
                // Tried even when Google lowered the priority: Android still allows it when the app's
                // battery use is "No restrictions" (part of "Keep this phone ready").
                if (!GatewayService.wake(this, fallbackToWorker = false, woken = true)) {
                    store.lastWakeResult = "Received ${jobs.size} SMS; Android " + (if (high) "did not let the app start" else "delayed the wake-up") + ", so they are sent in the background."
                    PushedWorker.runNow(this) // needs no internet
                }
                return
            }
            // Could not be read (e.g. a new key the website does not know yet): collect them over the internet.
            store.lastWakeResult = "Received SMS that could not be read. Collecting them over the internet…"
        } else {
            store.lastWakeResult = "Received. Connecting to the school…"
        }
        store.lastWakeAt = receivedAt
        // Android lets a high-priority wake-up start sending at once. When it was lowered
        // (the phone saves battery hard) and Android refuses, the urgent check-in sends instead.
        // Tried even when Google lowered the priority (allowed when battery use is "No restrictions").
        if (!GatewayService.wake(this, fallbackToWorker = false, woken = true)) {
            if (type == "sms_wake") store.lastWakeResult = "Received, but Android delayed it to save battery. Allow the app to run in the background (Keep sending with the screen off)."
            CheckInWorker.runNow(this)
        }
    }
}
