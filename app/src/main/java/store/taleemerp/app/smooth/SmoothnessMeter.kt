package store.taleemerp.app.smooth

import android.app.Activity
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.Window
import androidx.annotation.RequiresApi
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow

/** One picture the app drew: when it was due to begin, how long it took and how long it might take. Nanoseconds. */
class Frame(val start: Long, val took: Long, val allowed: Long)

/** A tap: when the finger left the screen and when the app got to know. Nanoseconds, same clock as [Frame.start]. */
class Tap(val at: Long, val handled: Long)

/**
 * Measures how smooth the app is on this phone while somebody uses it: Profile, five taps on the
 * version number. It counts pictures and taps, never what is on the screen, and sends nothing.
 *
 * It listens to what Android itself reports for every picture (FrameMetrics), so it costs next to
 * nothing and is not there at all while it is off.
 */
class SmoothnessMeter {
    sealed interface State {
        data object Off : State
        data object On : State
        /** [result] is null when too little was drawn to say anything. */
        data class Done(val result: Smoothness?) : State
    }

    val state = MutableStateFlow<State>(State.Off)

    private var window: Window? = null
    private var listener: Any? = null
    private var thread: HandlerThread? = null
    private val frames = ArrayList<Frame>()
    private val taps = ArrayList<Tap>()
    private var hz = 60f
    private var began = 0L

    private var still = 24f
    private var downAt = 0L
    private var downX = 0f
    private var downY = 0f

    fun start(activity: Activity) {
        if (!SUPPORTED || state.value == State.On) return
        synchronized(frames) { frames.clear(); taps.clear() }
        @Suppress("DEPRECATION")
        hz = activity.windowManager.defaultDisplay.refreshRate
        still = ViewConfiguration.get(activity).scaledTouchSlop.toFloat()
        began = System.nanoTime()
        listen(activity.window)
        state.value = State.On
    }

    @RequiresApi(26)
    private fun listenTo(w: Window, handler: Handler) {
        val even = (1_000_000_000L / hz).toLong()
        val l = Window.OnFrameMetricsAvailableListener { _, m, _ ->
            // The first picture of a window builds everything; Android does not count it either.
            if (m.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
            val allowed = if (Build.VERSION.SDK_INT >= 31) m.getMetric(FrameMetrics.DEADLINE).takeIf { it > 0 } ?: even else even
            val frame = Frame(m.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP), m.getMetric(FrameMetrics.TOTAL_DURATION), allowed)
            synchronized(frames) { if (frames.size < MOST) frames += frame }
        }
        w.addOnFrameMetricsAvailableListener(l, handler)
        listener = l
    }

    private fun listen(w: Window) {
        if (Build.VERSION.SDK_INT < 26) return
        val t = HandlerThread("smoothness").apply { start() }
        thread = t
        window = w
        listenTo(w, Handler(t.looper))
    }

    /** Every touch of the activity passes here; while the check is off nothing happens. */
    fun touched(e: MotionEvent) {
        if (state.value != State.On) return
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downAt = e.eventTime; downX = e.x; downY = e.y }
            MotionEvent.ACTION_UP -> if (e.eventTime - downAt < ViewConfiguration.getLongPressTimeout() && abs(e.x - downX) < still && abs(e.y - downY) < still) {
                val tap = Tap(e.eventTime * 1_000_000L, System.nanoTime())
                synchronized(frames) { if (taps.size < MOST) taps += tap }
            }
        }
    }

    fun finish() {
        if (state.value != State.On) return
        val seconds = ((System.nanoTime() - began) / 1_000_000_000L).toInt()
        release()
        state.value = State.Done(synchronized(frames) { smoothness(frames.toList(), taps.toList(), hz.toInt(), seconds) })
    }

    fun close() { if (state.value is State.Done) state.value = State.Off }

    /** The window goes away (the text size of the phone was changed, for example): the check ends. */
    fun windowGone() {
        if (state.value != State.On) return
        release()
        state.value = State.Off
    }

    private fun release() {
        if (Build.VERSION.SDK_INT >= 26) (listener as? Window.OnFrameMetricsAvailableListener)?.let { l -> runCatching { window?.removeOnFrameMetricsAvailableListener(l) } }
        listener = null
        window = null
        thread?.quitSafely()
        thread = null
    }

    companion object {
        /** Android tells when a picture was due only since version 8. */
        val SUPPORTED = Build.VERSION.SDK_INT >= 26
        private const val MOST = 60_000
    }
}

/** What was measured. Times in milliseconds. */
data class Smoothness(
    val frames: Int,
    /** Of 100 pictures, how many came in time. */
    val inTime: Double,
    val usual: Double,
    val slow: Double,
    val slowest: Double,
    /** Pictures that took longer than 0.7 seconds. */
    val frozen: Int,
    val taps: Int,
    val tapsInTime: Int,
    val slowestTap: Double,
    val hz: Int,
    val seconds: Int,
) {
    val smooth get() = inTime >= 95.0
    val neverFrozen get() = frozen == 0
    val quick get() = tapsInTime == taps
}

/** The numbers of a check. A tap counts from the finger leaving the screen to the first picture after it; one that changed nothing on the screen is left out. */
fun smoothness(frames: List<Frame>, taps: List<Tap>, hz: Int, seconds: Int): Smoothness? {
    if (frames.size < 30) return null
    val byTime = frames.sortedBy { it.start }
    val took = frames.map { it.took / 1e6 }.sorted()
    fun part(p: Double) = took[((took.size - 1) * p).toInt()]
    val seen = taps.mapNotNull { t ->
        val i = byTime.binarySearchBy(t.handled) { it.start }.let { if (it < 0) -it - 1 else it }
        byTime.getOrNull(i)?.takeIf { it.start - t.handled < 1_000_000_000L }?.let { (it.start + it.took - t.at) / 1e6 }
    }
    return Smoothness(
        frames.size, frames.count { it.took <= it.allowed } * 100.0 / frames.size, part(0.5), part(0.95), took.last(), frames.count { it.took > 700_000_000L },
        seen.size, seen.count { it <= 100.0 }, seen.maxOrNull() ?: 0.0, hz, seconds,
    )
}
