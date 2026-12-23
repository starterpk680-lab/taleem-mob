package store.taleemerp.core.designsystem

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat

/**
 * A light touch the hand can feel: [tick] for selectors, toggles and attendance marks, [success] when
 * a payment has arrived. Nothing happens when touch vibration is turned off in the phone's settings.
 */
class Haptics internal constructor(private val view: View) {
    fun tick() { ViewCompat.performHapticFeedback(view, HapticFeedbackConstantsCompat.SEGMENT_TICK) }
    fun success() { ViewCompat.performHapticFeedback(view, HapticFeedbackConstantsCompat.CONFIRM) }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}

/** [onChange] of a switch or check box, with a light tick. */
@Composable
fun ticking(onChange: (Boolean) -> Unit): (Boolean) -> Unit {
    val haptics = rememberHaptics()
    return { haptics.tick(); onChange(it) }
}
