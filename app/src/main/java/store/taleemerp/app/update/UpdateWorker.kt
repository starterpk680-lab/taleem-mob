package store.taleemerp.app.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import store.taleemerp.app.TaleemApp
import store.taleemerp.app.push.Notifier
import store.taleemerp.core.update.UpdateState

/**
 * Twice a day, with the app closed: is there a new version? Then the phone shows it like any other
 * notification, once for each version. With the app open the floating card says it ([UpdatePopup]).
 */
class UpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as? TaleemApp)?.container ?: return Result.success()
        val updater = container.updater ?: return Result.success()
        if (container.onScreen) return Result.success()
        updater.check()
        val r = (updater.state.value as? UpdateState.Available)?.release ?: return Result.success()
        val told = applicationContext.getSharedPreferences("updates", Context.MODE_PRIVATE)
        if (r.versionCode <= told.getInt("told", 0) || !Notifier.allowed(applicationContext)) return Result.success()
        told.edit().putInt("told", r.versionCode).apply()
        Notifier.update(applicationContext, "A new version of TaleemERP is here", r.notes.ifBlank { "Tap to update. Your sign-in and data stay as they are." })
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val work = PeriodicWorkRequestBuilder<UpdateWorker>(12, TimeUnit.HOURS).setInitialDelay(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork("app-update", ExistingPeriodicWorkPolicy.KEEP, work)
        }
    }
}
