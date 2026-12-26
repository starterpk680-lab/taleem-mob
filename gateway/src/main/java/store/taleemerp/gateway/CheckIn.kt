package store.taleemerp.gateway

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** One check-in with the school, without Android's worker around it so that it can be tested. */
class CheckIn(
    private val store: GatewayStore,
    private val api: GatewayApi,
    private val ledger: DeliveryLedger,
    private val held: HeldSms,
    private val address: PushAddress,
    private val pace: SmsPace,
    private val parts: (SmsJob) -> Int,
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
    enum class Outcome { Done, TryAgain, Removed }

    suspend fun run(): Outcome {
        if (!store.paired || store.stopped) return Outcome.Done
        // Connected, but the phone cannot read the key at the moment: not the same as "never connected".
        val token = store.pairing()?.token ?: return Outcome.TryAgain
        store.readable()
        store.lastCheckAt = now()
        val keeper = AddressKeeper(store, address, now)
        keeper.refresh()
        return try {
            var s = beat(token)
            // The website cannot wake this phone any more: tell it the new address in this same check-in.
            if (s.pushTokenBad && keeper.replace()) s = beat(token)
            // Reports kept from an earlier bad connection (see DeliveryLedger).
            runCatching { ledger.flush(api, token, pace) }
            // While Android's limit is reached there is nothing to start for.
            val waiting = s.waiting > 0 && s.active && !s.paused && smsAllowed() && pace.free() > 0
            if (!running() && (waiting || !store.saver)) {
                // Prefer the service (shows progress, stays on in "Always on"); if Android refuses, send a small batch now.
                val started = startService()
                if (!store.saver) store.startRefusedAt = if (started) 0L else now()
                if (!started && waiting) sendNow(token)
            }
            Outcome.Done
        } catch (e: CancellationException) {
            throw e
        } catch (e: GatewayError) {
            when {
                e !is GatewayError.Disconnected && e !is GatewayError.NotLetIn -> Outcome.TryAgain
                store.refused(e, now()) -> Outcome.Removed
                else -> Outcome.Done // the next check-in asks again
            }
        } catch (_: Exception) {
            Outcome.TryAgain
        }
    }

    private suspend fun beat(token: String): GatewayState {
        val h = heartbeat()
        return api.heartbeat(token, h).also {
            store.told(h)
            store.heard(it, now())
        }
    }

    private suspend fun sendNow(token: String) {
        repeat(3) {
            val r = held.collect(api, token, limit = 10, parts = pace.free())
            if (r.jobs.isEmpty()) return
            val results = try {
                SmsBatch(ledger, pace, parts, gapMs, send).run(r.jobs).also { ledger.queue(it) }
            } finally {
                held.finished(r.jobs)
            }
            delay(settleMs) // let delivery reports arrive
            ledger.queue(SmsResults.drainDelivered().map { SmsResult(it, "delivered") })
            ledger.flush(api, token, pace)
            if (results.any { it.status == "retry" || it.status == "not_tried" }) return
        }
    }
}
