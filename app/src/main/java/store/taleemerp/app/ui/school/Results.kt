package store.taleemerp.app.ui.school

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import store.taleemerp.core.designsystem.ChipRow
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.GroupLabel
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RowDivider
import store.taleemerp.core.designsystem.ScreenHeader
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.network.ExamResultsPage
import store.taleemerp.core.util.Formats

data class ResultsState(
    val examId: Long? = null,
    val page: ExamResultsPage? = null,
    val loading: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    /** "publish" / "unpublish" waiting for a yes. */
    val confirm: String? = null,
)

private fun pct(v: Double?) = v?.let { if (it % 1.0 == 0.0) "${it.toInt()}%" else "%.1f%%".format(it) } ?: "—"

/** One exam's results: calculate, check the class lists, then publish to parents (the website's own steps and locks). */
@Composable
fun ExamResultsScreen(
    s: ResultsState,
    onClass: (Long) -> Unit,
    onAction: (String) -> Unit,
    onAsk: (String?) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalTaleemColors.current
    val p = s.page
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenHeader(p?.exam?.name ?: "Results", p?.exam?.let { if (it.published) "Published to parents" else "Not published yet" }, onBack = onBack, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        when {
            p == null && s.loading -> store.taleemerp.core.designsystem.SkeletonList()
            p == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                EmptyState(Icons.Outlined.WorkspacePremium, "Couldn't open the results", s.error ?: "Check the internet connection.", Modifier.padding(top = 40.dp), action = { PrimaryButton("Try again", onRetry, Modifier.padding(horizontal = 24.dp)) })
            }
            else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (p.classes.size > 1) ChipRow(p.classes.map { it.id }, p.classId, { id -> p.classes.first { it.id == id }.name }, onClass)
                val sm = p.summary
                TCard(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp), spacing = 6.dp, color = store.taleemerp.core.designsystem.LocalTaleemColors.current.hero, borderColor = store.taleemerp.core.designsystem.LocalTaleemColors.current.hero) {
                    if (sm.students == 0) {
                        Text("No results yet", color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                        Text("Enter the marks, then tap Calculate results.", color = Color(0xFFAEB9CA), style = MaterialTheme.typography.bodySmall)
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            Stat("Students", sm.students.toString(), Color.White)
                            Stat("Passed", sm.pass.toString(), Tk.Green300)
                            Stat("Failed", sm.fail.toString(), Color(0xFFF87171))
                            if (sm.incomplete > 0) Stat("Incomplete", sm.incomplete.toString(), Tk.Gold400)
                        }
                        Text("Average ${pct(sm.average)} · highest ${pct(sm.highest)}" + (sm.calculatedAt?.let { " · worked out " + Formats.ago(Formats.isoMillis(it)) } ?: ""), color = Color(0xFFAEB9CA), style = MaterialTheme.typography.bodySmall)
                    }
                }
                // Actions
                val ex = p.exam
                if (!ex.published && p.can.calculate) PrimaryButton(if (sm.students == 0) "Calculate results" else "Calculate again", { onAction("calculate") }, Modifier.fillMaxWidth(), loading = s.busy && s.confirm == null, enabled = !s.busy)
                if (!ex.published && p.can.publish && sm.students > 0) OutlinedButton(onClick = { onAsk("publish") }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(13.dp), enabled = !s.busy) { Text("Publish to parents") }
                if (ex.published && p.can.publish) OutlinedButton(onClick = { onAsk("unpublish") }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(13.dp), enabled = !s.busy) { Text("Unpublish to change marks") }
                s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                s.message?.let { Text(it, color = c.success, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)) }

                if (p.results.isNotEmpty()) {
                    GroupLabel("Class list", Modifier.padding(start = 4.dp, top = 6.dp))
                    TCard(padding = PaddingValues(0.dp), spacing = 0.dp) {
                        p.results.forEachIndexed { i, r ->
                            if (i > 0) RowDivider(Modifier.padding(start = 16.dp))
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(r.positionClass?.toString() ?: "–", modifier = Modifier.width(30.dp), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = if ((r.positionClass ?: 99) <= 3) Tk.Amber700 else c.subtle)
                                Column(Modifier.weight(1f)) {
                                    Text(r.name ?: "—", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(listOfNotNull(r.section?.let { "Section $it" }, r.rollNo?.let { "Roll $it" }, r.obtained?.let { o -> r.total?.let { t -> "${Formats.number(o)}/${Formats.number(t)}" } }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = c.subtle)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(pct(r.percentage) + (r.grade?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                                    val (label, color) = when (r.result) {
                                        "pass" -> "Pass" to c.success
                                        "fail" -> "Fail" + (r.failedSubjects?.takeIf { it > 0 }?.let { " ($it)" } ?: "") to c.danger
                                        else -> "Incomplete" to Tk.Amber700
                                    }
                                    Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = color)
                                }
                            }
                        }
                    }
                    Text("Report cards and remarks are on the website.", style = MaterialTheme.typography.bodySmall, color = c.subtle)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
    when (s.confirm) {
        "publish" -> AlertDialog(
            onDismissRequest = { onAsk(null) },
            title = { Text("Publish results?") },
            text = { Text("Parents and students will see the results and report cards. Marks get locked until you unpublish.") },
            confirmButton = { TextButton(onClick = { onAction("publish") }) { Text("Publish") } },
            dismissButton = { TextButton(onClick = { onAsk(null) }) { Text("Cancel") } },
        )
        "unpublish" -> AlertDialog(
            onDismissRequest = { onAsk(null) },
            title = { Text("Unpublish results?") },
            text = { Text("Parents stop seeing these results, and marks can be changed again.") },
            confirmButton = { TextButton(onClick = { onAction("unpublish") }) { Text("Unpublish", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { onAsk(null) }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Stat(label: String, value: String, color: Color) {
    Column {
        Text(value, color = color, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
        Text(label, color = Color(0xFFAEB9CA), style = MaterialTheme.typography.labelSmall)
    }
}
