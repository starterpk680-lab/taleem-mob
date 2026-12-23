package store.taleemerp.core.designsystem

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val SlideHeight = 64.dp

/** How far the thumb must come before it counts. Less than this was not meant. */
private const val FAR_ENOUGH = 0.9f

/**
 * Slide to the end to do something that must not happen by accident: receiving money. One slide asks
 * [onConfirm] once. The control is locked from that moment until the answer is there ([sending] turns
 * false); then it slides back, unless the page has moved on. A tap only shows what to do.
 *
 * With TalkBack on, sliding is hard, so it is an ordinary button with the words [button].
 */
@Composable
fun SlideToConfirm(text: String, onConfirm: () -> Unit, sending: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, button: String = text, reader: Boolean = rememberScreenReader()) {
    if (reader) {
        PrimaryButton(button, onConfirm, modifier.fillMaxWidth(), loading = sending, enabled = enabled && !sending)
        return
    }
    val c = LocalTaleemColors.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val place = remember { Animatable(0f) } // 0 = at the start, 1 = at the end
    var locked by remember { mutableStateOf(false) }
    var travel by remember { mutableFloatStateOf(1f) }
    val sendingNow by rememberUpdatedState(sending)
    val confirm by rememberUpdatedState(onConfirm)

    fun go() {
        if (locked || sendingNow || !enabled) return
        locked = true
        haptics.tick()
        confirm()
        scope.launch {
            place.animateTo(1f, Motion.quick())
            repeat(6) { withFrameNanos { } } // the page needs a moment to say that it is sending
            if (!sendingNow) { place.animateTo(0f, Motion.sheet()); locked = false } // nothing was sent: something is still missing
        }
    }
    LaunchedEffect(sending) {
        if (sending) { locked = true; place.animateTo(1f, Motion.quick()) }
        else if (locked) { place.animateTo(0f, Motion.sheet()); locked = false }
    }

    val can = enabled && !sending && !locked
    Box(
        modifier.fillMaxWidth().height(SlideHeight)
            .onSizeChanged { travel = (it.width - it.height).coerceAtLeast(1).toFloat() }
            .graphicsLayer { alpha = if (enabled || sending) 1f else 0.5f }
            .clip(CircleShape).background(c.soft)
            .drawBehind { drawRoundRect(c.button, size = Size(size.height + travel * place.value, size.height), cornerRadius = CornerRadius(size.height / 2)) }
            .systemGestureExclusion() // sliding must not become the phone's "back"
            .pointerInput(can) { if (can) detectTapGestures { scope.launch { place.animateTo(0.14f, Motion.quick()); place.animateTo(0f, Motion.bouncy()) } } }
            .draggable(
                rememberDraggableState { by -> scope.launch { if (!locked) place.snapTo((place.value + by / travel).coerceIn(0f, 1f)) } },
                Orientation.Horizontal, enabled = can,
                onDragStopped = { if (place.value >= FAR_ENOUGH) go() else if (!locked) place.animateTo(0f, Motion.sheet()) },
            )
            .clearAndSetSemantics {
                contentDescription = text
                role = Role.Button
                if (sending) stateDescription = "Sending"
                if (can) onClick(button) { go(); true } else disabled()
            },
    ) {
        TextScaleAtMost(1.3f) {
            MoneyText(
                text, Modifier.align(Alignment.Center).padding(start = 72.dp, end = 20.dp).graphicsLayer { alpha = (1f - place.value * 1.8f).coerceAtLeast(0f) },
                style = MaterialTheme.typography.labelLarge, color = c.link,
            )
            if (sending) Text("Sending…", Modifier.align(Alignment.Center).graphicsLayer { alpha = place.value }, style = MaterialTheme.typography.labelLarge, color = c.onButton)
        }
        Box(
            Modifier.graphicsLayer { translationX = travel * place.value }.padding(5.dp).size(SlideHeight - 10.dp).clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            if (sending) CircularProgressIndicator(Modifier.size(24.dp), color = Tk.Green, strokeWidth = 2.5.dp)
            else Icon(TkIcons.Forward, null, Modifier.size(26.dp), tint = Tk.Green)
        }
    }
}

/** True while TalkBack, or another reader that takes over what a touch does, is on. */
@Composable
fun rememberScreenReader(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager }
    var on by remember(manager) { mutableStateOf(manager?.isTouchExplorationEnabled == true) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { on = it }
        manager?.addTouchExplorationStateChangeListener(listener)
        onDispose { manager?.removeTouchExplorationStateChangeListener(listener) }
    }
    return on
}
