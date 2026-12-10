package store.taleemerp.app.push

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import store.taleemerp.app.BuildConfig
import store.taleemerp.core.data.SessionRepository
import kotlin.coroutines.resume

/**
 * Instant notifications through Firebase Cloud Messaging: the same
 * always-open Google Play connection WhatsApp-style apps use, so messages
 * arrive within seconds even on 2G and while the app is closed, without
 * the app running in the background or draining the battery.
 *
 * Firebase is started from the build's settings (no google-services file
 * in Git). A build without them still works; Profile says pushes are off.
 */
class PushManager(private val context: Context, private val session: SessionRepository, private val scope: CoroutineScope) {
    enum class State { NotInBuild, Starting, Ready, Failed }

    private val _state = MutableStateFlow(if (inBuild) State.Starting else State.NotInBuild)
    val state: StateFlow<State> = _state.asStateFlow()

    companion object {
        val inBuild: Boolean get() = BuildConfig.FIREBASE_APP_ID.isNotBlank() && BuildConfig.FIREBASE_SENDER_ID.isNotBlank()
    }

    fun start() {
        Notifier.createChannels(context)
        if (!inBuild) return
        val ok = runCatching {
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
        _state.value = if (ok) State.Ready else State.Failed
        sync()
    }

    /** Sends this phone's address to every signed-in school (only where it changed). */
    fun sync() {
        if (_state.value != State.Ready) return
        scope.launch {
            val token = fetchToken() ?: return@launch
            session.registerPush(token)
        }
    }

    /** Firebase gave this phone a new address (first start, app data cleared, or token rotated). */
    fun onNewToken(token: String) {
        scope.launch { session.registerPush(token) }
    }

    private suspend fun fetchToken(): String? = runCatching {
        suspendCancellableCoroutine<String?> { cont ->
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resume(null) }
        }
    }.getOrNull()
}
