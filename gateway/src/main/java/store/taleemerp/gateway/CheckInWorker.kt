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

        /** Both ways back: this check-in and, for phones that cancel it, the alarm. */
        fun schedule(context: Context) {
            Watchdog.set(context)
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
            Watchdog.cancel(context)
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
        if (!store.paired || store.stopped) return Result.success()
        Watchdog.set(ctx)
        val phone = PhoneInfo(ctx)
        val sender = SmsSender(ctx, phone)
        val checkIn = CheckIn(
            store = store,
            api = GatewayApi(BuildConfig.API_BASE_URL, address = ServerAddress.get(ctx, BuildConfig.API_BASE_URL)),
            ledger = DeliveryLedger(ctx),
            held = HeldSms(PushedJobs(ctx), DeliveryLedger(ctx)),
            address = GatewayPush.address(ctx),
            pace = SmsPace(ctx),
            parts = sender::parts,
            heartbeat = { phone.heartbeat(store) },
            smsAllowed = phone::smsAllowed,
            running = { GatewayService.status.value.running },
            startService = { GatewayService.wake(ctx, fallbackToWorker = false) },
            send = sender::send,
        )
        return when (checkIn.run()) {
            CheckIn.Outcome.Done -> {
                GatewayNotes.keyReadable(ctx)
                Result.success()
            }
            CheckIn.Outcome.Removed -> {
                GatewayNotes.removed(ctx)
                cancel(ctx)
                Result.success()
            }
            CheckIn.Outcome.TryAgain -> {
                if (store.pairing() == null) GatewayNotes.keyUnreadable(ctx, store)
                Result.retry()
            }
        }
    }
}
