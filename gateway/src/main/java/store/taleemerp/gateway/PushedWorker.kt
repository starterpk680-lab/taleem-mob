package store.taleemerp.gateway

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.withLock
import store.taleemerp.core.network.ServerAddress

/**
 * Sends SMS that came inside a wake-up when Android did not let the sending service start
 * (the push was lowered to normal priority). Unlike the check-in it has **no internet
 * condition**: SMS go from the SIM, results wait in the outbox until the internet works.
 */
class PushedWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    companion object {
        private const val NAME = "gateway-pushed-sms"

        fun runNow(context: Context) {
            runCatching {
                WorkManager.getInstance(context).enqueueUniqueWork(
                    NAME, ExistingWorkPolicy.APPEND_OR_REPLACE,
                    OneTimeWorkRequestBuilder<PushedWorker>().setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST).build(),
                )
            }
        }
    }

    override suspend fun getForegroundInfo() = GatewayService.workerForegroundInfo(applicationContext)

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val store = GatewayStore(ctx)
        val pairing = store.pairing() ?: return Result.success()
        if (store.stopped) return Result.success()
        val phone = PhoneInfo(ctx)
        if (!phone.smsAllowed()) return Result.success() // the website collects them again later
        return PushedJobs.sending.withLock { send(ctx, store, pairing.token, phone) }
    }

    private suspend fun send(ctx: Context, store: GatewayStore, token: String, phone: PhoneInfo): Result {
        val pushed = PushedJobs(ctx)
        val jobs = pushed.all()
        if (jobs.isEmpty()) return Result.success()
        val ledger = DeliveryLedger(ctx)
        val sender = SmsSender(ctx, phone)
        val results = mutableListOf<SmsResult>()
        for ((i, job) in jobs.withIndex()) {
            if (results.any { it.status == "retry" }) {
                results += SmsResult(job.id, "retry", "No mobile signal on the SIM.")
                continue
            }
            if (ledger.alreadySent(job.id)) {
                results += SmsResult(job.id, "sent")
                continue
            }
            val res = sender.send(job)
            if (res.status == "sent") ledger.markSent(job.id)
            results += res
            if (i < jobs.lastIndex) delay(2_500L)
        }
        ledger.queue(results)
        pushed.remove(jobs.map { it.id })
        val reported = runCatching {
            ledger.flush(GatewayApi(BuildConfig.API_BASE_URL, address = ServerAddress.get(ctx, BuildConfig.API_BASE_URL)), token)
        }.getOrDefault(false)
        store.lastWakeResult = "Sent ${results.count { it.status == "sent" }} of ${jobs.size} SMS from the wake-up" +
            if (reported) " and reported them." else ". Results are reported when the internet works."
        return Result.success()
    }
}
