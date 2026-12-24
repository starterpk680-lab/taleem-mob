package store.taleemerp.app.ui.parent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Meter
import store.taleemerp.core.designsystem.Ring
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextScaleAtMost
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.network.ExamResult
import store.taleemerp.core.network.SubjectMark
import store.taleemerp.core.util.Formats

/** The newest result as a card: a gold ring, the marks of every subject, the remark. Older exams are listed below; a tap brings one to the top. */
@Composable
fun ResultsScreen(res: Resource<List<ExamResult>>, onRefresh: () -> Unit, header: @Composable () -> Unit, onShare: ((ExamResult) -> Unit)? = null) {
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var chosen by rememberSaveable { mutableStateOf<Long?>(null) }
    fun shown(all: List<ExamResult>?) = all?.firstOrNull { it.examId == chosen } ?: all?.firstOrNull()
    HeroFrame(
        "Results", res, onRefresh, state = list,
        hero = { all ->
            header()
            ResultHead(shown(all), waiting = all == null)
        },
        empty = { it.isEmpty() },
        emptyContent = { NothingHere(TkIcons.Star, "No results yet", "Results appear here when the school publishes them.") },
    ) { all ->
        val r = shown(all) ?: return@HeroFrame
        if (r.subjects.isNotEmpty()) part("subjects", gap = 0.dp) { TCard(spacing = 16.dp) { r.subjects.forEach { SubjectLine(it) } } }
        r.remarks?.takeIf { it.isNotBlank() }?.let { part("remarks") { TCard(padding = RowsPadding) { ListRow("Remarks", text = it, picture = { IconTile(TkIcons.Chat) }) } } }
        if (onShare != null) part("share") {
            Button(onClick = { onShare(r) }, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Icon(TkIcons.Share, null, Modifier.size(20.dp)); Text("  Share result") }
        }
        val others = all.filter { it !== r }
        if (others.isNotEmpty()) part("others") { SectionHeader("Other exams") }
        cardRows(others, "exam", { it.examId }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { o ->
            ListRow(o.exam, text = listOfNotNull(o.session, o.date?.let { Formats.date(it) }).joinToString(", "), picture = { IconTile(TkIcons.Star, accent = Accent.Gold) }, onClick = { chosen = o.examId; scope.launch { list.scrollToItem(0) } }) {
                Text(Formats.percent(o.percentage), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun ResultHead(r: ExamResult?, waiting: Boolean) {
    if (r == null && !waiting) return
    val ring: @Composable () -> Unit = {
        Ring(((r?.percentage ?: 0.0) / 100).toFloat().coerceIn(0f, 1f), color = Tk.FillGold) {
            if (r != null) TextScaleAtMost(1.2f) { Text(Formats.percent(r.percentage), style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1) }
        }
    }
    val about: @Composable (Modifier) -> Unit = { m -> if (r != null) About(r, m) }
    // With large text the ring stands above, so the words keep the width of the phone.
    if (LocalDensity.current.fontScale > 1.4f) Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { ring(); about(Modifier) }
    else Row(Modifier.fillMaxWidth().heightIn(min = 112.dp).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) { ring(); about(Modifier.weight(1f)) }
}

@Composable
private fun About(r: ExamResult, modifier: Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
    Text(r.exam, style = MaterialTheme.typography.headlineSmall, color = Color.White)
    val lines = listOfNotNull(
        listOfNotNull(r.session, r.date?.let { Formats.date(it) }).joinToString(", ").ifBlank { null },
        r.obtained?.let { o -> marks(o) + (r.total?.let { " of ${marks(it)}" } ?: "") + " marks" },
        places(r),
        listOfNotNull(r.grade?.let { "Grade $it" }, r.result?.replaceFirstChar { it.uppercase() }).joinToString(", ").ifBlank { null },
    )
    lines.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted) }
}

/** "2nd in class, 1st in section". */
private fun places(r: ExamResult): String? = listOfNotNull(r.positionClass?.let { "${Formats.nth(it)} in class" }, r.positionSection?.let { "${Formats.nth(it)} in section" }).joinToString(", ").ifBlank { null }

private fun marks(d: Double) = Formats.number(d)

/** "84 of 100, A", or what there is instead of marks. */
private fun SubjectMark.said(): String = when {
    absent -> "Absent"
    !entered || obtained == null -> "Not entered"
    else -> marks(obtained!!) + (total?.let { " of ${marks(it)}" } ?: "") + (grade?.let { ", $it" } ?: "")
}

@Composable
private fun SubjectLine(s: SubjectMark) = Column(Modifier.semantics(mergeDescendants = true) { }, verticalArrangement = Arrangement.spacedBy(7.dp)) {
    val c = LocalTaleemColors.current
    val bad = s.absent || s.pass == false
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(s.subject, Modifier.padding(end = 12.dp), style = MaterialTheme.typography.titleMedium)
        Text(s.said(), style = MaterialTheme.typography.bodyMedium, color = if (bad) c.danger else if (s.entered) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val total = s.total ?: 0.0
    val got = s.obtained
    if (!s.absent && s.entered && got != null && total > 0) Meter((got / total).toFloat(), color = if (bad) c.problem else c.button)
}

/** The result as a message for WhatsApp or anywhere else: only what the school published. */
internal fun resultMessage(child: String?, r: ExamResult): String = buildString {
    append(listOfNotNull(child, r.exam, r.session).joinToString(", "))
    val sum = listOfNotNull(r.obtained?.let { o -> marks(o) + (r.total?.let { " of ${marks(it)}" } ?: "") }, r.percentage?.let { Formats.percent(it) }, r.grade?.let { "Grade $it" }, r.result?.replaceFirstChar { it.uppercase() })
    if (sum.isNotEmpty()) append("\n").append(sum.joinToString(", "))
    places(r)?.let { append("\n").append(it) }
    if (r.subjects.isNotEmpty()) append("\n")
    r.subjects.forEach { append("\n").append(it.subject).append(": ").append(it.said()) }
}
