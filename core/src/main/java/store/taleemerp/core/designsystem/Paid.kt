package store.taleemerp.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.hypot
import kotlinx.coroutines.launch

/** The green of a received payment, the same in light and dark. */
private val PaidGreen = listOf(Color(0xFF0B7A5C), Color(0xFF0D4A44))

/**
 * The money has arrived. The page turns green from the place where the thumb of the slide control
 * stands, a white circle comes up, the tick is drawn and one soft ring spreads. Once; when the page
 * is shown again it simply stands there. The buttons work from the first moment.
 */
@Composable
fun PaidPage(title: String, amount: String, text: String, modifier: Modifier = Modifier, buttons: @Composable ColumnScope.() -> Unit) {
    val haptics = rememberHaptics()
    var shown by rememberSaveable { mutableStateOf(false) }
    val page = remember { Animatable(if (shown) 1f else 0f) }
    val circle = remember { Animatable(if (shown) 1f else 0f) }
    val tick = remember { Animatable(if (shown) 1f else 0f) }
    val ring = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (shown) return@LaunchedEffect
        shown = true
        page.animateTo(1f, Motion.push())
        haptics.success()
        launch { circle.animateTo(1f, Motion.bouncy()) }
        launch { ring.animateTo(1f, Motion.count()) }
        tick.animateTo(1f, Motion.draw())
    }
    if (LocalUnderStatusBar.current) WhiteStatusIcons()
    val bottom = LocalPageBottom.current
    Column(
        modifier.fillMaxSize().pointerInput(Unit) { } // the form under it is finished
            .drawBehind {
                val green = Brush.linearGradient(PaidGreen, Offset.Zero, Offset(size.width * 0.3f, size.height))
                if (page.value >= 1f) { drawRect(green); return@drawBehind }
                val from = Offset(size.width - 48.dp.toPx(), size.height - bottom.toPx() - 46.dp.toPx())
                drawCircle(green, hypot(from.x, from.y) * page.value, from)
            }
            .windowInsetsPadding(WindowInsets.safeDrawing).windowInsetsPadding(WindowInsets(bottom = bottom))
            .graphicsLayer { alpha = ((page.value - 0.5f) * 2f).coerceIn(0f, 1f) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            DrawnTick(circle::value, tick::value, ring::value)
            Spacer(Modifier.height(24.dp))
            Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp), color = Color.White, textAlign = TextAlign.Center)
                MoneyText(amount, Modifier.padding(vertical = 2.dp), style = MaterialTheme.typography.headlineLarge.copy(fontSize = 44.sp, lineHeight = 52.sp).titleScaled(1.3f), color = Color.White)
                Text(text, style = MaterialTheme.typography.bodyLarge, color = Color.White, textAlign = TextAlign.Center)
            }
        }
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = buttons)
    }
}

@Composable
private fun DrawnTick(circle: () -> Float, tick: () -> Float, ring: () -> Float) {
    Box(Modifier.size(112.dp)) {
        Box(Modifier.matchParentSize().graphicsLayer {
            val r = ring()
            alpha = if (r > 0f) 0.35f * (1f - r) else 0f
            scaleX = 1f + 0.9f * r
            scaleY = 1f + 0.9f * r
        }.clip(CircleShape).background(Color.White))
        val path = remember { Path() }
        val part = remember { Path() }
        val measure = remember { PathMeasure() }
        Canvas(Modifier.matchParentSize().graphicsLayer { val s = circle(); scaleX = s; scaleY = s }.clip(CircleShape).background(Color.White)) {
            if (tick() <= 0f) return@Canvas
            path.rewind()
            path.moveTo(size.width * 0.32f, size.height * 0.52f)
            path.lineTo(size.width * 0.45f, size.height * 0.65f)
            path.lineTo(size.width * 0.69f, size.height * 0.37f)
            measure.setPath(path, false)
            part.rewind()
            measure.getSegment(0f, measure.length * tick(), part, true)
            drawPath(part, PaidGreen[0], style = Stroke(8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
