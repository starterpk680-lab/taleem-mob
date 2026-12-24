package store.taleemerp.app.ui.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.BarButton
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.DotFigures
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.MarkKind
import store.taleemerp.core.designsystem.Meter
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextScaleAtMost
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.solid
import store.taleemerp.core.network.AttendanceMonth
import store.taleemerp.core.util.Formats

/** One month of a child's attendance as a calendar, with its numbers and those of the whole session. */
@Composable
fun AttendanceScreen(res: Resource<AttendanceMonth>, month: String, onRefresh: () -> Unit, onShift: (Int) -> Unit, header: @Composable () -> Unit) {
    HeroFrame(
        "Attendance", res, onRefresh,
        hero = { a ->
            header()
            // This month is the last one.
            MonthBar(month, a?.monthTotals?.percent?.let { "${Formats.percent(it)} attendance" } ?: " ", onShift, next = month < Formats.thisMonth())
        },
    ) { a ->
        part("calendar", gap = 0.dp) { MonthCard(a) }
        part("numbers") {
            val t = a.monthTotals
            TCard(padding = PaddingValues(vertical = 14.dp, horizontal = 4.dp)) {
                DotFigures(
                    listOfNotNull(
                        Triple(PillTone.Good, "${t.present}", "Present"), Triple(PillTone.Bad, "${t.absent}", "Absent"),
                        Triple(PillTone.Warn, "${t.late}", "Late").takeIf { t.late > 0 }, Triple(PillTone.Info, "${t.leave}", "Leave"),
                    ),
                )
            }
        }
        a.sessionTotals?.takeIf { it.total > 0 }?.let { t ->
            part("session") {
                TCard(spacing = 8.dp) {
                    Text("Whole session ${a.session ?: ""}".trim(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Formats.percent(t.percent), style = MaterialTheme.typography.headlineMedium)
                    Meter(((t.percent ?: 0.0) / 100).toFloat())
                    Text(listOfNotNull("${t.present} present", "${t.absent} absent", "${t.leave} on leave", t.late.takeIf { it > 0 }?.let { "$it late" }).joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        val missed = a.missedPeriods.orEmpty()
        if (missed.isNotEmpty()) part("missed") { SectionHeader("Classes missed this month") }
        cardRows(missed, "missed", { "${it.date} ${it.period} ${it.subject}" }, padding = RowsPadding, between = 0.dp, divider = { ListDivider(picture = false) }) { m ->
            ListRow(m.subject ?: m.period ?: "Class", text = listOfNotNull(Formats.dayShort(m.date), m.period.takeIf { m.subject != null }).joinToString(", "))
        }
    }
}

/** A month on a dark header with the arrows to the ones around it. Without a [next] one the arrow keeps its place but is not there. */
@Composable
internal fun MonthBar(month: String, text: String, onShift: (Int) -> Unit, next: Boolean = true) = Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    BarButton(TkIcons.Back, "Previous month", { onShift(-1) }, dark = true)
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(Formats.month(month), style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted, textAlign = TextAlign.Center)
    }
    if (next) BarButton(TkIcons.Forward, "Next month", { onShift(1) }, dark = true) else Spacer(Modifier.size(Dimens.Touch))
}

private val WEEK = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")

/** Present is a small dot under the day; what a parent looks for (absent, late, leave) is a coloured square. */
@Composable
private fun MonthCard(a: AttendanceMonth) = TCard(padding = PaddingValues(horizontal = 12.dp, vertical = 14.dp), spacing = 6.dp) {
    val weeks = remember(a.month) { Formats.monthGrid(a.month).chunked(7) }
    TextScaleAtMost(1.3f) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
            WEEK.forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1) }
        }
        weeks.forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (0 until 7).forEach { i -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { week.getOrNull(i)?.let { Day(a, it) } } }
            }
        }
    }
}

@Composable
private fun Day(a: AttendanceMonth, day: Int) {
    val ymd = "${a.month}-${day.toString().padStart(2, '0')}"
    val status = a.days[ymd]?.status
    val today = ymd == a.today
    val solid = when (status) {
        "absent" -> MarkKind.Bad.solid()
        "late" -> MarkKind.Warn.solid()
        "leave" -> MarkKind.Info.solid()
        "present" -> if (today) MarkKind.Good.solid() else null
        else -> null
    }
    val good = LocalTaleemColors.current.good
    val said = Formats.dayMonth(ymd) + (status?.let { ", $it" } ?: "") + if (today) ", today" else ""
    Box(
        // On a tablet the days do not grow into tiles.
        Modifier.widthIn(max = 56.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp))
            .then(if (solid != null) Modifier.background(solid.first) else Modifier)
            .then(if (today && solid == null) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)) else Modifier)
            .drawBehind { if (status == "present") drawCircle(if (solid != null) Color.White else good, 2.5.dp.toPx(), Offset(size.width / 2, size.height - 6.5.dp.toPx())) }
            .clearAndSetSemantics { contentDescription = said },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.toString(), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (status != null || today) FontWeight.SemiBold else null), maxLines = 1,
            color = solid?.second ?: if (status != null || today) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
