package store.taleemerp.gateway

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.BatteryManager
import android.os.Build
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat

/** A SIM card found in the phone: [slot] 0 = SIM 1; [subscriptionId] is Android's id used to send from it. */
data class Sim(val slot: Int, val carrier: String?, val number: String?, val subscriptionId: Int)

/** Detects the phone, its SIM cards, battery and network by itself — nothing to type. */
class PhoneInfo(private val context: Context) {

    fun device() = DeviceInfo(
        brand = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }.take(40),
        model = Build.MODEL.take(60),
        android = Build.VERSION.RELEASE.take(20),
        appVersion = BuildConfig.VERSION_NAME.take(20),
    )

    /** The phone has a screen lock: after a restart nothing runs until it was unlocked once. */
    fun screenLock(): Boolean = runCatching {
        val k = ContextCompat.getSystemService(context, android.app.KeyguardManager::class.java)
        if (Build.VERSION.SDK_INT >= 23) k?.isDeviceSecure == true else k?.isKeyguardSecure == true
    }.getOrDefault(false)

    fun smsAllowed() = ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED

    fun canReadSims() = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun sims(): List<Sim> {
        if (Build.VERSION.SDK_INT < 22 || !canReadSims()) return listOf(Sim(0, null, null, -1))
        return try {
            val sm = context.getSystemService(SubscriptionManager::class.java) ?: return listOf(Sim(0, null, null, -1))
            sm.activeSubscriptionInfoList.orEmpty()
                .map { s ->
                    @Suppress("DEPRECATION")
                    val number = runCatching { s.number }.getOrNull()?.takeIf { it.isNotBlank() }
                    Sim(s.simSlotIndex.coerceIn(0, 3), s.carrierName?.toString()?.trim()?.take(40)?.ifBlank { null } ?: s.displayName?.toString()?.take(40), number?.take(20), s.subscriptionId)
                }
                .distinctBy { it.slot }
                .sortedBy { it.slot }
                .ifEmpty { listOf(Sim(0, null, null, -1)) }
        } catch (_: SecurityException) {
            listOf(Sim(0, null, null, -1))
        }
    }

    fun simInfo() = sims().map { SimInfo(it.slot, it.carrier, it.number) }

    /** Battery percent and whether it is charging. */
    fun battery(): Pair<Int?, Boolean?> {
        val i: Intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null to null
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else null
        val plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        return pct to plugged
    }

    @Suppress("DEPRECATION")
    fun network(): String? {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val n = cm.activeNetworkInfo?.takeIf { it.isConnected } ?: return null
        return when (n.type) {
            ConnectivityManager.TYPE_WIFI -> "wifi"
            ConnectivityManager.TYPE_MOBILE -> "mobile"
            else -> "other"
        }
    }

    fun heartbeat(store: GatewayStore? = null): Heartbeat {
        val (b, c) = battery()
        return Heartbeat(
            b, c, network(), simInfo(), BuildConfig.VERSION_NAME, smsAllowed(),
            pushToken = store?.pushToken,
            wakeMode = store?.let { if (it.alwaysOn || it.pushToken.isNullOrBlank()) "always" else "push" },
            backgroundData = NetworkWait.backgroundDataAllowed(context),
            lastWake = store?.let { GatewayText.lastWake(it.lastWakeAt, it.lastWakeResult)?.take(160) },
            pushKey = store?.pushKey,
            smsPace = SmsPace.PARTS,
            wakes = store?.let { WakeCounts(context).week() },
            wakeCheck = store?.wakeCheck?.takeIf { it > 0L },
        )
    }
}
