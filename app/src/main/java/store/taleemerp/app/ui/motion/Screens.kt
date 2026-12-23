package store.taleemerp.app.ui.motion

import store.taleemerp.core.designsystem.LocalPageBottom
import store.taleemerp.core.designsystem.LocalGoBack
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.Stable
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import store.taleemerp.core.designsystem.Entrance
import store.taleemerp.core.designsystem.LocalEntrance
import store.taleemerp.core.designsystem.Motion

/*
 * How screens follow each other (docs/DESIGN.md, "Motion"). Everything here moves in graphicsLayer
 * and can be interrupted: a new tap, or a finger that goes back, takes over from where things are.
 */

/** True while the screen this is part of still slides in. A long list waits for the end of it. */
val LocalScreenArriving = staticCompositionLocalOf<State<Boolean>> { mutableStateOf(false) }

/** Counts the screens that lie over the tabs, so the floating tab bar knows when to leave. */
@Stable
class ScreensOnTop { internal var count by mutableIntStateOf(0); val any: Boolean get() = count > 0 }

val LocalScreensOnTop = staticCompositionLocalOf<ScreensOnTop?> { null }

/** True under a screen that lies on top: Back belongs to the one on top. */
val LocalCovered = compositionLocalOf { false }

/** Screens opened since the app started, so parts rise and totals count up only the first time. */
class OpenedScreens(names: List<String> = emptyList()) {
    internal val names = mutableStateListOf<String>().apply { addAll(names) }

    companion object {
        val Saver = listSaver<OpenedScreens, String>({ it.names.toList() }, { OpenedScreens(it) })
    }
}

val LocalOpenedScreens = staticCompositionLocalOf<OpenedScreens?> { null }

@Composable
fun rememberOpenedScreens(): OpenedScreens = rememberSaveable(saver = OpenedScreens.Saver) { OpenedScreens() }

/** The screen called [name]: the first time it is opened, its parts rise into place. */
@Composable
fun FirstOpening(name: String, content: @Composable () -> Unit) {
    val opened = LocalOpenedScreens.current
    val still = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor == 0f // animations are turned off on the phone
    val entrance = remember(name, opened) { Entrance(plays = opened != null && !still && name !in opened.names) { opened?.names?.add(name) } }
    LaunchedEffect(entrance) { entrance.play() }
    CompositionLocalProvider(LocalEntrance provides entrance, content = content)
}

/**
 * [value] for a screen that is opening. What the phone had already is shown at once. What arrives
 * while the screen still slides in waits for the end of the slide: building a long list then would
 * make it stutter.
 */
@Composable
fun <T> afterArriving(value: T?): T? {
    val arriving = LocalScreenArriving.current
    val waits = remember { booleanArrayOf(value == null) }
    if (value == null) return null
    if (waits[0] && arriving.value) return null
    waits[0] = false
    return value
}

/** The bottom tabs: the new page fades in and grows a little. Each tab keeps its scroll position. */
@Composable
fun TabPages(tab: String, modifier: Modifier = Modifier, content: @Composable (String) -> Unit) {
    val kept = rememberSaveableStateHolder()
    AnimatedContent(
        targetState = tab,
        modifier = modifier,
        transitionSpec = { (fadeIn(Motion.tab()) + scaleIn(Motion.tab(), initialScale = Motion.TAB_SCALE)).togetherWith(fadeOut(Motion.tab())).using(null) },
        label = "tab",
    ) { t -> kept.SaveableStateProvider(t) { content(t) } }
}

/**
 * [over] slides over [under] from the right while [item] is there; on going back it slides out
 * again. The screen under it moves a little to the left and gets darker. Android's back gesture
 * moves the screen with the finger.
 *
 * [over] gets the last [item] while it slides out, so nothing on it disappears early. Its title shows
 * the way back ([LocalGoBack]), and the tab bar leaves while it is open.
 * [underKey]: when it changes together with closing (another tab was tapped), [over] fades out
 * instead: that is not "back". [keepUnder] leaves the screen under it built (the whole app under a
 * website page); otherwise it is built again on the way back, with its scroll position.
 */
@Composable
fun <T : Any> OpenOver(
    item: T?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    name: String? = null,
    underKey: Any? = null,
    keepUnder: Boolean = false,
    under: @Composable () -> Unit,
    over: @Composable (T) -> Unit,
) {
    val open = item != null
    val slide = remember { Animatable(if (open) 1f else 0f) } // 0 = only the screen under it, 1 = only the one on top
    val fade = remember { Animatable(1f) }
    val last = remember { Last(item, underKey) }
    if (item != null) { last.item = item; last.underKey = underKey }
    val fades = !open && last.underKey != underKey

    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val openNow by rememberUpdatedState(open)
    val goBack by rememberUpdatedState(onBack)
    LaunchedEffect(open) {
        if (last.wasOpen != open) focus.clearFocus() // the keyboard goes with the screen it belonged to
        last.wasOpen = open
        when {
            open -> { fade.snapTo(1f); slide.animateTo(1f, Motion.push()) }
            fades -> { fade.animateTo(0f, Motion.tab()); slide.snapTo(0f); fade.snapTo(1f) }
            else -> slide.animateTo(0f, Motion.pop())
        }
    }
    val coveredItself = LocalCovered.current
    PredictiveBackHandler(enabled = open && !coveredItself) { finger ->
        try {
            finger.collect { slide.snapTo(1f - it.progress) }
            goBack()
            // Still open (it had something of its own to undo): back to its place.
            scope.launch { withFrameNanos { }; withFrameNanos { }; if (openNow) slide.animateTo(1f, Motion.quick()) }
        } catch (e: CancellationException) {
            scope.launch { slide.animateTo(1f, Motion.quick()) }
            throw e
        }
    }

    val onTop = LocalScreensOnTop.current
    if (open && onTop != null) DisposableEffect(onTop) { onTop.count++; onDispose { onTop.count-- } }
    val back = remember { { goBack() } }

    val covered by remember { derivedStateOf { slide.value >= 1f } }
    val away by remember { derivedStateOf { slide.value <= 0f } }
    val arriving = remember { derivedStateOf { slide.value < 1f } }
    val kept = rememberSaveableStateHolder()
    val side = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val page = MaterialTheme.colorScheme.background

    Box(modifier) {
        if (keepUnder || !open || !covered) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        if (fades) return@graphicsLayer
                        translationX = -side * size.width * Motion.UNDER * slide.value
                        if (slide.value >= 1f) alpha = 0f // not drawn at all when nothing of it can be seen
                    }
                    .then(if (open && covered) Modifier.clearAndSetSemantics { } else Modifier),
            ) {
                CompositionLocalProvider(LocalCovered provides (coveredItself || open)) { kept.SaveableStateProvider("under") { under() } }
                if (!fades) Box(Modifier.matchParentSize().graphicsLayer { alpha = Motion.DIM * slide.value }.background(Color.Black))
            }
        }
        val shown = last.item
        if (shown != null && (open || !away)) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { if (fades) alpha = fade.value else translationX = side * size.width * (1f - slide.value) }
                    .background(page)
                    .pointerInput(Unit) { }, // a tap on an empty place must not reach the screen under it
            ) {
                // The tab bar is gone here, so the screen ends above the phone's own buttons.
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))) {
                    CompositionLocalProvider(LocalScreenArriving provides arriving, LocalGoBack provides back, LocalPageBottom provides 0.dp) {
                        if (name != null) FirstOpening(name) { over(shown) } else over(shown)
                    }
                }
            }
        }
    }
}

private class Last<T>(var item: T?, var underKey: Any?) { var wasOpen = item != null }
