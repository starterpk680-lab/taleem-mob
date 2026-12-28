package store.taleemerp.app.net

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/** [Back]: the internet has just returned; it becomes [Good] by itself. */
enum class NetState { Good, Slow, Offline, Back }

/**
 * Whether the app can really reach the internet, for the bar at the top ([NetBar]).
 *
 * The phone's own word is not enough: a Wi-Fi without internet and mobile data without a package look
 * connected. So a failed request is checked with one tiny question to the website ([probe]), and "the
 * internet is back" is only said when that question was answered. Slow means that a screen has waited
 * [Times.slow] for its answer. Nothing is asked while all is well, or while the app is not on the screen.
 */
class NetHealth(private val scope: CoroutineScope, private val times: Times = Times(), private val probe: suspend () -> Boolean) {
    /** In milliseconds. [settle]: a phone changing from Wi-Fi to mobile data is without both for a moment. [soon]: the first tries after that. */
    class Times(val settle: Long = 1_500, val soon: Long = 2_000, val again: Long = 8_000, val slow: Long = 5_000, val quick: Long = 2_500, val calm: Long = 10_000, val back: Long = 2_800)

    private val _state = MutableStateFlow(NetState.Good)
    val state: StateFlow<NetState> = _state.asStateFlow()

    private var connected = true
    private var watched = false
    private var checking: Job? = null
    private var calming: Job? = null
    private var waiting = 0

    /** The app is on the screen (or no longer). */
    @Synchronized
    fun watch(on: Boolean) {
        watched = on
        if (!on) { checking?.cancel(); checking = null } else if (_state.value == NetState.Offline || !connected) check(0)
    }

    /** What the phone says: it has a network, or none. */
    @Synchronized
    fun phone(on: Boolean) {
        if (on == connected) return
        connected = on
        if (watched) check(if (on) 0 else times.settle)
    }

    /** A request found nobody. */
    @Synchronized
    private fun failed() {
        if (watched && _state.value != NetState.Offline && checking?.isActive != true) check(0)
    }

    @Synchronized
    private fun answered(ms: Long) {
        when (_state.value) {
            NetState.Offline -> good()
            NetState.Slow -> if (ms <= times.quick) _state.value = NetState.Good
            else -> Unit
        }
    }

    private fun check(after: Long) {
        checking?.cancel()
        checking = scope.launch {
            delay(after)
            var tries = 0
            while (isActive) {
                if (hasNetwork() && probe()) { good(); return@launch }
                lost(coroutineContext[Job])
                if (!isActive) return@launch
                // Without a network there is nothing to ask: phone() starts this again.
                if (!hasNetwork()) return@launch
                delay(if (++tries <= 3) times.soon else times.again)
            }
        }
    }

    @Synchronized private fun hasNetwork() = connected

    /** Not when a page came through while [by] was still asking: that is newer. */
    @Synchronized private fun lost(by: Job?) { if (by?.isActive == false) return; calming?.cancel(); _state.value = NetState.Offline }

    @Synchronized
    private fun good() {
        if (_state.value != NetState.Offline) return
        checking?.cancel()
        _state.value = NetState.Back
        calm(times.back) { it == NetState.Back }
    }

    private fun calm(after: Long, whenIs: (NetState) -> Boolean) {
        calming?.cancel()
        calming = scope.launch { delay(after); settle(whenIs) }
    }

    @Synchronized private fun settle(whenIs: (NetState) -> Boolean) {
        if (whenIs(_state.value)) { if (_state.value == NetState.Slow && waiting > 0) calm(times.calm, whenIs) else _state.value = NetState.Good }
    }

    @Synchronized private fun slow() {
        waiting++
        if (watched && _state.value == NetState.Good) { _state.value = NetState.Slow; calm(times.calm) { it == NetState.Slow } }
    }

    @Synchronized private fun waitedFor() { waiting-- }

    /** Watches the app's own requests. */
    fun interceptor() = Interceptor { chain ->
        val start = System.nanoTime()
        // Only what a screen waits for: a PDF or a photo may take its time.
        var late = false
        val clock = if (screen(chain.request())) scope.launch { delay(times.slow); late = true; slow() } else null
        try {
            val r: Response = chain.proceed(chain.request())
            if (r.networkResponse != null) answered(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start))
            r
        } catch (e: IOException) {
            if (!chain.call().isCanceled()) failed()
            throw e
        } finally {
            clock?.cancel()
            if (late) waitedFor()
        }
    }

    companion object {
        internal fun screen(r: Request): Boolean = r.method == "GET" && r.url.encodedPath.let { p -> p.startsWith("/api/v1/") && "pdf" !in p && "/files/" !in p && "/photo" !in p }

        /** One tiny question that needs no sign-in. Any answer will do: it came through the internet. */
        fun asks(address: () -> String): suspend () -> Boolean {
            val http by lazy { OkHttpClient.Builder().callTimeout(6, TimeUnit.SECONDS).followRedirects(false).build() }
            return {
                withContext(Dispatchers.IO) {
                    runCatching { http.newCall(Request.Builder().url(address().trimEnd('/') + "/api/v1/app/latest?app=main").build()).execute().use { true } }.getOrDefault(false)
                }
            }
        }
    }
}
