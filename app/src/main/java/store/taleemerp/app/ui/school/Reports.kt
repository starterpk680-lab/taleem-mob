package store.taleemerp.app.ui.school

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Meter
import store.taleemerp.core.designsystem.MonthAmount
import store.taleemerp.core.designsystem.MonthChart
import store.taleemerp.core.designsystem.RowDivider
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.Skeleton
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextScaleAtMost
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.wholeWords
import store.taleemerp.core.network.ReportPage
import store.taleemerp.core.network.ReportsIndex
import store.taleemerp.core.util.Formats

/** The three reports that are drawn at the top of the page, by the names the server knows them by. */
object ReportKeys {
    const val FEES = "fee-collection"
    const val ATTENDANCE = "attendance-daily"
    const val CLASSES = "exam-class-summary"
}

/** The students' attendance on one school day. */
@Immutable
data class DayPercent(val date: String, val percent: Double)

/** How the classes did in the newest exam. */
@Immutable
data class ClassAverages(val exam: String?, val classes: List<Pair<String, Double>>)

private fun JsonObject.text(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull

/** The last school days on which attendance was taken, the oldest first. */
fun dayPercents(p: ReportPage): List<DayPercent> =
    p.result.rows.mapNotNull { r -> val d = r.text("date"); val v = r.text("percent")?.toDoubleOrNull(); if (d == null || v == null) null else DayPercent(d, v) }.sortedBy { it.date }.takeLast(5)

fun classAverages(p: ReportPage) = ClassAverages(p.result.note, p.result.rows.mapNotNull { r -> val c = r.text("class"); val v = r.text("average")?.toDoubleOrNull(); if (c == null || v == null) null else c to v })

/** What the owner looks at first as pictures, then every report this person may see. */
@Composable
fun ReportsScreen(
    res: Resource<ReportsIndex>, onRefresh: () -> Unit, onOpen: (String) -> Unit,
    fees: Resource<List<MonthAmount>> = Resource(), days: Resource<List<DayPercent>> = Resource(), averages: Resource<ClassAverages> = Resource(),
) {
    TitleFrame("Reports", res, onRefresh, empty = { it.groups.isEmpty() }, emptyContent = { NothingHere(TkIcons.Bars, "No reports", "Reports you are allowed to see appear here.") }) { d ->
        val may = d.groups.flatMapTo(HashSet()) { g -> g.reports.map { it.key } }
        picture("fees", "Fees received", ReportKeys.FEES in may, fees, { it.size > 1 }, { onOpen(ReportKeys.FEES) }) { MonthChart(it, "Fees received") }
        picture("days", "Attendance", ReportKeys.ATTENDANCE in may, days, { it.isNotEmpty() }, { onOpen(ReportKeys.ATTENDANCE) }) { DayBars(it) }
        picture("averages", "Class averages", ReportKeys.CLASSES in may, averages, { it.classes.isNotEmpty() }, { onOpen(ReportKeys.CLASSES) }) { Averages(it) }
        d.groups.forEach { g ->
            part("group:${g.key}", contentType = "group") { SectionHeader(g.label) }
            cardRows(g.reports, "report:${g.key}", { it.key }, contentType = "report", padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { r ->
                ListRow(r.title, text = r.description, picture = { IconTile(groupIcon(g.key)) }, onClick = { onOpen(r.key) }) { Icon(TkIcons.Forward, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        part("website") { Text("PDF and Excel files of every report are on the website.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** One drawn report: grey while it comes, and nothing at all when there is nothing to draw or it could not be fetched (it is in the list below as well). */
private fun <T> LazyListScope.picture(key: String, title: String, may: Boolean, res: Resource<T>, some: (T) -> Boolean, onOpen: () -> Unit, content: @Composable (T) -> Unit) {
    val data = res.data
    if (!may || (data == null && !res.loading) || (data != null && !some(data))) return
    part("picture:$key") {
        SectionHeader(title, link = "Open", onLink = onOpen)
        if (data == null) Skeleton(Modifier.fillMaxWidth().height(200.dp)) else content(data)
    }
}

private fun groupIcon(key: String) = when (key) {
    "students" -> TkIcons.Students
    "attendance" -> TkIcons.Attendance
    "fees" -> TkIcons.Cash
    "accounts" -> TkIcons.Wallet
    "exams" -> TkIcons.Star
    "hr" -> TkIcons.People
    "communication" -> TkIcons.Chat
    "library" -> TkIcons.Library
    else -> TkIcons.Bars
}

/** One bar per school day. They start at zero, so their heights tell the truth; the numbers stand above them. */
@Composable
private fun DayBars(days: List<DayPercent>) = TCard {
    val c = LocalTaleemColors.current
    TextScaleAtMost(1.3f) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            days.forEachIndexed { i, d ->
                val last = i == days.lastIndex
                Column(
                    Modifier.weight(1f).clearAndSetSemantics { contentDescription = "${Formats.dayShort(d.date)}: ${Formats.percent(d.percent)}" },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(Formats.percent(d.percent), Modifier.wholeWords(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    Box(Modifier.widthIn(max = 72.dp).fillMaxWidth().height((96 * (d.percent / 100).coerceIn(0.04, 1.0)).dp).clip(RoundedCornerShape(12.dp)).background(if (last) c.button else c.soft))
                    Text(Formats.dayShort(d.date).substringBefore(','), style = MaterialTheme.typography.bodySmall, color = if (last) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun Averages(a: ClassAverages) = TCard(spacing = 14.dp) {
    a.exam?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    a.classes.forEach { (name, percent) ->
        Column(Modifier.semantics(mergeDescendants = true) { }, verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                Text(Formats.percent(percent), style = MaterialTheme.typography.bodyMedium)
            }
            Meter((percent / 100).toFloat())
        }
    }
}

/* ------------------------------------------------------------ One report */

private fun cell(o: JsonObject?, key: String, type: String): String {
    val p = o?.get(key) as? JsonPrimitive ?: return ""
    val raw = p.contentOrNull ?: return ""
    return when (type) {
        "money" -> raw.toDoubleOrNull()?.let { "Rs\u00A0" + String.format(Locale.ENGLISH, "%,.0f", it) } ?: raw
        "percent" -> raw.toDoubleOrNull()?.let { Formats.number(it) + "%" } ?: raw
        "number" -> raw.toDoubleOrNull()?.let { Formats.number(it) } ?: raw
        "date" -> Formats.date(raw).ifBlank { raw }
        else -> raw
    }
}

/** A report ready to draw: the text of every cell and how wide each column is. */
@androidx.compose.runtime.Immutable
class ReportTable(val columns: List<store.taleemerp.core.network.ReportColumn>, val widths: List<androidx.compose.ui.unit.Dp>, val rows: List<List<String>>, val hasTotals: Boolean)

/** Works out the whole table. A long report has thousands of cells, so the view model does this off the main thread. */
fun reportTable(d: ReportPage): ReportTable {
    val cols = d.result.columns
    val rows = (d.result.rows + listOfNotNull(d.result.totals)).map { r -> cols.map { c -> cell(r, c.key, c.type) } }
    // Each column as wide as its longest value (within limits), so short columns do not push numbers off screen.
    val widths = cols.mapIndexed { i, c -> (maxOf(c.label.length, rows.maxOfOrNull { it[i].length } ?: 0) * 9 + 20).coerceIn(56, 200).dp }
    return ReportTable(cols, widths, rows, d.result.totals != null)
}

/** Any report as a table (a wide one moves sideways). Only the rows on screen are built. [title]: known from the list before the report has come. */
@Composable
fun ReportScreen(res: Resource<ReportPage>, onRefresh: () -> Unit, prepared: ReportTable? = null, title: String? = null) {
    val page = res.data
    val table = prepared ?: remember(page) { page?.let(::reportTable) }
    val sideways = rememberScrollState()
    val room = minOf(LocalConfiguration.current.screenWidthDp, 760).dp - 52.dp // the page's and the card's edges
    TitleFrame(page?.report?.title ?: title ?: "Report", res, onRefresh, subtitle = page?.report?.description, empty = { it.result.rows.isEmpty() }, emptyContent = {
        NothingHere(TkIcons.Bars, "Nothing to show", page?.result?.note ?: "There is no data for this report yet.")
    }) { d ->
        if (table != null) {
            if (table.widths.fold(0.dp) { sum, w -> sum + w } > room) part("hint") { Text("Move the table sideways to see every column.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            // Row 0 is the headings; all rows share one sideways position, so the table moves as one.
            cardRows(List(table.rows.size + 1) { it }, "row", { it }, padding = PaddingValues(horizontal = 10.dp, vertical = 8.dp), between = 0.dp, divider = { RowDivider() }) { i ->
                Column(Modifier.horizontalScroll(sideways)) {
                    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
                    if (i == 0) ReportLine(table, table.columns.map { it.label }, MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), quiet)
                    else ReportLine(table, table.rows[i - 1], if (table.hasTotals && i == table.rows.size) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium, MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        d.result.note?.let { note -> part("note") { Text(note, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
    }
}

@Composable
private fun ReportLine(t: ReportTable, cells: List<String>, style: TextStyle, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        t.columns.forEachIndexed { i, c ->
            Text(cells[i], style = style, color = color, textAlign = if (c.type == "text" || c.type == "date") TextAlign.Start else TextAlign.End, modifier = Modifier.width(t.widths[i]).padding(horizontal = 6.dp, vertical = 9.dp).wholeWords(0.4f))
        }
    }
}
