package store.taleemerp.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import store.taleemerp.core.util.Formats

/** One line of a school day. [starts] and [ends] are clock times as the server sends them ("08:40"). */
@Immutable
data class Lesson(val starts: String?, val ends: String?, val title: String, val text: String? = null, val isBreak: Boolean = false, val onClick: (() -> Unit)? = null, val end: (@Composable () -> Unit)? = null)

/** The same day with a thin row where nothing is on the timetable for ten minutes or more. The school does not say why, so the row does not either. */
fun withFreeTime(lessons: List<Lesson>, name: String = "No class"): List<Lesson> = lessons.flatMapIndexed { i, l ->
    val before = lessons.getOrNull(i - 1)?.ends
    val from = Formats.minutesOf(before)
    val to = Formats.minutesOf(l.starts)
    if (from != null && to != null && to - from >= 10) listOf(Lesson(before, l.starts, name, isBreak = true), l) else listOf(l)
}

enum class LessonState { Done, Now, Later }

/** Where in the day each lesson is, from its clock times alone. Without readable times it is simply "later". */
fun lessonStates(lessons: List<Lesson>, now: Int): List<LessonState> = lessons.map { l ->
    val from = Formats.minutesOf(l.starts)
    val to = Formats.minutesOf(l.ends)
    when {
        to != null && now >= to -> LessonState.Done
        from != null && to != null && now >= from -> LessonState.Now
        else -> LessonState.Later
    }
}

/** How much of the lesson is over, 0 to 1. */
fun lessonProgress(l: Lesson, now: Int): Float {
    val from = Formats.minutesOf(l.starts) ?: return 0f
    val to = Formats.minutesOf(l.ends) ?: return 0f
    return if (to <= from) 0f else ((now - from).toFloat() / (to - from)).coerceIn(0f, 1f)
}

fun minutesLeft(l: Lesson, now: Int): Int = ((Formats.minutesOf(l.ends) ?: now) - now).coerceAtLeast(0)

private fun leftText(n: Int) = if (n == 1) "1 minute left" else "$n minutes left"

/** The time in minutes since midnight, new once a minute (not every second: nothing on the screen needs that). */
@Composable
fun rememberMinuteOfDay(): State<Int> = produceState(Formats.minutesNow()) {
    while (true) {
        delay(60_000 - System.currentTimeMillis() % 60_000 + 50)
        value = Formats.minutesNow()
    }
}

/**
 * A school day as a line: finished lessons with a tick, the current one as a dark green card with its
 * progress and minutes left, breaks as thin rows. Everything is worked out on the phone from the
 * lesson times, once a minute, so it is right without internet too.
 */
@Composable
fun Timeline(lessons: List<Lesson>, modifier: Modifier = Modifier, now: Int = rememberMinuteOfDay().value) {
    val states = lessonStates(lessons, now)
    TCard(modifier.fillMaxWidth(), padding = androidx.compose.foundation.layout.PaddingValues(start = 14.dp, end = 16.dp, top = 10.dp, bottom = 10.dp), spacing = 0.dp) {
        lessons.forEachIndexed { i, l -> TimelineRow(l, states[i], now, first = i == 0, last = i == lessons.lastIndex, afterDone = i > 0 && states[i - 1] == LessonState.Done, afterCard = i > 0 && states[i - 1] == LessonState.Now && !lessons[i - 1].isBreak) }
    }
}

@Composable
private fun TimelineRow(l: Lesson, state: LessonState, now: Int, first: Boolean, last: Boolean, afterDone: Boolean, afterCard: Boolean) {
    val c = LocalTaleemColors.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val current = state == LessonState.Now && !l.isBreak
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.width(44.dp * scale).fillMaxHeight(), contentAlignment = Alignment.CenterEnd) {
            Text(l.starts?.take(5).orEmpty(), Modifier.wholeWords(), style = MaterialTheme.typography.bodySmall.titleScaled(1.5f), color = muted, textAlign = TextAlign.End, maxLines = 1)
        }
        val line = c.divider
        Box(
            Modifier.width(24.dp).fillMaxHeight().drawBehind {
                val middle = Offset(size.width / 2, size.height / 2)
                val w = 2.dp.toPx()
                if (!first) drawLine(if (afterDone) c.button else line, Offset(middle.x, 0f), middle, w)
                if (!last) drawLine(if (state == LessonState.Done) c.button else line, middle, Offset(middle.x, size.height), w)
            },
            contentAlignment = Alignment.Center,
        ) { if (!l.isBreak) Dot(state) }
        when {
            l.isBreak -> Column(Modifier.weight(1f)) {
                if (!first && !afterCard) RowDivider()
                val minutes = Formats.minutesOf(l.ends)?.let { e -> Formats.minutesOf(l.starts)?.let { e - it } }?.takeIf { it > 0 }
                Text(
                    listOfNotNull(l.title, if (state == LessonState.Now) leftText(minutesLeft(l, now)) else minutes?.let { "$it minutes" }).joinToString(", "),
                    Modifier.heightIn(min = 38.dp).padding(vertical = 9.dp), style = MaterialTheme.typography.bodySmall, color = muted,
                )
            }
            current -> CompositionLocalProvider(LocalContentColor provides Color.White) { CurrentLesson(l, now, Modifier.weight(1f).padding(vertical = 8.dp)) }
            else -> Column(Modifier.weight(1f)) {
                if (!first && !afterCard) RowDivider()
                Row(Modifier.then(if (l.onClick != null) Modifier.clickable(role = Role.Button, onClick = l.onClick) else Modifier).heightIn(min = 64.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(l.title, Modifier.wholeWords(), style = MaterialTheme.typography.titleMedium, color = if (state == LessonState.Done) muted else MaterialTheme.colorScheme.onSurface)
                        l.text?.let { Text(it, Modifier.wholeWords(), style = MaterialTheme.typography.bodySmall, color = muted) }
                    }
                    l.end?.invoke()
                }
            }
        }
    }
}

@Composable
private fun CurrentLesson(l: Lesson, now: Int, modifier: Modifier) {
    val c = LocalTaleemColors.current
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).drawWithCache {
            val brush = cssGradient(size, 150f, Tk.HeroEnd, Tk.Green)
            onDrawBehind { drawRect(brush) }
        }.then(if (l.onClick != null) Modifier.clickable(role = Role.Button, onClick = l.onClick) else Modifier).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(l.title, Modifier.wholeWords(), style = MaterialTheme.typography.titleMedium, color = Color.White)
                l.text?.let { Text(it, Modifier.wholeWords(), style = MaterialTheme.typography.bodySmall, color = CurrentMuted) }
            }
            l.end?.invoke()
        }
        GoldProgress(lessonProgress(l, now), Modifier.padding(top = 13.dp))
        Text(leftText(minutesLeft(l, now)), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = CurrentMuted)
    }
}

private val CurrentMuted = Color(0xFFC6E9DD)

@Composable
private fun Dot(state: LessonState) {
    val c = LocalTaleemColors.current
    val card = MaterialTheme.colorScheme.surface
    when (state) {
        LessonState.Done -> Box(Modifier.size(22.dp).clip(CircleShape).background(c.button), contentAlignment = Alignment.Center) { Icon(TkIcons.Tick, "Finished", Modifier.size(14.dp), tint = Color.White) }
        LessonState.Now -> Box(contentAlignment = Alignment.Center) {
            val pulse = rememberPulse()
            Box(Modifier.size(18.dp).graphicsLayer { val p = pulse.value; scaleX = 1f + 1.1f * p; scaleY = 1f + 1.1f * p; alpha = 0.45f * (1f - p) }.clip(CircleShape).background(c.button))
            Box(Modifier.size(18.dp).clip(CircleShape).background(c.button).padding(5.dp).clip(CircleShape).background(card))
        }
        LessonState.Later -> Box(Modifier.size(14.dp).clip(CircleShape).background(c.dash).padding(2.5.dp).clip(CircleShape).background(card))
    }
}
