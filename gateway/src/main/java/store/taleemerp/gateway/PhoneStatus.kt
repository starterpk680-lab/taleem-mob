package store.taleemerp.gateway

/** The one big status on the screen. "Ready" only when the last wake-up was answered; the website knows that. */
enum class PhoneStatus {
    Stopped, SchoolPaused, Blocked, Attention, Slow, Ready, Unconfirmed, NotRunning, Connected;

    companion object {
        fun of(
            stopped: Boolean = false, schoolPaused: Boolean = false, blocked: Boolean = false, problem: String? = null,
            slow: Boolean = false, saver: Boolean = false, running: Boolean = false, wakeOk: Boolean? = null,
        ): PhoneStatus = when {
            stopped -> Stopped
            schoolPaused -> SchoolPaused
            blocked -> Blocked
            problem != null -> Attention
            slow && (saver || running) -> Slow
            running -> Connected
            saver -> if (wakeOk == true) Ready else Unconfirmed
            else -> NotRunning
        }

        /** During setup: a phone on the charger most likely stays in the office, where "Always on" is the most reliable. */
        fun recommendAlwaysOn(charging: Boolean, alwaysOn: Boolean, asked: Boolean): Boolean = charging && !alwaysOn && !asked
    }
}
