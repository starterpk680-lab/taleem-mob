package store.taleemerp.gateway

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * After the phone restarts or the app is updated (unless sending was stopped on purpose):
 * always on → start sending again; battery saver → keep the 15-minute check-in and check once now.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val store = GatewayStore(context)
        if (!store.paired || store.stopped) return
        store.log.add(if (intent.action == Intent.ACTION_BOOT_COMPLETED) "Phone restarted" else "App updated")
        CheckInWorker.schedule(context)
        if (store.saver) CheckInWorker.runNow(context) else runCatching { GatewayService.start(context) }
    }
}
