package store.taleemerp.app.ui.motion

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import kotlinx.coroutines.launch
import store.taleemerp.core.designsystem.Motion
import store.taleemerp.core.designsystem.SheetShape

/** Open sheets, and how far each has risen (0 to 1): the page behind follows them, also under the finger. */
@Stable
class OpenSheets {
    private val risen = mutableStateListOf<() -> Float>()
    internal fun add(share: () -> Float) { risen += share }
    internal fun remove(share: () -> Float) { risen -= share }
    fun share(): Float = risen.maxOfOrNull { it() } ?: 0f
}

val LocalOpenSheets = staticCompositionLocalOf<OpenSheets?> { null }

/** The whole app: while a sheet is open the page behind it steps back, with round corners, and darkens. */
@Composable
fun PageBehindSheets(content: @Composable () -> Unit) {
    val sheets = remember { OpenSheets() }
    CompositionLocalProvider(LocalOpenSheets provides sheets) {
        Box(Modifier.fillMaxSize().drawBehind { if (sheets.share() > 0f) drawRect(BehindPage) }) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val s = sheets.share()
                    if (s <= 0f) return@graphicsLayer
                    val scale = 1f - (1f - Motion.BEHIND_SHEET) * s
                    scaleX = scale
                    scaleY = scale
                    translationY = 6.dp.toPx() * s
                    shape = RoundedCornerShape(28.dp * s)
                    clip = true
                }.background(MaterialTheme.colorScheme.background),
            ) {
                content()
                Box(Modifier.matchParentSize().graphicsLayer { alpha = 0.45f * sheets.share() }.background(Color.Black))
            }
        }
    }
}

private val BehindPage = Color(0xFF05090F)

/**
 * The library's sheet stops the app on Android 6 as soon as it opens, also with nothing of ours in
 * it (material3 1.3.2), and on Android 8 its first field takes the focus, so that the keyboard jumps
 * up over it. Phones before Android 9 get a plain one that looks, rises and closes the same.
 */
internal val LocalPlainSheets = staticCompositionLocalOf { Build.VERSION.SDK_INT < 28 }

/**
 * A sheet from the bottom, open while [item] is there. It rises with Motion.sheet and goes down again
 * when [item] becomes null; dragging it down, a tap beside it or Back ask [onClose]. While [locked]
 * (something is being sent) it cannot be closed. [content] keeps the last item while going down.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T : Any> AppSheet(
    item: T?,
    onClose: () -> Unit,
    locked: Boolean = false,
    color: Color = BottomSheetDefaults.ContainerColor,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    val open = item != null
    val last = remember { arrayOfNulls<Any>(1) }
    if (item != null) last[0] = item

    val rise = remember { Animatable(0f) }
    var round by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val lockedNow by rememberUpdatedState(locked)
    val openNow by rememberUpdatedState(open)
    val close by rememberUpdatedState(onClose)
    // Starts expanded: the way up is ours (rise), dragging and hiding are the library's.
    val state = remember(round) { SheetState(true, density, SheetValue.Expanded, { it != SheetValue.Hidden || !lockedNow }, false) }
    LaunchedEffect(open) {
        if (open) {
            rise.animateTo(1f, Motion.sheet())
        } else if (rise.value > 0f) {
            if (state.isVisible) rise.animateTo(0f, Motion.sheet()) else rise.snapTo(0f) // dragged away already
            round++
        }
    }
    val there by remember { derivedStateOf { rise.value > 0f } }
    if (!open && !there) return

    val sheets = LocalOpenSheets.current
    val app = LocalView.current.rootView
    var height by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    // A tall sheet ends under the clock and battery: they are white, and so is the sheet.
    val clock = WindowInsets.statusBars.getTop(density)
    if (sheets != null) DisposableEffect(sheets, state) {
        val share = { (rise.value * state.visiblePart(app.height - clock, height)).coerceIn(0f, 1f) }
        sheets.add(share)
        onDispose { sheets.remove(share) }
    }
    val rising = Modifier.graphicsLayer { translationY = (1f - rise.value).coerceAtLeast(0f) * size.height }.onSizeChanged { height = it.height }
    val inside: @Composable ColumnScope.() -> Unit = {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window ?: return@SideEffect
            // Going down: taps and Back already reach the page behind.
            if (open) window.clearFlags(LET_THROUGH) else window.addFlags(LET_THROUGH)
            // The top of the screen is dark behind the page, so the clock and battery are white.
            if (sheets != null) WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        }
        @Suppress("UNCHECKED_CAST")
        content(last[0] as T)
    }
    if (LocalPlainSheets.current) {
        val quick = with(density) { 600.dp.toPx() }
        val drag = Modifier.draggable(
            rememberDraggableState { by -> if (height > 0) scope.launch { rise.snapTo((rise.value - by / height).coerceIn(0f, 1f)) } },
            Orientation.Vertical,
            enabled = open && !locked,
            onDragStopped = { speed ->
                if (rise.value < 0.6f || speed > quick) close()
                withFrameNanos { }
                withFrameNanos { }
                if (openNow) rise.animateTo(1f, Motion.sheet())
            },
        )
        return PlainSheet(rising.then(drag), color, pageDarkens = sheets != null, onDismiss = { if (!lockedNow) close() }, inside)
    }
    ModalBottomSheet(
        onDismissRequest = {
            close()
            // Not closed after all: it comes up again instead of staying away while still open.
            scope.launch {
                withFrameNanos { }
                withFrameNanos { }
                if (openNow && !state.isVisible) { rise.snapTo(0f); round++; rise.animateTo(1f, Motion.sheet()) }
            }
        },
        modifier = Modifier.padding(top = with(density) { clock.toDp() }).then(rising),
        sheetState = state,
        containerColor = color,
        scrimColor = if (sheets != null) Color.Transparent else BottomSheetDefaults.ScrimColor, // else the page itself darkens
        content = inside,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlainSheet(rising: Modifier, color: Color, pageDarkens: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        // The page behind darkens and the sheet rises by our own hand.
        SideEffect {
            window ?: return@SideEffect
            window.setWindowAnimations(0)
            if (pageDarkens) window.setDimAmount(0f)
            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = color.luminance() > 0.5f
        }
        // Room for the keyboard only while a field in here is used: these phones still report the one that just closed.
        var typing by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxSize().statusBarsPadding().then(if (typing) Modifier.imePadding() else Modifier), contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { onDismiss() } })
            Surface(rising.widthIn(max = BottomSheetDefaults.SheetMaxWidth).fillMaxWidth(), shape = SheetShape, color = color) {
                Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                    // Before Android 9 a new window gives the focus to its first field: this takes it instead.
                    Box(Modifier.fillMaxWidth().focusTarget(), contentAlignment = Alignment.Center) { BottomSheetDefaults.DragHandle() }
                    Column(Modifier.fillMaxWidth().onFocusChanged { typing = it.hasFocus }) { content() }
                }
            }
        }
        // Before Android 8 the phone's own buttons are always white, so they stand on a dark strip, as on every page.
        if (Build.VERSION.SDK_INT < 26) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Spacer(Modifier.fillMaxWidth().windowInsetsBottomHeight(WindowInsets.navigationBars).background(Color(0x801B1B1B)))
        }
    }
}

private const val LET_THROUGH = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE

/** How much of the sheet is on the screen while it is dragged: 1 = all of it. */
@OptIn(ExperimentalMaterial3Api::class)
private fun SheetState.visiblePart(screen: Int, height: Int): Float {
    if (height == 0) return 1f
    val top = try { requireOffset() } catch (_: IllegalStateException) { return 1f } // not laid out yet
    return ((screen - top) / height).coerceIn(0f, 1f)
}
