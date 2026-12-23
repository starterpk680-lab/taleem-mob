package store.taleemerp.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import store.taleemerp.app.ui.home.iconFor
import store.taleemerp.app.ui.parent.HeroFrame
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.HeroAmount
import store.taleemerp.core.designsystem.HeroButton
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalGoBack
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.MoneyText
import store.taleemerp.core.designsystem.MoneyTotal
import store.taleemerp.core.designsystem.MonthAmount
import store.taleemerp.core.designsystem.MonthChart
import store.taleemerp.core.designsystem.OpenedPart
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.ResponsiveGrid
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.Skeleton
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.SwipeAction
import store.taleemerp.core.designsystem.SwipeColors
import store.taleemerp.core.designsystem.SwipeRow
import store.taleemerp.core.designsystem.SwipedRow
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.rememberSwipedRow
import store.taleemerp.core.designsystem.titleScaled
import store.taleemerp.core.network.FeesBoard
import store.taleemerp.core.network.OverdueFamily
import store.taleemerp.core.network.ReportPage
import store.taleemerp.core.util.Formats
import store.taleemerp.core.util.Phone

/** Fees at a glance: received this month, the last six months, who is overdue, what came in today. */
@Composable
fun FeesBoardScreen(
    res: Resource<FeesBoard>,
    schoolName: String?,
    onRefresh: () -> Unit,
    /** Screens this person may open from here: key and short name. */
    actions: List<Pair<String, String>> = emptyList(),
    onAction: (String) -> Unit = {},
    onCollectFor: ((Long) -> Unit)? = null,
    /** Null: this person may not see it, or the school has nothing to show yet. */
    months: Resource<List<MonthAmount>>? = null,
) {
    var hidden by rememberSaveable { mutableStateOf(false) }
    val swiped = rememberSwipedRow()
    // A tab has its name large at the left; over another screen there is the way back.
    val isTab = LocalGoBack.current == null
    HeroFrame(
        "Fees", res, onRefresh,
        bar = if (!isTab) null else ({ Text("Fees", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineLarge.titleScaled(), color = Color.White, maxLines = 1) }),
        hero = { b ->
            // A saved copy from last month must not call its amount this month's.
            val month = Formats.month((res.savedAt?.takeIf { res.fromCache }?.let(Formats::dayOf) ?: Formats.today()).take(7)).substringBefore(' ')
            if (b == null || b.summary != null) HeroAmount("Received in $month", b?.summary?.month, hidden, { hidden = it })
            if (actions.isNotEmpty()) {
                // Four in a row; two when the phone's text is very large, so the names stay whole.
                val perRow = if (LocalDensity.current.fontScale > 1.5f) 2 else 4
                actions.take(4).chunked(perRow).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { (key, label) -> HeroButton(iconFor(key), label, { onAction(key) }, Modifier.weight(1f)) }
                        repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        },
    ) { b ->
        val chart = months?.data?.takeIf { it.size > 1 }
        if (chart != null && !hidden) part("months", gap = 0.dp) { MonthChart(chart, "Received") }
        else if (months != null && months.data == null && months.loading) part("months", gap = 0.dp, rises = false) { Skeleton(Modifier.fillMaxWidth().height(206.dp)) }
        b.summary?.let { f -> part("totals") {
            val two = listOf("Today" to f.today, "Still owed" to f.outstanding)
            ResponsiveGrid(two.size, minItemWidth = 130.dp, maxPerRow = 2, spacing = 12.dp) { i, m ->
                val (label, amount) = two[i]
                TCard(m, spacing = 2.dp) {
                    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val color = if (i == 1 && amount > 0) LocalTaleemColors.current.danger else MaterialTheme.colorScheme.onSurface
                    if (hidden) Text("Rs •••••", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface) else MoneyTotal(amount, color = color)
                }
            }
        } }
        part("overdue-title") {
            SectionHeader("Past the due date")
            if (b.overdue.isEmpty()) TCard { Text("Nobody is overdue.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        cardRows(b.overdue, "overdue", { it.studentId }, padding = PaddingValues(0.dp), between = 0.dp, divider = { ListDivider() }) { o -> OverdueRow(o, schoolName, swiped, onCollectFor) }
        part("today-title") {
            SectionHeader("Received today", link = if (actions.any { it.first == "receipts" }) "Receipts" else null, onLink = { onAction("receipts") })
            if (b.today.isEmpty()) TCard { Text("No fees received yet today.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        cardRows(b.today, "today", { it.receiptNo }, padding = PaddingValues(0.dp), between = 0.dp, divider = { ListDivider() }) { r ->
            ListRow(r.student ?: "—", text = listOfNotNull(r.receiptNo, listOfNotNull(r.method, r.at?.let(Formats::time)).joinToString(", ").ifBlank { null }).joinToString("\n"), picture = { Avatar(r.student ?: "?") }) {
                MoneyText(remember(r.amount) { Formats.money(r.amount) }, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), color = LocalTaleemColors.current.success)
            }
        }
    }
}

/** Somebody who is late. A tap shows what can be done; a swipe offers the same at once. */
@Composable
private fun OverdueRow(o: OverdueFamily, schoolName: String?, swiped: SwipedRow, onCollectFor: ((Long) -> Unit)?) {
    var open by rememberSaveable { mutableStateOf(false) } // stays open when the row is scrolled away and back
    val owed = remember(o.balance) { Formats.money(o.balance) }
    val message = "Assalam-o-Alaikum${o.guardian?.let { " $it" } ?: ""}, a reminder from ${schoolName ?: "the school"}: the fee of ${o.name ?: "your child"} (${Formats.plain(owed)}) is past the due date. Please pay at the school office. Thank you."
    val context = LocalContext.current
    val whatsApp = remember(o, message) { Phone.whatsAppUrl(o.phone, message) }
    val swipes = buildList {
        if (onCollectFor != null) add(SwipeAction("Collect", TkIcons.Wallet, SwipeColors.First) { onCollectFor(o.studentId) })
        whatsApp?.let { u -> add(SwipeAction("Remind", TkIcons.Chat, SwipeColors.Second) { openLink(context, u) }) }
    }
    SwipeRow(o.studentId, swipes, swiped) {
        Column {
            ListRow(o.name ?: "Student", text = listOfNotNull(o.className, o.oldestDue?.let { "since " + Formats.date(it) }).joinToString(", "), picture = { Avatar(o.name ?: "?") }, onClick = { open = !open }) { Pill(owed, PillTone.Bad) }
            OpenedPart(open) {
                Column(Modifier.padding(start = 74.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOfNotNull(o.guardian, o.phone).joinToString(", ").takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (onCollectFor != null) SoftButton(onClick = { onCollectFor(o.studentId) }, modifier = Modifier.heightIn(min = Dimens.Touch)) { Icon(TkIcons.Wallet, null, Modifier.size(18.dp)); Text("  Collect") }
                        ContactButtons(o.phone, message)
                    }
                }
            }
        }
    }
}

private fun openLink(context: android.content.Context, url: String) {
    runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/* ------------------------------------------------------------ Six months */

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** First day of the month five months before [today], and the last day of this month: six months for the school's fee report. */
fun sixMonths(today: String): Pair<String, String> {
    val month = today.take(7)
    return Formats.shiftMonth(month, -5) + "-01" to Formats.monthEnd(month)
}

/**
 * The amounts of the school's own report "Fee collection". It leaves out months in which nothing came
 * in: those between two others are 0, those before the first one are left out here too (the school was
 * not there yet).
 */
fun monthAmounts(report: ReportPage, today: String): List<MonthAmount> {
    val sent = report.result.rows.mapNotNull { r ->
        val label = r["period"]?.jsonPrimitive?.content ?: return@mapNotNull null
        val month = MONTHS.indexOf(label.substringBefore(' ')) + 1
        val year = label.substringAfter(' ').toIntOrNull()
        if (month == 0 || year == null) null else "%04d-%02d".format(java.util.Locale.ENGLISH, year, month) to (r["amount"]?.jsonPrimitive?.doubleOrNull ?: 0.0)
    }.toMap()
    return (-5..0).map { Formats.shiftMonth(today.take(7), it) }.map { MonthAmount(it, sent[it] ?: 0.0) }.dropWhile { it.month !in sent }
}
