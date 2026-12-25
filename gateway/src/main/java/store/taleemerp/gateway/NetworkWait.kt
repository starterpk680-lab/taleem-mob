package store.taleemerp.gateway

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * After hours of deep sleep (Doze), Android gives a woken app its internet back a moment
 * later than the wake-up itself, and TECNO/Infinix/Xiaomi phones can take several seconds.
 * Calling the website before that fails at once (or hangs until a timeout), which looked
 * like "Starting…" forever. So a woken phone first waits, briefly, for a working connection.
 */
object NetworkWait {
    fun online(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    /**
     * Android's Data Saver blocks an app's internet whenever it is in the background, unless the
     * app is allowed "unrestricted data". A woken SMS app then cannot collect SMS until opened.
     */
    fun backgroundDataAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 24) return true
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        return cm.restrictBackgroundStatus != ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
    }

    /** The phone has internet, even if Android hides it from this app right now (battery or data settings, deep sleep). */
    @Suppress("DEPRECATION")
    fun anyInternet(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        cm.allNetworks.any { n -> cm.getNetworkCapabilities(n)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true }
    }.getOrDefault(false)

    /** Why the internet is not reachable for this app right now, in plain words; null if not blocked. */
    fun blockedReason(context: Context): String? {
        if (!backgroundDataAllowed(context)) {
            return "Data Saver is blocking the SMS app's internet in the background. Open the app → Keep this phone ready → Background internet → Allow."
        }
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
        return if (cm.activeNetwork == null && anyInternet(context)) {
            "The phone is blocking the SMS app's internet in the background (battery or data settings). Allow background data for TaleemERP SMS."
        } else {
            null
        }
    }

    /** Returns true as soon as the phone has working internet, false after [timeoutMs]. */
    suspend fun await(context: Context, timeoutMs: Long): Boolean {
        if (online(context)) return true
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        var callback: ConnectivityManager.NetworkCallback? = null
        return try {
            withTimeoutOrNull(timeoutMs) {
                suspendCancellableCoroutine { cont ->
                    val cb = object : ConnectivityManager.NetworkCallback() {
                        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                            if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) && cont.isActive
                            ) {
                                cont.resume(true)
                            }
                        }
                    }
                    callback = cb
                    if (runCatching { cm.registerDefaultNetworkCallback(cb) }.isFailure && cont.isActive) cont.resume(online(context))
                }
            } ?: online(context)
        } finally {
            callback?.let { cb -> runCatching { cm.unregisterNetworkCallback(cb) } }
        }
    }
}
