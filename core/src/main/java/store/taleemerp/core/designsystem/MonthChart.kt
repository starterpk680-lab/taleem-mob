package store.taleemerp.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.roundToInt
import store.taleemerp.core.util.Formats

/** What came in during one month ("2026-12"). */
@Immutable
data class MonthAmount(val month: String, val amount: Double)

/**
 * Money per month as one line, starting at zero, so its height tells the truth. The last month is
 * chosen; a tap or a finger moving sideways shows another month's amount. [title]: "Fees received".
 */
@Composable
fun MonthChart(months: List<MonthAmount>, title: String, modifier: Modifier = Modifier) {
    var chosen by remember(months.size) { mutableIntStateOf(months.lastIndex) }
    val m = months[chosen.coerceIn(months.indices)]
    val haptics = rememberHaptics()
    val c = LocalTaleemColors.current
    val card = MaterialTheme.colorScheme.surface
    val dot = animateFloatAsState(chosen.toFloat(), Motion.bouncy(), label = "month")
    val entrance = LocalEntrance.current
    val drawn = remember { Animatable(if (entrance?.counts() == true) 0f else 1f) }
    LaunchedEffect(Unit) { if (drawn.value < 1f) drawn.animateTo(1f, Motion.count()) }
    fun choose(x: Float, width: Float, edge: Float) {
        val i = ((x - edge) / (width - 2 * edge) * (months.size - 1)).roundToInt().coerceIn(months.indices)
        if (i != chosen) { chosen = i; haptics.tick() }
    }
    val pick by rememberUpdatedState(::choose)
    TCard(modifier, spacing = 0.dp) {
        Text("$title in ${Formats.month(m.month).substringBefore(' ')}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MoneyText(Formats.money(m.amount), style = MaterialTheme.typography.headlineSmall)
        Spacer(
            Modifier.padding(top = 10.dp).fillMaxWidth().height(112.dp)
                .semantics { contentDescription = "$title by month. " + months.joinToString(", ") { "${Formats.month(it.month)}: ${Formats.plain(Formats.money(it.amount))}" } }
                .pointerInput(Unit) { detectTapGestures { pick(it.x, size.width.toFloat(), 10.dp.toPx()) } }
                .pointerInput(Unit) { detectHorizontalDragGestures { change, _ -> change.consume(); pick(change.position.x, size.width.toFloat(), 10.dp.toPx()) } }
                .drawWithCache {
                    val edge = 10.dp.toPx()
                    val most = months.maxOf { it.amount }.takeIf { it > 0 } ?: 1.0
                    val points = months.mapIndexed { i, x ->
                        Offset(edge + (size.width - 2 * edge) * i / (months.size - 1).coerceAtLeast(1), edge + (size.height - 2 * edge) * (1f - (x.amount / most).toFloat()))
                    }
                    val line = Path().apply {
                        moveTo(points[0].x, points[0].y)
                        points.zipWithNext { a, b -> val half = (a.x + b.x) / 2; cubicTo(half, a.y, half, b.y, b.x, b.y) }
                    }
                    val area = Path().apply { addPath(line); lineTo(points.last().x, size.height); lineTo(points[0].x, size.height); close() }
                    val fill = Brush.verticalGradient(listOf(c.good.copy(alpha = 0.32f), c.good.copy(alpha = 0f)))
                    val stroke = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round)
                    onDrawBehind {
                        clipRect(right = size.width * drawn.value) {
                            drawPath(area, fill)
                            drawPath(line, c.good, style = stroke)
                        }
                        if (drawn.value < 1f) return@onDrawBehind
                        val at = dot.value.coerceIn(0f, points.lastIndex.toFloat())
                        val i = floor(at).toInt().coerceAtMost(points.lastIndex)
                        val next = points[(i + 1).coerceAtMost(points.lastIndex)]
                        val p = points[i] + (next - points[i]) * (at - i)
                        drawCircle(card, 9.dp.toPx(), p)
                        drawCircle(c.good, 6.dp.toPx(), p)
                    }
                },
        )
        TextScaleAtMost(1.3f) {
            Row(Modifier.padding(top = 6.dp).fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.SpaceBetween) {
                months.forEachIndexed { i, x ->
                    Text(Formats.month(x.month).take(3), style = MaterialTheme.typography.labelSmall, color = if (i == chosen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
