package store.taleemerp.app

import android.app.Activity
import android.os.PowerManager

/** One way the screen can run: its size in pixels and how many times a second it is drawn. */
internal data class ScreenMode(val id: Int, val width: Int, val height: Int, val hz: Float)

/** The fastest mode at the resolution in use now, so the picture never changes size. */
internal fun fastestMode(now: ScreenMode, all: List<ScreenMode>): ScreenMode =
    all.filter { it.width == now.width && it.height == now.height }.maxByOrNull { it.hz } ?: now

/**
 * Asks for the screen's highest refresh rate (90 or 120 Hz where the phone has it), so scrolling is
 * smoother. In battery saver the request is taken back. It is only a request: the phone may refuse it.
 */
fun Activity.preferHighRefreshRate() {
    @Suppress("DEPRECATION") val display = windowManager.defaultDisplay
    val wanted = if (getSystemService(PowerManager::class.java)?.isPowerSaveMode == true) 0 else {
        fun mode(m: android.view.Display.Mode) = ScreenMode(m.modeId, m.physicalWidth, m.physicalHeight, m.refreshRate)
        fastestMode(mode(display.mode), display.supportedModes.map(::mode)).id
    }
    if (window.attributes.preferredDisplayModeId != wanted) {
        window.attributes = window.attributes.apply { preferredDisplayModeId = wanted }
    }
}
