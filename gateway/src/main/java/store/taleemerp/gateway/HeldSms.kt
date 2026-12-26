package store.taleemerp.gateway

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Collects SMS from the website, and tells it which ones this phone still has. The website gives back
 * at once every other SMS it thinks is here (one from a wake-up that could not be opened, for example),
 * instead of waiting two minutes. So the list must be complete: an SMS that is missing from it is
 * handed out again, and a parent could get it twice.
 */
class HeldSms(private val pushed: PushedJobs, private val ledger: DeliveryLedger) {
    companion object {
        /** One question at a time: the answer to one must be in the list of the next. */
        private val asking = Mutex()

        /** Collected and not finished, by whoever in this app (service or check-in). */
        private val busy = mutableSetOf<Long>()
    }

    /**
     * Waiting from a wake-up, being sent, or sent but not reported yet. Null when the phone cannot read
     * what it keeps right now: then nothing is said and the website waits its two minutes.
     */
    fun ids(): List<Long>? {
        // In the order an SMS moves (kept or busy, then the outbox), so none slips through in between.
        val kept = pushed.ids() ?: return null
        val now = synchronized(busy) { busy.toList() }
        return (kept + now + ledger.pending().map { it.id }).distinct()
    }

    /** Call [finished] when the results of these SMS are in the outbox. */
    suspend fun collect(api: GatewayApi, token: String, limit: Int, parts: Int?): JobsResponse = asking.withLock {
        val r = api.jobs(token, limit, parts, ids())
        val mine = pushed.collected(r.jobs)
        synchronized(busy) { mine.forEach { busy += it.id } }
        r.copy(jobs = mine)
    }

    fun finished(jobs: List<SmsJob>) = synchronized(busy) { jobs.forEach { busy -= it.id } }
}
