package store.taleemerp.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class BarTab(val key: String, val label: String, val icon: ImageVector, val badge: Int = 0)

/** Height of the floating bar with the space under it, above the phone's own buttons. A page leaves this free at its end. */
val FloatingBarSpace = 66.dp + 12.dp

/**
 * The tab bar as a capsule that floats over the page, 16 dp from the sides and above the phone's own
 * buttons; what is under it shows through, blurred ([backdrop], see [frosted]). The highlight slides to
 * the chosen tab. [onPlus] adds the round green + beside it, which turns into a cross while [plusOpen].
 * [away]: 0 = in its place, 1 = gone below the edge of the screen.
 */
@Composable
fun FloatingTabBar(
    tabs: List<BarTab>,
    selected: String,
    onSelect: (String) -> Unit,
    backdrop: Backdrop,
    modifier: Modifier = Modifier,
    plusOpen: Boolean = false,
    onPlus: (() -> Unit)? = null,
    away: () -> Float = { 0f },
) {
    Row(
        modifier.graphicsLayer { translationY = away() * size.height }.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(start = Dimens.Side, end = Dimens.Side, bottom = 12.dp).widthIn(max = 460.dp).fillMaxWidth().height(66.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Capsule(tabs, selected, onSelect, backdrop, away, Modifier.weight(1f))
        if (onPlus != null) PlusButton(plusOpen, onPlus)
    }
}

@Composable
private fun Capsule(tabs: List<BarTab>, selected: String, onSelect: (String) -> Unit, backdrop: Backdrop, away: () -> Float, modifier: Modifier) {
    val c = LocalTaleemColors.current
    val shape = RoundedCornerShape(33.dp)
    val shade = if (c.dark) Color.Black else Tk.Ink.copy(alpha = 0.6f)
    BoxWithConstraints(
        modifier.fillMaxHeight()
            .shadow(14.dp, shape, clip = false, ambientColor = shade, spotColor = shade)
            .frosted(backdrop, MaterialTheme.colorScheme.surface, shape, solidity = 0.70f, moves = { away() })
            .border(0.8.dp, Color.White.copy(alpha = if (c.dark) 0.13f else 0.55f), shape)
            .clip(shape).padding(5.dp),
    ) {
        val w = maxWidth / tabs.size.coerceAtLeast(1)
        val index = tabs.indexOfFirst { it.key == selected }
        val x = animateDpAsState(w * index.coerceAtLeast(0), Motion.bouncy(), label = "tabHighlight")
        if (index >= 0) Box(Modifier.width(w).fillMaxHeight().graphicsLayer { translationX = x.value.toPx() }.clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)))
        val size = labelSize(tabs, w)
        Row(Modifier.fillMaxSize()) { tabs.forEach { t -> Tab(t, t.key == selected, size, Modifier.weight(1f)) { onSelect(t.key) } } }
    }
}

/** One size for all labels: 11.5 sp, at most 1.3 times as large with large phone text, smaller when the longest does not fit. */
@Composable
private fun labelSize(tabs: List<BarTab>, width: androidx.compose.ui.unit.Dp): Float {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val scale = density.fontScale.coerceAtLeast(0.85f)
    val most = 11.5f * minOf(scale, 1.3f) / scale
    val least = (8.5f / scale).coerceAtMost(most)
    return remember(tabs.map { it.label }, width, most) {
        val room = with(density) { (width - 4.dp).toPx() }
        var size = most
        while (size > least && tabs.any { measurer.measure(it.label, TabLabel.copy(fontSize = size.sp, fontWeight = FontWeight.Bold), maxLines = 1).size.width > room }) size -= 0.25f
        size
    }
}

@Composable
private fun Tab(t: BarTab, on: Boolean, size: Float, modifier: Modifier, onClick: () -> Unit) {
    val color by animateColorAsState(if (on) LocalTaleemColors.current.link else MaterialTheme.colorScheme.onSurfaceVariant, Motion.quick(), label = "tabColor")
    val haptics = rememberHaptics()
    Column(
        modifier.fillMaxHeight()
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Tab) { if (!on) haptics.tick(); onClick() }
            .semantics { this.selected = on; contentDescription = t.label + if (t.badge > 0) ", ${t.badge} new" else "" },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box {
            Icon(t.icon, null, Modifier.size(24.dp), tint = color)
            if (t.badge > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp).size(9.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface).padding(1.5.dp).clip(CircleShape).background(Tk.Problem))
        }
        Text(t.label, Modifier.padding(top = 2.dp), color = color, style = TabLabel.copy(fontSize = size.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold), textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PlusButton(open: Boolean, onClick: () -> Unit) {
    val c = LocalTaleemColors.current
    val press = remember { MutableInteractionSource() }
    val turn = animateFloatAsState(if (open) 135f else 0f, Motion.bouncy(), label = "plus")
    Box(
        Modifier.pressable(press).size(66.dp).shadow(12.dp, CircleShape, clip = false, ambientColor = c.button, spotColor = c.button).clip(CircleShape).background(c.button)
            .clickable(press, null, role = Role.Button, onClick = onClick).semantics { contentDescription = if (open) "Close" else "Quick actions" },
        contentAlignment = Alignment.Center,
    ) { Icon(TkIcons.Plus, null, Modifier.size(30.dp).graphicsLayer { rotationZ = turn.value }, tint = c.onButton) }
}
