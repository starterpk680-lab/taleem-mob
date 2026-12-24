package store.taleemerp.app.ui.intro

import android.app.Activity
import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.core.view.WindowCompat
import store.taleemerp.app.R
import store.taleemerp.core.designsystem.Inter
import store.taleemerp.core.designsystem.Motion
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.WhiteStatusIcons
import kotlin.math.ceil

/** With animations turned off on the phone the app opens without the opening picture. */
fun movesAllowed(context: Context): Boolean = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f

/**
 * The opening: the name rises letter by letter, and outlined school words slide out behind it. The
 * app is built and loads underneath meanwhile. A tap ends it.
 */
@Composable
fun Intro(onDone: () -> Unit) {
    var clock by remember { mutableFloatStateOf(0f) }
    val done by rememberUpdatedState(onDone)
    WhiteStatusIcons()
    WhitePhoneButtons()
    LaunchedEffect(Unit) {
        // The first pictures also build the page underneath: until then the app's sign stands still.
        var last = 0L
        repeat(3) { last = withFrameNanos { it } }
        val start = last
        while (clock < Motion.INTRO) withFrameNanos {
            // After a hitch it goes on from where it was instead of jumping.
            clock += ((it - last) / 1_000_000f).coerceAtMost(40f)
            last = it
            // A slow phone does not wait for the end of it.
            if (clock < Motion.INTRO_LEAVE && (it - start) / 1_000_000f > Motion.INTRO_AT_MOST) clock = Motion.INTRO_LEAVE
        }
        done()
    }
    Box(
        Modifier.fillMaxSize().semantics { contentDescription = "TaleemERP is opening" }
            .pointerInput(Unit) { detectTapGestures(onPress = { if (clock < Motion.INTRO_LEAVE) clock = Motion.INTRO_LEAVE }) },
    ) { IntroPicture { clock } }
}

/** The opening at [clock] milliseconds. The clock is read only while drawing, so nothing is built again on the way. */
@Composable
fun IntroPicture(clock: () -> Float) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - part(clock(), Motion.INTRO_LEAVE, Motion.INTRO - Motion.INTRO_LEAVE) }) {
        val scene = remember(maxWidth, maxHeight, density) { Scene(measurer, density, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat()) }
        Box(Modifier.fillMaxSize().drawBehind { with(scene) { draw(clock()) } })
        // The sign of Android's own start picture, at the same place and size, makes room for the name.
        Box(
            Modifier.align(Alignment.Center).graphicsLayer {
                val p = part(clock(), 0f, 220f)
                alpha = 1f - p
                scaleX = 1f - 0.35f * p
                scaleY = scaleX
            }.requiredSize(160.dp).clip(CircleShape).background(colorResource(R.color.brand_primary)),
            contentAlignment = Alignment.Center,
        ) { Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(240.dp)) }
    }
}

/** 0 to 1 between [from] and [from] + [length], arriving softly. */
private fun part(clock: Float, from: Float, length: Float) = Motion.Ease.transform(((clock - from) / length).coerceIn(0f, 1f))

private const val NAME = "TaleemERP"
private val WORDS = listOf("ATTENDANCE", "FEES", "RESULTS", "HOMEWORK", "TIMETABLE", "NOTICES")

/** Everything that is measured once: the letters of the name, and the rows behind it. */
private class Scene(measurer: TextMeasurer, private val density: Density, private val width: Float, private val height: Float) {
    private class Row(val text: TextLayoutResult, val side: Int, val place: Int, val y: Float)

    private val background = Brush.linearGradient(listOf(Tk.HeroStart, Tk.HeroEnd), Offset(width * 0.3f, 0f), Offset(width * 0.7f, height))
    private val line = with(density) { Stroke(1.2.dp.toPx()) }

    // The name takes the same share of every phone's width, whatever its text setting is.
    private val nameStyle = with(density) {
        val base = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, letterSpacing = (-0.035).em, fontSize = 40.dp.toSp())
        val wide = measurer.measure(NAME, base, softWrap = false, maxLines = 1).size.width
        base.copy(fontSize = (40.dp.toPx() * (minOf(width * 0.78f, 420.dp.toPx()) / wide)).toSp())
    }
    private val name = measurer.measure(NAME, nameStyle, softWrap = false, maxLines = 1)
    private val letters = NAME.map { measurer.measure(it.toString(), nameStyle, softWrap = false, maxLines = 1) }
    private val left = (width - name.size.width) / 2
    private val top = (height - name.size.height) / 2

    private val travel = with(density) { 260.dp.toPx() }
    private val trail = 16f

    private val rows: List<Row> = with(density) {
        val size = 54.dp.toPx()
        val style = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, letterSpacing = (-0.02).em, fontSize = size.toSp(), textGeometricTransform = TextGeometricTransform(skewX = -0.18f))
        val step = size * 1.24f
        val first = name.size.height * 0.5f + size * 0.62f
        val each = ceil((height / 2 - first) / step + 0.5f).toInt().coerceAtLeast(1)
        (0 until each).flatMap { n ->
            listOf(-1, 1).map { side ->
                // The rows next to the name carry it on; the others say what the app is for.
                val words = if (n == 0) listOf(NAME.uppercase()) else (0 until 3).map { WORDS[(n * 2 + (if (side > 0) 3 else 0) + it) % WORDS.size] }
                val once = words.joinToString("  ", postfix = "  ")
                val text = once.repeat(ceil((width + travel * 2) / (once.length * size * 0.5f)).toInt() + 1)
                Row(measurer.measure(text, style, softWrap = false, maxLines = 1), side, n, first + n * step)
            }
        }
    }

    /** How far the rows have slid: quick at first, then a calm drift. */
    private fun slid(clock: Float) = travel * (0.82f * part(clock, 180f, 1150f) + 0.18f * (clock / Motion.INTRO))

    fun DrawScope.draw(clock: Float) {
        drawRect(Tk.HeroStart)
        drawRect(background, alpha = part(clock, 0f, 500f))

        rows.forEach { r ->
            val p = part(clock, 230f + r.place * 70f, 520f)
            if (p <= 0f) return@forEach
            val green = r.place % 2 == 0
            val strength = p * (if (green) 0.62f else 0.24f) * (1f - 0.09f * r.place).coerceAtLeast(0.35f)
            // They come out from behind the name.
            val y = height / 2 + r.side * r.y * (0.45f + 0.55f * p) - r.text.size.height / 2
            val way = if ((r.place + (if (r.side > 0) 1 else 0)) % 2 == 0) 1 else -1
            // Two echoes a moment behind: long while the row is quick, gone when it is calm.
            val now = slid(clock)
            for (echo in 2 downTo 0) {
                val there = slid(clock - echo * trail)
                if (echo > 0 && now - there < line.width) continue // too close to be seen
                val x = -travel * 1.2f + way * there - r.place * size.width * 0.13f
                drawText(r.text, if (green) Tk.HeroGreen else Color.White, Offset(x, y), alpha = strength * (if (echo == 0) 1f else 0.34f / echo), drawStyle = line)
            }
        }

        val leave = part(clock, Motion.INTRO_LEAVE, Motion.INTRO - Motion.INTRO_LEAVE)
        scale(1f + 0.02f * part(clock, 600f, 1100f) + 0.08f * leave) {
            clipRect(0f, top, width, top + name.size.height) {
                letters.forEachIndexed { i, letter ->
                    val p = part(clock, 120f + i * 38f, 520f)
                    if (p <= 0f) return@forEachIndexed
                    val color = when {
                        i < 6 -> Color.White
                        // One letter arrives in gold and joins the others.
                        i == 6 -> lerp(Tk.FillGold, Tk.HeroGreen, part(clock, 760f, 420f))
                        else -> Tk.HeroGreen
                    }
                    drawText(letter, color, Offset(left + name.getHorizontalPosition(i, true), top + (1f - p) * name.size.height))
                }
            }
        }
    }
}

/** The phone's own buttons are white as long as the dark opening is there. */
@Composable
private fun WhitePhoneButtons() {
    val view = LocalView.current
    val window = (LocalContext.current as? Activity)?.window ?: return
    DisposableEffect(window) {
        val bars = WindowCompat.getInsetsController(window, view)
        val before = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightNavigationBars = false
        onDispose { bars.isAppearanceLightNavigationBars = before }
    }
}
