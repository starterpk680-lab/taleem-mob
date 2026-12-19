package store.taleemerp.gateway

import store.taleemerp.core.network.ServerAddress
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

/**
 * A light check-in every 15 minutes while the app sleeps (Android decides the exact
 * moment to save battery): tells the website the phone is fine (battery, signal, its
 * Firebase address) and sends anything still waiting, in case a wake-up was missed.
 */
class CheckInWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    companion object {
        private const val PERIODIC = "gateway-check-in"
        private const val NOW = "gateway-check-in-now"

        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(context: Context) {
            runCatching {
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    PERIODIC, ExistingPeriodicWorkPolicy.KEEP,
                    PeriodicWorkRequestBuilder<CheckInWorker>(15, TimeUnit.MINUTES).setConstraints(online).build(),
                )
            }
        }

        fun runNow(context: Context) {
            runCatching {
                WorkManager.getInstance(context).enqueueUniqueWork(
                    NOW, ExistingWorkPolicy.REPLACE,
                    OneTimeWorkRequestBuilder<CheckInWorker>().setConstraints(online)
                        .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST).build(),
                )
            }
        }

        fun cancel(context: Context) {
            runCatching {
                WorkManager.getInstance(context).cancelUniqueWork(PERIODIC)
                WorkManager.getInstance(context).cancelUniqueWork(NOW)
            }
        }
    }

    override suspend fun getForegroundInfo() = GatewayService.workerForegroundInfo(applicationContext)

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val store = GatewayStore(ctx)
        val pairing = store.pairing() ?: return Result.success()
        if (store.stopped) return Result.success()
        if (store.pushToken.isNullOrBlank()) GatewayPush.refreshToken(ctx)
        val api = GatewayApi(BuildConfig.API_BASE_URL, address = ServerAddress.get(ctx, BuildConfig.API_BASE_URL))
        val phone = PhoneInfo(ctx)
        return try {
            val s = api.heartbeat(pairing.token, phone.heartbeat(store))
            store.serverCanWake = s.canWake
            // Reports kept from an earlier bad connection (see DeliveryLedger).
            runCatching { DeliveryLedger(ctx).flush(api, pairing.token) }
            // Always on: make sure the sending service is running.
            if (!store.saver) {
                if (!GatewayService.status.value.running) runCatching { GatewayService.start(ctx) }
                return Result.success()
            }
            if (s.waiting > 0 && s.active && !s.paused && phone.smsAllowed() && !GatewayService.status.value.running) {
                // Prefer the service (shows progress); if Android does not allow it from here, send a small batch now.
                val started = runCatching { GatewayService.wake(ctx, fallbackToWorker = false) }.getOrDefault(false)
                if (!started) sendNow(api, pairing.token, phone)
            }
            Result.success()
        } catch (_: GatewayError.Disconnected) {
            store.clear()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private suspend fun sendNow(api: GatewayApi, token: String, phone: PhoneInfo) {
        val sender = SmsSender(applicationContext, phone)
        val ledger = DeliveryLedger(applicationContext)
        repeat(3) {
            val r = api.jobs(token, limit = 10)
            if (r.jobs.isEmpty()) return
            val results = mutableListOf<SmsResult>()
            for ((i, job) in r.jobs.withIndex()) {
                if (ledger.alreadySent(job.id)) {
                    results += SmsResult(job.id, "sent")
                    continue
                }
                val res = sender.send(job)
                if (res.status == "sent") ledger.markSent(job.id)
                results += res
                if (res.status == "retry") {
                    r.jobs.drop(i + 1).forEach { results += SmsResult(it.id, "retry", "No mobile signal on the SIM.") }
                    break
                }
                if (i < r.jobs.lastIndex) delay(2_500L)
            }
            delay(3_000L) // let delivery reports arrive
            ledger.queue(results + SmsResults.drainDelivered().map { SmsResult(it, "delivered") })
            ledger.flush(api, token)
            if (results.any { it.status == "retry" }) return
        }
    }
}
