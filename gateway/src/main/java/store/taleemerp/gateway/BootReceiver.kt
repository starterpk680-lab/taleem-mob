package store.taleemerp.gateway

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Starts sending again after the phone restarts or the app is updated (unless it was stopped on purpose). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val store = GatewayStore(context)
        if (store.pairing() != null && !store.stopped) runCatching { GatewayService.start(context) }
    }
}
