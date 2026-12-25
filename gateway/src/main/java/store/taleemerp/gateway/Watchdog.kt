package store.taleemerp.gateway

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat

/**
 * A second way to wake up. Some phones quietly cancel the 15-minute check-in (WorkManager);
 * an alarm is a separate part of Android. It only looks whether everything runs and whether
 * something waits, and starts what is missing.
 *
 * Exact alarms: allowed without asking up to Android 11, given at installation on Android 12
 * (SCHEDULE_EXACT_ALARM) and from Android 13 (USE_EXACT_ALARM, which only Play Store restricts;
 * this app comes from our website). If a phone still says no, the alarm may come later, up to an hour.
 */
object Watchdog {
    const val EVERY_MS = 15 * 60_000L

    /** Nothing asked the school for this long: the check-in did not come (it is due every 15 minutes). */
    const val STALE_MS = 25 * 60_000L

    fun set(context: Context) {
        val alarms = ContextCompat.getSystemService(context, AlarmManager::class.java) ?: return
        val at = SystemClock.elapsedRealtime() + EVERY_MS
        val type = AlarmManager.ELAPSED_REALTIME_WAKEUP
        runCatching {
            val i = intent(context)
            when {
                Build.VERSION.SDK_INT < 23 -> alarms.setExact(type, at, i)
                Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms() ->
                    try {
                        alarms.setExactAndAllowWhileIdle(type, at, i)
                    } catch (_: SecurityException) {
                        alarms.setAndAllowWhileIdle(type, at, i)
                    }
                else -> alarms.setAndAllowWhileIdle(type, at, i)
            }
        }
    }

    fun cancel(context: Context) {
        runCatching { ContextCompat.getSystemService(context, AlarmManager::class.java)?.cancel(intent(context)) }
    }

    private fun intent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, WatchdogReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0),
    )

    /** Is something missing? [sinceCheck]: how long ago this phone last tried to ask the school. */
    fun mustStart(saver: Boolean, running: Boolean, pushedWaiting: Boolean, sinceCheck: Long, anyInternet: Boolean): Boolean = when {
        running -> sinceCheck !in 0..STALE_MS // running, but its loop sleeps: wake it
        pushedWaiting || !saver -> true
        else -> sinceCheck !in 0..STALE_MS && anyInternet
    }
}

class WatchdogReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = GatewayStore(context)
        if (!store.paired || store.stopped) return
        CheckInWorker.schedule(context) // also sets the next alarm
        val pushed = PushedJobs(context).all().isNotEmpty()
        val start = Watchdog.mustStart(
            saver = store.saver, running = GatewayService.status.value.running, pushedWaiting = pushed,
            sinceCheck = System.currentTimeMillis() - store.lastCheckAt, anyInternet = NetworkWait.anyInternet(context),
        )
        if (!start) return
        store.log.add("Alarm", "sending was not running, or nothing asked the school for long; starting")
        if (GatewayService.wake(context)) return
        if (!store.saver) store.startRefusedAt = System.currentTimeMillis()
        if (pushed) PushedWorker.runNow(context)
    }
}
