package store.taleemerp.gateway

import kotlinx.coroutines.delay

/** Sends SMS one by one from the SIM (no internet needed). The same for the service, the check-in and pushed SMS. */
class SmsBatch(
    private val ledger: DeliveryLedger,
    /** Android's own SMS limit: what does not fit waits. */
    private val pace: SmsPace,
    /** How many parts this phone makes of an SMS. */
    private val parts: (SmsJob) -> Int,
    private val gapMs: Long = GAP_MS,
    private val send: suspend (SmsJob) -> SmsResult,
) {
    companion object {
        const val GAP_MS = 2_500L // carriers block phones that send too fast
    }

    suspend fun run(jobs: List<SmsJob>, onResult: (SmsResult) -> Unit = {}): List<SmsResult> {
        val results = mutableListOf<SmsResult>()
        var stopped = false
        for ((i, job) in jobs.withIndex()) {
            if (stopped) {
                results += SmsResult(job.id, "not_tried") // the SIM or the limit just said no: this one was not even started
                continue
            }
            // Handed out again (its earlier report was late): never text the parent twice.
            if (ledger.alreadySent(job.id)) {
                results += SmsResult(job.id, "sent")
                continue
            }
            val before = pace.used()
            if (!pace.take(parts(job).coerceAtLeast(1))) {
                stopped = true
                results += SmsResult(job.id, "not_tried")
                continue
            }
            val res = send(job)
            if (res.reason == "limit" || (res.reason == "unconfirmed" && before >= SmsPace.NEAR_LIMIT)) pace.limitReached()
            if (res.status == "sent") ledger.markSent(job.id)
            if (res.status == "retry") stopped = true
            results += res
            onResult(res)
            if (!stopped && i < jobs.lastIndex) delay(gapMs)
        }
        return results
    }
}
