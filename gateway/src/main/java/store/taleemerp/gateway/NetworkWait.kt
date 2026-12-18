package store.taleemerp.gateway

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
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
