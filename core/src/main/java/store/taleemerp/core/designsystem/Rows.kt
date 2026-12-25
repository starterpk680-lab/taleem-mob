package store.taleemerp.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** Width of the picture or icon at the start of a row, and where the line between rows begins. */
private val Picture = 46.dp
private val AfterPicture = 16.dp + Picture + 12.dp

/** The line between two rows of a grouped card. It starts after the picture. */
@Composable
fun ListDivider(picture: Boolean = true) = RowDivider(Modifier.padding(start = if (picture) AfterPicture else 16.dp))

/**
 * One row of a grouped card (`TCard(padding = 0)` or `cardRows`): a picture or icon, a title, a
 * small line, and a status ([Pill]) or button ([SmallAction]) at the end.
 *
 * With large text, or a long status, the end moves under the title: a name is never squeezed until
 * its words break.
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    text: String? = null,
    picture: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    under: (@Composable () -> Unit)? = null,
    end: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = Dimens.Row).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (picture != null) Box(Modifier.width(Picture), contentAlignment = Alignment.Center) { picture() }
        TitleAndEnd(
            Modifier.weight(1f),
            {
                // Large text: a word (or an amount) that is wider than the row gets smaller instead of breaking.
                val large = LocalDensity.current.fontScale > 1.3f
                val whole = if (large) Modifier.wholeWords() else Modifier
                Column {
                    SchoolText(title, whole, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (!text.isNullOrBlank()) SchoolText(text, whole, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = if (large) 8 else 3, overflow = TextOverflow.Ellipsis)
                    under?.invoke()
                }
            },
            end,
        )
    }
}

/**
 * Title and end beside each other while the title keeps at least half the room, else below each other.
 * With large text only while the title needs no second line for it.
 */
@Composable
private fun TitleAndEnd(modifier: Modifier, title: @Composable () -> Unit, end: (@Composable () -> Unit)?) = Layout(
    { Box(Modifier.layoutId("title")) { title() }; if (end != null) Box(Modifier.layoutId("end")) { end() } },
    modifier,
) { parts, constraints ->
    val gap = 12.dp.roundToPx()
    val width = constraints.maxWidth
    val loose = Constraints(maxWidth = width)
    val e = parts.firstOrNull { it.layoutId == "end" }?.measure(loose)
    val t = parts.first { it.layoutId == "title" }
    if (e == null || e.width == 0) {
        val p = t.measure(loose)
        return@Layout layout(width, p.height) { p.placeRelative(0, 0) }
    }
    val left = width - e.width - gap
    // An arrow takes no room worth a line of its own.
    val beside = e.width <= 24.dp.roundToPx() || left >= t.maxIntrinsicWidth(Constraints.Infinity) || (fontScale <= 1.3f && left >= width / 2 && left >= t.minIntrinsicWidth(Constraints.Infinity))
    val p = t.measure(if (beside) Constraints(maxWidth = left) else loose)
    if (beside) {
        val h = maxOf(p.height, e.height)
        layout(width, h) { p.placeRelative(0, (h - p.height) / 2); e.placeRelative(width - e.width, (h - e.height) / 2) }
    } else {
        val under = 4.dp.roundToPx()
        layout(width, p.height + under + e.height) { p.placeRelative(0, 0); e.placeRelative(0, p.height + under) }
    }
}

/** Which side the lines at the end of a row stand on. With large text they stand below the title, so on its side. */
@Composable
fun rowEnd(): Alignment.Horizontal = if (LocalDensity.current.fontScale > 1.3f) Alignment.Start else Alignment.End

/** The time and a mark under it at the end of a row; with large text, where the end stands below the title, beside each other. */
@Composable
fun TimeAndMark(time: @Composable () -> Unit, mark: (@Composable () -> Unit)?) {
    if (LocalDensity.current.fontScale > 1.3f) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { time(); mark?.invoke() }
    else Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) { time(); mark?.invoke() }
}

/** A real action at the end of a row ("Take", "Check"): a small solid dark button. 36 dp to see, 44 dp to touch. */
@Composable
fun SmallAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val press = remember { MutableInteractionSource() }
    Box(
        modifier.pressable(press, enabled).clickable(press, null, enabled, role = Role.Button, onClick = onClick).defaultMinSize(minWidth = 44.dp, minHeight = 44.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.clip(RoundedCornerShape(13.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.4f)).padding(horizontal = 15.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) { Text(text, color = MaterialTheme.colorScheme.surface, style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), maxLines = 1) }
    }
}

/* ------------------------------------------------------------ Swipe */

/** What a swiped row offers. The opened screen must offer the same: not everybody finds a swipe. */
@Immutable
class SwipeAction(val label: String, val icon: ImageVector, val color: Color, val onClick: () -> Unit)

/**
 * The one row of a list that is swiped open ([key]), and how far rows are moved. Only a row that was
 * touched has a place here, so the other thousand cost nothing.
 */
@Stable
class SwipedRow {
    var key by mutableStateOf<Any?>(null)
    internal val places = mutableStateMapOf<Any, Animatable<Float, AnimationVector1D>>()
    internal fun place(row: Any) = places.getOrPut(row) { Animatable(0f) }
}

@Composable
fun rememberSwipedRow(): SwipedRow = remember { SwipedRow() }

/**
 * A row that shows [actions] when it is dragged to the left. Only one row of a list is open at a
 * time ([swiped]); a tap on the open row closes it. The screen reader offers the same actions in its menu.
 */
@Composable
fun SwipeRow(key: Any, actions: List<SwipeAction>, swiped: SwipedRow, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (actions.isEmpty()) { Box(modifier) { content() }; return }
    val scope = rememberCoroutineScope()
    val open = with(LocalDensity.current) { -(ActionWidth * actions.size).toPx() }
    val isOpen = swiped.key == key
    val x = swiped.places[key]
    if (isOpen || x != null) LaunchedEffect(isOpen, open) {
        swiped.place(key).animateTo(if (isOpen) open else 0f, Motion.sheet())
        if (!isOpen) swiped.places.remove(key)
    }
    fun act(a: SwipeAction) { swiped.key = null; a.onClick() }

    Box(
        modifier.semantics { customActions = actions.map { a -> CustomAccessibilityAction(a.label) { act(a); true } } }.draggable(
            rememberDraggableState { by -> scope.launch { swiped.place(key).let { it.snapTo((it.value + by).coerceIn(open * 1.15f, 0f)) } } },
            Orientation.Horizontal,
            onDragStopped = { speed ->
                val at = swiped.place(key)
                val goesOpen = if (speed < -600f) true else if (speed > 600f) false else at.value < open / 2
                if (goesOpen) swiped.key = key else if (swiped.key == key) swiped.key = null
                // The same state as before the drag: nothing else would move it back.
                if (goesOpen == isOpen) { at.animateTo(if (goesOpen) open else 0f, Motion.sheet(), speed); if (!goesOpen) swiped.places.remove(key) }
            },
        ),
    ) {
        if (x != null) Row(Modifier.matchParentSize(), horizontalArrangement = Arrangement.End) {
            actions.forEach { a ->
                Column(
                    Modifier.width(ActionWidth).fillMaxHeight().background(a.color).clickable(role = Role.Button) { act(a) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                ) {
                    Icon(a.icon, null, Modifier.size(22.dp), tint = Color.White)
                    TextScaleAtMost(1.3f) { Text(a.label, Modifier.padding(horizontal = 4.dp).wholeWords(), color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), textAlign = TextAlign.Center, maxLines = 1) }
                }
            }
        }
        Box(if (x != null) Modifier.graphicsLayer { translationX = x.value }.background(MaterialTheme.colorScheme.surface) else Modifier) {
            content()
            if (isOpen) Box(Modifier.matchParentSize().clickable(remember { MutableInteractionSource() }, null) { swiped.key = null })
        }
    }
}

private val ActionWidth = 74.dp

/** The colours of the two usual actions: first green, then dark blue-grey. */
object SwipeColors {
    val First = Tk.Green
    val Second = Color(0xFF2C3B54)
    val Danger = Tk.MarkRed
}

/** Padding for a card made of [ListRow]s: the rows bring their own. */
val RowsPadding = PaddingValues(0.dp)
