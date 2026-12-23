package store.taleemerp.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Every timing in the app (docs/DESIGN.md, "Motion"). No screen has timings of its own; MotionTest
 * looks for them in the code. A little faster than the prototype: staff see these many times a day.
 *
 * Rules: only position, scale, rotation and alpha move, inside graphicsLayer. Every movement can be
 * interrupted. With animations turned off on the phone, Android makes all of these take no time.
 */
object Motion {
    val Ease = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

    /** Open a screen. */
    fun <T> push() = tween<T>(360, easing = Ease)
    /** Go back. */
    fun <T> pop() = tween<T>(320, easing = Ease)
    /** Change tab. */
    fun <T> tab() = tween<T>(200, easing = Ease)
    /** Colour, fade, press. */
    fun <T> quick() = tween<T>(180, easing = Ease)
    /** A sheet that rises from the bottom. */
    fun <T> sheet() = spring<T>(dampingRatio = 0.9f, stiffness = 380f)
    /** Thumbs, toggles, ticks. */
    fun <T> bouncy() = spring<T>(dampingRatio = 0.7f, stiffness = 420f)
    /** Money counting up, a bar filling: once, on the first opening. */
    fun <T> count() = tween<T>(700, easing = Ease)
    /** The tick of a received payment being drawn. */
    fun <T> draw() = tween<T>(400, easing = Ease)

    /** How far the screen underneath moves away, and how dark it gets, while another slides over it. */
    const val UNDER = 0.28f
    const val DIM = 0.2f
    /** Size of a page while it arrives as a tab, of a pressed button, and of the page behind a sheet. */
    const val TAB_SCALE = 0.97f
    const val PRESS_SCALE = 0.97f
    const val BEHIND_SHEET = 0.92f

    internal const val RISE_PARTS = 8
    internal const val RISE_STEP = 30f
    internal const val RISE_TIME = 360f
    internal val RiseBy = 16.dp
}

/* ------------------------------------------------------------ First opening of a screen */

/**
 * The first opening of a screen: its first 8 parts rise 16 dp and fade in, 30 ms apart, and money
 * totals count up. Only the first time a screen is opened: never while scrolling, never on going
 * back, never on a refresh. One clock for the whole screen, read while drawing, so nothing is
 * built again on the way.
 */
@Stable
class Entrance(
    /** False for a screen that was opened before. */
    val plays: Boolean,
    private val onPlayed: () -> Unit = {},
) {
    /** Milliseconds since the first content was on the screen. */
    private var clock by mutableFloatStateOf(if (plays) 0f else LENGTH)
    private val places = HashMap<Any, Int>()

    private var waiting = plays
    private var wanted by mutableStateOf(false)

    /** The place of a part in the row of rising parts; from the 8th on they come together. -1 = it is simply there (late). */
    fun place(part: Any): Int {
        if (!waiting) return -1
        wanted = true
        return places.getOrPut(part) { places.size.coerceAtMost(Motion.RISE_PARTS - 1) }
    }

    /** True while the first content is being built: a total that appears now counts up. */
    fun counts(): Boolean = waiting.also { if (it) wanted = true }

    /** All children of a [RisingColumn]: each has its own place. */
    internal fun wholeColumn() { if (waiting) wanted = true }

    /** Runs the clock when the first part is on the screen (until then the screen may still be loading). */
    suspend fun play() {
        if (!waiting) return
        val slower = currentCoroutineContext()[MotionDurationScale]?.scaleFactor?.takeIf { it > 0f } ?: 1f
        snapshotFlow { wanted }.first { it }
        // By this frame all parts of the first content have taken their places. They are already on
        // their way in it, so the page is not empty for longer than the one frame before.
        val start = withFrameNanos { clock = FRAME; it }
        waiting = false
        onPlayed()
        while (clock < LENGTH) withFrameNanos { clock = FRAME + (it - start) / 1_000_000f / slower }
    }

    /** Applies the state of the part at [place] to its layer. */
    internal fun GraphicsLayerScope.rise(place: Int) {
        val p = Motion.Ease.transform(((clock - place * Motion.RISE_STEP) / Motion.RISE_TIME).coerceIn(0f, 1f))
        if (p >= 1f) return
        compositingStrategy = CompositingStrategy.ModulateAlpha // no picture in between: cheap
        alpha = (p * FADE_FIRST).coerceAtMost(1f)
        translationY = (1f - p) * Motion.RiseBy.toPx()
    }

    /**
     * A card gets its shadow when all parts are solid: under a card that is still half transparent
     * the shadow would shine through.
     */
    val shadows: Boolean by derivedStateOf { clock >= SOLID }

    private companion object {
        const val FRAME = 16f
        /** A part is solid well before it has arrived. */
        const val FADE_FIRST = 1.6f
        const val SOLID = (Motion.RISE_PARTS - 1) * Motion.RISE_STEP + Motion.RISE_TIME * 0.3f
        const val LENGTH = (Motion.RISE_PARTS - 1) * Motion.RISE_STEP + Motion.RISE_TIME
    }
}

/** The first opening of the screen this is part of; null = nothing rises or counts here. */
val LocalEntrance = staticCompositionLocalOf<Entrance?> { null }

/** Lets this part of a screen rise when the screen opens for the first time. Parts with the same [name] rise together. */
@Composable
fun Modifier.rises(name: Any): Modifier {
    val entrance = LocalEntrance.current ?: return this
    if (!entrance.plays) return this
    val place = remember(entrance) { entrance.place(name) }
    return if (place < 0) this else graphicsLayer { with(entrance) { rise(place) } }
}

/** Children below each other like in a Column, each rising on its own when the screen opens for the first time. */
@Composable
fun RisingColumn(gap: Dp, content: @Composable () -> Unit) {
    val entrance = LocalEntrance.current?.takeIf { it.plays }
    remember(entrance) { entrance?.wholeColumn() }
    androidx.compose.ui.layout.Layout(content, Modifier.fillMaxWidth()) { children, constraints ->
        val space = gap.roundToPx()
        val parts = children.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val height = parts.sumOf { it.height } + space * (parts.size - 1).coerceAtLeast(0)
        layout(constraints.maxWidth, height) {
            var y = 0
            parts.forEachIndexed { i, p ->
                if (entrance != null) p.placeWithLayer(0, y) { with(entrance) { rise(i.coerceAtMost(Motion.RISE_PARTS - 1)) } } else p.place(0, y)
                y += p.height + space
            }
        }
    }
}

/**
 * What a tapped card shows more of. It is there at once and fades in; the card's height does not
 * move. A card that was open already comes on the screen without any movement.
 */
@Composable
fun OpenedPart(open: Boolean, gap: Dp = 6.dp, content: @Composable ColumnScope.() -> Unit) {
    val fade = remember { Animatable(if (open) 1f else 0f) }
    LaunchedEffect(open) { if (open) fade.animateTo(1f, Motion.quick()) else fade.snapTo(0f) }
    if (open) Column(Modifier.graphicsLayer { alpha = fade.value }, verticalArrangement = Arrangement.spacedBy(gap), content = content)
}

/**
 * 0 to 1 again and again: the soft pulse of the current lesson, the only movement without an end. It
 * exists only while the lesson is on the screen. With animations turned off on the phone it stands still.
 */
@Composable
internal fun rememberPulse(): State<Float> = rememberInfiniteTransition(label = "pulse").animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearOutSlowInEasing)), label = "pulse")

/* ------------------------------------------------------------ Press */

/**
 * What a pressed row looks like: only its background changes, at once, and it fades back when the
 * finger lifts. The whole app uses it instead of Android's ripple; buttons become a little smaller
 * instead ([pressable]).
 */
internal data class PressTint(private val color: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressTintNode(interactionSource, color)
}

private class PressTintNode(private val source: InteractionSource, private val color: Color) : Modifier.Node(), DrawModifierNode {
    private val strength = Animatable(0f)

    override fun onAttach() {
        coroutineScope.launch {
            val held = mutableSetOf<Interaction>()
            var move: Job? = null
            source.interactions.collect { i ->
                when (i) {
                    is PressInteraction.Press, is HoverInteraction.Enter, is FocusInteraction.Focus -> held += i
                    is PressInteraction.Release -> held -= i.press
                    is PressInteraction.Cancel -> held -= i.press
                    is HoverInteraction.Exit -> held -= i.enter
                    is FocusInteraction.Unfocus -> held -= i.focus
                }
                move?.cancel()
                move = launch { if (held.isNotEmpty()) strength.snapTo(1f) else strength.animateTo(0f, Motion.quick()) }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        if (strength.value > 0f) drawRect(color, alpha = strength.value)
        drawContent()
    }
}
