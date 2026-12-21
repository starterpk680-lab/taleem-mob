package store.taleemerp.gateway

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The sending loop's pauses (30 s between checks, up to 60 s after a bad connection, 2 minutes
 * after "no signal"). A wake-up that arrives meanwhile, often carrying SMS, calls [kick] and the
 * current pause ends at once, so those SMS go out within a second instead of after the pause.
 * A kick while not pausing is kept (one), so the next pause returns straight away.
 */
class LoopPause {
    private val kick = Channel<Unit>(Channel.CONFLATED)

    fun kick() {
        kick.trySend(Unit)
    }

    /** Pauses for [ms]; returns true when a kick ended it early. */
    suspend fun nap(ms: Long): Boolean = withTimeoutOrNull(ms) { kick.receive() } != null

    /** Runs [wait] (e.g. waiting for internet) for at most as long as no kick arrives; returns true when kicked. */
    suspend fun napWhile(wait: suspend () -> Unit): Boolean = coroutineScope {
        var kicked = false
        val waiter = launch { wait() }
        val listener = launch {
            kick.receive()
            kicked = true
            waiter.cancel()
        }
        waiter.join()
        listener.cancel()
        kicked
    }
}
