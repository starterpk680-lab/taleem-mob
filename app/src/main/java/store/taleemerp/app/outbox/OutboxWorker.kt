package store.taleemerp.app.outbox

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import store.taleemerp.app.TaleemApp
import store.taleemerp.app.push.Notifier
import java.util.concurrent.TimeUnit

/**
 * Sends saves that were made without signal. Android runs it as soon as the
 * phone has a connection, even if the app was closed or the phone restarted,
 * and tries again later (30 s, 1 min, 2 min … up to a few hours) while the
 * connection keeps failing.
 */
class OutboxWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as TaleemApp).container
        val r = container.outboxSender.flush()
        r.sent.filter { it.kind == "handin" }.forEach { item ->
            // The hand-in reached the school: the copy kept on the phone is no longer needed.
            item.ref?.split(':')?.takeIf { it.size == 3 }?.let { (_, child, hw) ->
                container.drafts.delete(item.account, child.toLong(), hw.toLong())
            }
        }
        if (r.sent.isNotEmpty()) {
            container.outboxSent.tryEmit(r.sent.size)
            Notifier.outbox(
                applicationContext,
                if (r.sent.size == 1) "Sent: ${r.sent.first().title}" else "${r.sent.size} saved items sent",
                if (r.sent.size == 1) "It reached the school now that there is internet." else r.sent.joinToString("\n") { it.title },
            )
        }
        if (r.refused.isNotEmpty()) {
            Notifier.outbox(
                applicationContext,
                if (r.refused.size == 1) "Could not send: ${r.refused.first().title}" else "${r.refused.size} items could not be sent",
                "Open the app to see why. " + (r.refused.first().lastError ?: ""),
            )
        }
        return if (r.offline && r.stillWaiting > 0) Result.retry() else Result.success()
    }

    companion object {
        private const val NAME = "outbox"

        fun schedule(context: Context) {
            val request = OneTimeWorkRequestBuilder<OutboxWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            // A run already going may have read the list before the newest save: queue one more after it.
            WorkManager.getInstance(context).enqueueUniqueWork(NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }
    }
}
