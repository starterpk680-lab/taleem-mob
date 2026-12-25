package store.taleemerp.gateway

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** Where this phone's Firebase address comes from (Firebase itself; a stand-in in tests). */
interface PushAddress {
    suspend fun current(): String?
    suspend fun forget()
}

/**
 * Keeps the Firebase address fresh. Google can replace or drop an address at any time; a phone
 * that keeps sending the old one to the website can then never be woken again.
 * Both functions return true when the address changed (the website must be told).
 */
class AddressKeeper(private val store: GatewayStore, private val address: PushAddress, private val now: () -> Long = System::currentTimeMillis) {
    private companion object {
        const val MINUTE = 60_000L
        const val DAY = 24 * 60 * MINUTE
        const val WAIT_MS = 20_000L
        val one = Mutex() // the service and the check-in may both ask
    }

    /** Asks Firebase for the current address: when there is none, once a day, or when [always]. */
    suspend fun refresh(always: Boolean = false): Boolean = one.withLock {
        val due = always || store.pushToken.isNullOrBlank() || now() - store.addressAt !in 0 until DAY
        if (!due) return@withLock false
        val before = store.pushToken
        val fresh = withTimeoutOrNull(WAIT_MS) { address.current() }?.takeIf { it.isNotBlank() } ?: return@withLock false
        store.addressAt = now()
        store.pushToken = fresh
        fresh != before
    }

    /** The website said Google no longer knows this address: delete it and get a new one. */
    suspend fun replace(): Boolean = one.withLock {
        // Not again at once: the website may still be answering about the old address.
        if (store.nextReplaceAt - now() in 1..60 * MINUTE) return@withLock false
        val dead = store.pushToken
        withTimeoutOrNull(WAIT_MS) { address.forget() }
        val fresh = withTimeoutOrNull(WAIT_MS) { address.current() }?.takeIf { it.isNotBlank() }
        val changed = fresh != null && fresh != dead
        store.nextReplaceAt = now() + (if (changed) 60 else 10) * MINUTE
        if (changed) {
            store.pushToken = fresh
            store.addressAt = now()
        }
        changed
    }
}
