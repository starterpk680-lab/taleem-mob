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

    /** Asks Firebase for this phone's address and remembers it (null when Firebase is not available). */
    suspend fun refreshToken(context: Context): String? {
        if (!init(context)) return null
        val token = runCatching {
            suspendCancellableCoroutine<String?> { cont ->
                FirebaseMessaging.getInstance().token
                    .addOnSuccessListener { cont.resume(it) }
                    .addOnFailureListener { cont.resume(null) }
            }
        }.getOrNull()
        if (!token.isNullOrBlank()) GatewayStore(context).pushToken = token
        return token
    }
}

/** Receives the website's silent wake-ups and new Firebase addresses. */
class GatewayMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        GatewayStore(this).pushToken = token
        CheckInWorker.runNow(this) // tell the website the new address
    }

    override fun onMessageReceived(message: RemoteMessage) {
        if (message.data["type"] != "sms_wake") return
        val store = GatewayStore(this)
        store.lastWakeAt = System.currentTimeMillis()
        // Android lets a high-priority wake-up start sending at once. When it was lowered
        // (the phone saves battery hard), the urgent check-in sends instead.
        if (message.priority == RemoteMessage.PRIORITY_HIGH && GatewayService.wake(this, woken = true)) {
            store.lastWakeResult = "Received. Connecting to the school…"
        } else {
            store.lastWakeResult = "Received, but Android delayed it to save battery. Allow the app to run in the background (Keep sending with the screen off)."
            CheckInWorker.runNow(this)
        }
    }
}
