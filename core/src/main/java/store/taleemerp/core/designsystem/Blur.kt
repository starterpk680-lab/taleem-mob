package store.taleemerp.core.designsystem

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/*
 * The frosted bars: what lies under the top bar and the tab bar shows through, blurred. Only those
 * two; never inside a list row. A phone that cannot blur cheaply gets the same bar, nearly solid.
 */

/**
 * Android can blur on the graphics chip from version 12 (31) on, but there the blurred picture is not
 * renewed when what lies under it scrolls (seen on an emulator), so it starts with 12L (32).
 *
 * It costs drawing time in every picture of a scrolling list. Phones with less than [ENOUGH_MEMORY]
 * are the ones with a weak graphics chip: they get the solid bar, and scroll as before.
 */
fun canBlur(sdk: Int, lowMemory: Boolean, memory: Long, hardwareDrawn: Boolean): Boolean = sdk >= 32 && !lowMemory && memory >= ENOUGH_MEMORY && hardwareDrawn

/** Phones sold with 6 GB report a little less. */
private const val ENOUGH_MEMORY = 5_300_000_000L

/** For tests: true or false instead of asking the phone. */
val LocalBlur = staticCompositionLocalOf<Boolean?> { null }

/** The content that shows through the frosted bars above it. Set it with [Modifier.under]. */
@Stable
class Backdrop internal constructor(internal val layer: GraphicsLayer?) {
    internal var place: LayoutCoordinates? = null
}

@Composable
fun rememberBackdrop(): Backdrop {
    val view = LocalView.current
    val context = LocalContext.current
    val blurs = LocalBlur.current ?: remember(view) {
        val phone = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memory = ActivityManager.MemoryInfo().also { phone?.getMemoryInfo(it) }.totalMem
        canBlur(Build.VERSION.SDK_INT, phone?.isLowRamDevice == true, memory, view.isHardwareAccelerated)
    }
    val layer = if (blurs) rememberGraphicsLayer() else null
    return remember(layer) { Backdrop(layer) }
}

/** This content lies under the bars that use [backdrop]. The bars must be beside it, not inside it. */
fun Modifier.under(backdrop: Backdrop): Modifier {
    val layer = backdrop.layer ?: return this
    return onGloballyPositioned { backdrop.place = it }.drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
    }
}

/**
 * A frosted bar over [backdrop] in the colour [tint]. [share] is how much of it is there (0 = nothing
 * is drawn, so a bar over a page that has not been scrolled costs nothing).
 *
 * What the bar shows depends on where it is, so it must be drawn again whenever it moves. A move by
 * layout is noticed here; a bar moved in a graphicsLayer must read that movement in [moves], or it
 * keeps showing the part of the page it was over on its way.
 */
@Composable
fun Modifier.frosted(backdrop: Backdrop, tint: Color, shape: Shape, solidity: Float = 0.78f, moves: () -> Unit = {}, share: () -> Float = { 1f }): Modifier {
    val source = backdrop.layer ?: return drawBehind {
        val s = share()
        if (s > 0f) drawOutline(shape.createOutline(size, layoutDirection, this), tint, alpha = SOLID * s)
    }
    val blurred = rememberGraphicsLayer()
    val here = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val path = remember { Path() }
    val place = remember { mutableStateOf(Offset.Zero) } // over the content; only a reason to draw again
    return onGloballyPositioned { at ->
        here[0] = at
        backdrop.place?.takeIf { it.isAttached }?.let { place.value = it.localPositionOf(at, Offset.Zero) }
    }.drawBehind {
        val s = share()
        if (s <= 0f) return@drawBehind
        place.value
        moves()
        val from = backdrop.place?.takeIf { it.isAttached }
        val at = here[0]?.takeIf { it.isAttached }
        val radius = 20.dp.toPx()
        // A little more than the bar, so the blur has something to work with at the edges.
        val edge = ceil(radius * 1.5f)
        val offset = if (from != null && at != null) from.localPositionOf(at, Offset.Zero) else Offset.Zero
        // Never past the end of the content: there the blur would mix in nothing and become see-through.
        val left = (offset.x - edge).coerceAtLeast(0f)
        val top = (offset.y - edge).coerceAtLeast(0f)
        val right = (offset.x + size.width + edge).coerceAtMost(from?.size?.width?.toFloat() ?: Float.MAX_VALUE)
        val bottom = (offset.y + size.height + edge).coerceAtMost(from?.size?.height?.toFloat() ?: Float.MAX_VALUE)
        if (right <= left || bottom <= top) return@drawBehind
        blurred.renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
        blurred.alpha = s
        blurred.record(size = IntSize(ceil(right - left).toInt(), ceil(bottom - top).toInt())) {
            translate(-left, -top) { drawLayer(source) }
        }
        path.rewind()
        path.addOutline(shape.createOutline(size, layoutDirection, this))
        clipPath(path) {
            // First the plain colour: where the blur is thin (at the edge of the screen) no sharp text shows.
            drawRect(tint, alpha = s)
            translate(left - offset.x, top - offset.y) { drawLayer(blurred) }
            drawRect(tint, alpha = solidity * s)
        }
    }
}

private const val SOLID = 0.96f
