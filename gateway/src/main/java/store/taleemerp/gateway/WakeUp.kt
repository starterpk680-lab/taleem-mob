package store.taleemerp.gateway

/**
 * What to do with a wake-up from the website. Without Firebase and Android around it, so that it can
 * be tested. When SMS that came inside are not sent at once, the log says why.
 */
class WakeUp(
    private val store: GatewayStore,
    private val pushed: PushedJobs,
    private val now: () -> Long = System::currentTimeMillis,
    /** Starts the sending service; false when Android refuses. */
    private val start: () -> Boolean,
    /** Sends the kept SMS in the background; needs no internet. */
    private val sendKept: () -> Unit,
    /** Asks the website in the background. */
    private val checkIn: () -> Unit,
) {
    companion object {
        const val NOT_SENT = "SMS not sent"
        const val NO_KEY = "this phone cannot read its key right now"
        const val WRONG_KEY = "locked with another key than this phone has, or damaged on the way"

        fun tooLate(exp: Long, now: Long, zone: java.util.TimeZone = java.util.TimeZone.getDefault()) =
            "too late: they had to go before ${GatewayText.time(exp * 1000, zone)}, and this phone's clock says ${GatewayText.time(now, zone)}. Is its time right?"

        const val REFUSED = "Android refused to start sending; trying in the background"
    }

    /** [high]: Google delivered it with high priority. */
    fun received(type: String?, n: String?, c: String?, high: Boolean) {
        // The status text is written before the wake-up time: the service answers the newest
        // wake-up time, so its answer can never be overwritten by this older "Received…" text.
        val receivedAt = now()
        if (type == "sms_jobs") {
            // The SMS themselves, encrypted with this phone's key: kept, then sent without needing internet.
            val count = keep(n, c)
            if (count > 0) {
                store.lastWakeResult = "Received $count SMS. Sending…"
                store.lastWakeAt = receivedAt
                // Tried even when Google lowered the priority: Android still allows it when the app's
                // battery use is "No restrictions" (part of "Keep this phone ready").
                if (!start()) {
                    store.log.add(NOT_SENT, "$count from a wake-up: $REFUSED")
                    store.lastWakeResult = "Received $count SMS; Android " + (if (high) "did not let the app start" else "delayed the wake-up") + ", so they are sent in the background."
                    sendKept()
                }
                return
            }
            // Could not be read (e.g. a new key the website does not know yet), or already here: ask over the internet.
            store.lastWakeResult = if (count == 0) "Received SMS this phone already had. Asking the school…" else "Received SMS that could not be read. Collecting them over the internet…"
        } else {
            store.lastWakeResult = "Received. Connecting to the school…"
        }
        store.lastWakeAt = receivedAt
        // Android lets a high-priority wake-up start sending at once. When it was lowered
        // (the phone saves battery hard) and Android refuses, the urgent check-in sends instead.
        // Tried even when Google lowered the priority (allowed when battery use is "No restrictions").
        if (!start()) {
            if (type == "sms_wake") store.lastWakeResult = "Received, but Android delayed it to save battery. Allow the app to run in the background (Keep sending with the screen off)."
            checkIn()
        }
    }

    /** How many SMS were kept; 0 when this phone had them all already, -1 when they could not be opened. */
    private fun keep(n: String?, c: String?): Int {
        val key = store.pushKey
        val opened = if (key == null) null else PushCrypto.read(key, n, c, now() / 1000)
        val kept = (opened as? PushCrypto.Read.Sms)?.let { pushed.keep(it.jobs) }
        if (kept != null) return kept
        store.log.add(
            NOT_SENT,
            "from a wake-up: " + when (opened) {
                is PushCrypto.Read.TooLate -> tooLate(opened.exp, now())
                PushCrypto.Read.WrongKey -> WRONG_KEY
                else -> NO_KEY
            },
        )
        return -1
    }
}
