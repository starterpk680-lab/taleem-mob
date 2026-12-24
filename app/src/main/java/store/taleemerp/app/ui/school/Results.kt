package store.taleemerp.app.ui.school

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.admin.pulled
import store.taleemerp.app.ui.parent.HeroFrame
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.core.designsystem.ChipRow
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.DotFigures
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.PageWithBar
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.Ring
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextScaleAtMost
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.rowEnd
import store.taleemerp.core.network.ExamResultsPage
import store.taleemerp.core.network.ResultRow
import store.taleemerp.core.util.Formats

@Immutable
data class ResultsState(
    val examId: Long? = null,
    val page: ExamResultsPage? = null,
    val loading: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    /** "publish" / "unpublish" waiting for a yes. */
    val confirm: String? = null,
    /** The class that was tapped; its list may still be on the way. */
    val classId: Long? = null,
)

/** One exam's results: calculate, check the class lists, then publish to parents (the website's own steps and locks). */
@Composable
fun ExamResultsScreen(s: ResultsState, onClass: (Long) -> Unit, onAction: (String) -> Unit, onAsk: (String?) -> Unit, onRetry: () -> Unit) {
    val page = s.page
    val ex = page?.exam
    val none = page?.summary?.students == 0
    val (res, refresh) = pulled(page, s.loading, s.error, onRetry)
    val calculate = page != null && !ex!!.published && page.can.calculate
    val publish = page != null && !ex!!.published && page.can.publish && !none
    // The next step stands at the bottom; the other one in the page.
    val bar: (@Composable RowScope.() -> Unit)? = when {
        publish -> ({ PrimaryButton("Publish to parents", { onAsk("publish") }, Modifier.weight(1f), loading = s.busy, enabled = !s.busy) })
        calculate && none -> ({ PrimaryButton("Calculate results", { onAction("calculate") }, Modifier.weight(1f), loading = s.busy, enabled = !s.busy) })
        else -> null
    }
    PageWithBar(bar, Modifier.background(MaterialTheme.colorScheme.background)) {
        HeroFrame(
            "Results", res, refresh, hero = { p -> ExamHead(p) },
            header = if (page != null && page.classes.size > 1) ({ ChipRow(page.classes.map { it.id }, s.classId ?: page.classId, { id -> page.classes.first { it.id == id }.name }, onClass) }) else null,
        ) { p ->
            val sm = p.summary
            if (sm.students > 0) part("numbers") {
                TCard(padding = PaddingValues(vertical = 14.dp, horizontal = 4.dp)) {
                    DotFigures(listOfNotNull(
                        Triple(PillTone.Muted, "${sm.students}", "Students"), Triple(PillTone.Good, "${sm.pass}", "Passed"), Triple(PillTone.Bad, "${sm.fail}", "Failed"),
                        Triple(PillTone.Warn, "${sm.incomplete}", "Incomplete").takeIf { sm.incomplete > 0 },
                    ))
                }
            }
            val again = calculate && !none
            val back = p.exam.published && p.can.publish
            if (again || back) part("steps") {
                if (again) SoftButton(onClick = { onAction("calculate") }, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button), enabled = !s.busy) { Text("Calculate again") }
                if (back) SoftButton(onClick = { onAsk("unpublish") }, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button), enabled = !s.busy) { Text("Unpublish to change marks") }
            }
            if (p.results.isNotEmpty()) part("list-title") { SectionHeader("Class list") }
            cardRows(p.results, "result", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { r -> ResultLine(r) }
            if (none) part("none") { NothingHere(TkIcons.Star, "No results yet", if (calculate) "When the marks are entered, calculate the results with the button below." else "Results appear here when they are calculated.") }
        }
    }
    when (s.confirm) {
        "publish" -> ConfirmBox(
            "Publish results?", "Parents and students will see the results and report cards. Marks get locked until you unpublish.", "Publish",
            onConfirm = { onAction("publish") }, onDismiss = { onAsk(null) }, danger = false,
        )
        "unpublish" -> ConfirmBox(
            "Unpublish results?", "Parents stop seeing these results, and marks can be changed again.", "Unpublish",
            onConfirm = { onAction("unpublish") }, onDismiss = { onAsk(null) },
        )
    }
}

/** The exam, whether parents have it, and how the class did. */
@Composable
private fun ColumnScope.ExamHead(p: ExamResultsPage?) {
    val sm = p?.summary
    val done = (sm?.students ?: 0) > 0
    Row(Modifier.fillMaxWidth().heightIn(min = 112.dp).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        if (p == null) return@Row
        if (done && LocalDensity.current.fontScale <= 1.4f) Ring(((sm!!.average ?: 0.0) / 100).toFloat().coerceIn(0f, 1f), color = Tk.FillGold) {
            TextScaleAtMost(1.2f) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(Formats.percent(sm.average), style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1)
                    Text("average", style = MaterialTheme.typography.labelSmall, color = Tk.HeroMuted, maxLines = 1)
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(p.exam.name, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            listOfNotNull(
                if (p.exam.published) "Published to parents" else "Not published yet",
                if (done) listOfNotNull("Average ${Formats.percent(sm!!.average)}".takeIf { LocalDensity.current.fontScale > 1.4f }, "Highest ${Formats.percent(sm.highest)}".takeIf { sm.highest != null }).joinToString(", ").ifBlank { null } else null,
                sm?.calculatedAt?.let { "Calculated " + Formats.ago(Formats.isoMillis(it)) },
            ).forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted) }
        }
    }
}

@Composable
private fun ResultLine(r: ResultRow) {
    val c = LocalTaleemColors.current
    val marks = r.obtained?.let { o -> r.total?.let { t -> "${Formats.number(o)} of ${Formats.number(t)}" } }
    ListRow(
        r.name ?: "Without a name", text = listOfNotNull(listOfNotNull(r.section?.let { "Section $it" }, r.rollNo?.let { "Roll $it" }).joinToString(", ").ifBlank { null }, marks).joinToString("\n"),
        picture = { Place(r.positionClass) },
    ) {
        Column(horizontalAlignment = rowEnd()) {
            Text(listOfNotNull(r.percentage?.let { Formats.percent(it) }, r.grade).joinToString(", "), style = MaterialTheme.typography.titleMedium)
            val (label, color) = when (r.result) {
                "pass" -> "Pass" to c.success
                "fail" -> "Fail" + (r.failedSubjects?.takeIf { it > 0 }?.let { ", $it subject" + if (it > 1) "s" else "" } ?: "") to c.danger
                else -> "Incomplete" to c.warning
            }
            Text(label, style = MaterialTheme.typography.bodySmall, color = color)
        }
    }
}

/** The place in the class; the first three in gold. */
@Composable
private fun Place(n: Int?) {
    val first = n != null && n <= 3
    Box(Modifier.size(42.dp).clip(CircleShape).background(if (first) Tk.FillGold else LocalTaleemColors.current.tile).semantics { contentDescription = n?.let { "Place $it" } ?: "No place" }, contentAlignment = Alignment.Center) {
        TextScaleAtMost(1.2f) { Text(n?.toString() ?: "–", Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.titleSmall, color = if (first) Tk.Ink else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
    }
}
