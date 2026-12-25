package store.taleemerp.gateway

import kotlinx.coroutines.delay

/** Where this phone's Firebase address comes from (Firebase itself; a stand-in in tests). */
interface PushAddress {
    suspend fun current(): String?
    suspend fun forget()
}

/** One check-in with the school, without Android's worker around it so that it can be tested. */
class CheckIn(
    private val store: GatewayStore,
    private val api: GatewayApi,
    private val ledger: DeliveryLedger,
    private val address: PushAddress,
    private val heartbeat: () -> Heartbeat,
    private val smsAllowed: () -> Boolean,
    /** The sending service is running. */
    private val running: () -> Boolean,
    /** Starts the sending service; false when Android refuses. */
    private val startService: () -> Boolean,
    private val gapMs: Long = SmsBatch.GAP_MS,
    private val settleMs: Long = 3_000L,
    private val now: () -> Long = System::currentTimeMillis,
    private val send: suspend (SmsJob) -> SmsResult,
) {
    enum class Outcome { Done, TryAgain }

    suspend fun run(): Outcome {
        val pairing = store.pairing() ?: return Outcome.Done
        if (store.stopped) return Outcome.Done
        if (store.pushToken.isNullOrBlank()) address.current()?.let { store.pushToken = it }
        return try {
            val s = api.heartbeat(pairing.token, heartbeat())
            store.serverCanWake = s.canWake
            // Reports kept from an earlier bad connection (see DeliveryLedger).
            runCatching { ledger.flush(api, pairing.token) }
            // Always on: make sure the sending service is running.
            if (!store.saver) {
                if (!running()) startService()
                return Outcome.Done
            }
            if (s.waiting > 0 && s.active && !s.paused && smsAllowed() && !running()) {
                // Prefer the service (shows progress); if Android does not allow it from here, send a small batch now.
                if (!startService()) sendNow(pairing.token)
            }
            Outcome.Done
        } catch (_: GatewayError.Disconnected) {
            store.clear()
            Outcome.Done
        } catch (_: Exception) {
            Outcome.TryAgain
        }
    }

    private suspend fun sendNow(token: String) {
        repeat(3) {
            val r = api.jobs(token, limit = 10)
            if (r.jobs.isEmpty()) return
            val results = SmsBatch(ledger, gapMs, send).run(r.jobs)
            delay(settleMs) // let delivery reports arrive
            ledger.queue(results + SmsResults.drainDelivered().map { SmsResult(it, "delivered") })
            ledger.flush(api, token)
            if (results.any { it.status == "retry" }) return
        }
    }
}
