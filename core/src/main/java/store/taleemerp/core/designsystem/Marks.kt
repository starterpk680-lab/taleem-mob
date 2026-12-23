package store.taleemerp.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One choice on a [MarkTrack]: what the server calls it, the letters on it, its name for the screen reader, its colour. */
@Immutable
class Mark(val key: String, val letters: String, val name: String, val kind: MarkKind)

/** Width of a [MarkTrack] that does not fill its row: every letter is a full touch target. */
fun markTrackWidth(marks: Int): Dp = Dimens.Touch * marks

/**
 * The attendance of one person: grey letters on a track, and a coloured thumb that slides to the
 * chosen one. While nothing is chosen there is no thumb. [fill]: as wide as its row, for many marks
 * or whole words.
 *
 * A class has 40 of these, so the track and the thumb are drawn, not built.
 */
@Composable
fun MarkTrack(marks: List<Mark>, chosen: String?, who: String, onChoose: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, fill: Boolean = false) {
    val haptics = rememberHaptics()
    val c = LocalTaleemColors.current
    val at = marks.indexOfFirst { it.key == chosen }
    val place = remember { Animatable(at.toFloat()) }
    LaunchedEffect(at) {
        // It slides between marks; the first mark of a person is simply there.
        if (at < 0 || place.targetValue < 0f) place.snapTo(at.toFloat()) else place.animateTo(at.toFloat(), Motion.bouncy())
    }
    val (solid, onSolid) = (marks.getOrNull(at)?.kind ?: MarkKind.Good).solid()
    val thumb by animateColorAsState(solid, Motion.quick(), label = "mark")
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.labelMedium.titleScaled(1.3f)
    Row(
        modifier.then(if (fill) Modifier.fillMaxWidth() else Modifier.width(markTrackWidth(marks.size))).height(Dimens.Touch).selectableGroup().drawBehind {
            drawRoundRect(c.selectorTrack, cornerRadius = CornerRadius(size.height / 2))
            if (at < 0) return@drawBehind
            val cell = size.width / marks.size
            val edge = 3.dp.toPx()
            val x = if (place.targetValue < 0f) at.toFloat() else place.value
            val high = size.height - 2 * edge
            drawRoundRect(thumb, Offset((cell * x + edge).coerceIn(0f, size.width - cell + edge), edge), Size(cell - 2 * edge, high), CornerRadius(high / 2))
        },
    ) {
        marks.forEachIndexed { i, m ->
            val on = i == at
            Box(
                Modifier.weight(1f).height(Dimens.Touch).clip(CircleShape)
                    .clickable(enabled = enabled, role = Role.RadioButton) { haptics.tick(); onChoose(m.key) }
                    .semantics { selected = on; contentDescription = "$who: ${m.name}" }.padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) { Text(m.letters, Modifier.wholeWords(), color = if (on) onSolid else quiet, style = style.copy(fontWeight = FontWeight.Bold), maxLines = 1) }
        }
    }
}
