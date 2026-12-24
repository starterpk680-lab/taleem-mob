package store.taleemerp.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import store.taleemerp.app.ui.motion.OpenOver
import store.taleemerp.app.ui.parent.HeroFrame
import store.taleemerp.app.ui.parent.LoadMoreNearEnd
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.Paging
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.showMore
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.BothEnds
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.HeroAmount
import store.taleemerp.core.designsystem.LargeTitlePage
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.MoneyText
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.SearchField
import store.taleemerp.core.designsystem.Selector
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TextInput
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.rowEnd
import store.taleemerp.core.designsystem.titleScaled
import store.taleemerp.core.designsystem.wholeWords
import store.taleemerp.core.network.PaymentRow
import store.taleemerp.core.network.WebPage
import store.taleemerp.core.util.Formats

internal fun pagingOf(p: WebPage<*>?, loading: Boolean, error: String?) = Paging(more = p != null && p.currentPage < p.lastPage, loading = loading, failed = error != null)

/**
 * A page of the money screens as a [Resource]. Its own loading (a search, the next page) must not show
 * the pull-to-refresh circle: only a pull does. Returns the resource and what a pull calls.
 */
@Composable
internal fun <T> pulled(page: T?, loading: Boolean, error: String?, onRefresh: () -> Unit): Pair<Resource<T>, () -> Unit> {
    var pulled by remember { mutableStateOf(false) }
    LaunchedEffect(loading) { if (!loading) pulled = false }
    return Resource(page, loading = loading && (page == null || pulled), error = error) to { pulled = true; onRefresh() }
}

/** What has been received, newest first. A tap opens the receipt. */
@Composable
fun ReceiptsScreen(s: ReceiptsState, c: FeeActions, schoolName: String? = null) {
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    OpenOver(s.rows.firstOrNull { it.id == openId }, onBack = { openId = null }, Modifier.fillMaxSize(), name = "receipt", under = { ReceiptsList(s, c) { openId = it } }) { r ->
        ReceiptPage(
            ReceiptView(r.receiptGroup, r.student?.name, r.student?.admissionNo, r.amount, r.discount, r.method, r.reference, r.paidOn, r.by, r.status == "reversed", r.reverseReason, pdfUrl = r.pdfUrl),
            schoolName, c, onReverse = if (s.page?.can?.reverse == true && r.status != "reversed") ({ c.askReverse(r) }) else null,
        )
    }
    s.reversing?.let { row -> ReasonBox("Reverse receipt ${row.receiptGroup}?", "The money is taken off and the invoices open again. This can't be undone.", "Reverse", s.reverseError, s.busy, { c.reverse(it) }, { c.askReverse(null) }) }
}

@Composable
private fun ReceiptsList(s: ReceiptsState, c: FeeActions, onOpen: (Long) -> Unit) {
    val list = rememberLazyListState()
    val paging = pagingOf(s.page?.items, s.loading, s.error)
    LoadMoreNearEnd(list, paging) { c.loadReceipts(more = true) }
    var hidden by rememberSaveable { mutableStateOf(false) }
    val (res, refresh) = pulled(s.page, s.loading, s.error) { c.loadReceipts() }
    HeroFrame(
        "Receipts", res, refresh, state = list,
        header = {
            SearchField(s.search, { c.receiptFilter(search = it) }, "Receipt no. or student")
            Selector(listOf("Today", "This month"), s.range, { c.receiptFilter(range = it) })
        },
        hero = { p ->
            val count = p?.totals?.let { t -> "%,d %s".format(t.count, if (t.count == 1) "receipt" else "receipts") + if (t.discount > 0 && !hidden) ", ${Formats.money(t.discount)} discount" else "" }
            HeroAmount(if (s.range == 0) "Received today" else "Received this month", p?.totals?.amount, hidden, { hidden = it }, below = count ?: "")
        },
        empty = { s.rows.isEmpty() && !s.loading },
        emptyContent = { NothingHere(TkIcons.Document, "No receipts", if (s.search.isBlank()) "Nothing received in this period yet." else "Nothing matches “${s.search}”.") },
    ) {
        cardRows(s.rows, "receipt", { it.id }, padding = PaddingValues(0.dp), between = 0.dp, divider = { ListDivider() }) { r -> ReceiptRow(r) { onOpen(r.id) } }
        showMore(paging, minHeight = 48.dp) { c.loadReceipts(more = true) }
    }
}

@Composable
private fun ReceiptRow(r: PaymentRow, onOpen: () -> Unit) {
    val reversed = r.status == "reversed"
    val amount = remember(r.amount) { Formats.money(r.amount) }
    // No year: the list only ever shows today or this month.
    val line = remember(r) { listOfNotNull(r.receiptNo, listOfNotNull(r.method, r.paidOn?.let { Formats.dayMonth(it) }).joinToString(", ").ifBlank { null }).joinToString("\n") }
    ListRow(r.student?.name ?: "—", text = line, picture = { Avatar(r.student?.name ?: "?") }, onClick = onOpen) {
        Column(horizontalAlignment = rowEnd()) {
            MoneyText(amount, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, textDecoration = if (reversed) TextDecoration.LineThrough else null), color = if (reversed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            if (reversed) Pill("Reversed", PillTone.Bad)
        }
    }
}

/* ------------------------------------------------------------ One receipt */

/** What the school sent about a receipt; what it did not send is not on it. */
@Immutable
data class ReceiptView(
    val group: String,
    val student: String?,
    val admissionNo: String?,
    val amount: Double,
    val discount: Double,
    val method: String?,
    val reference: String?,
    val paidOn: String?,
    val by: String? = null,
    val reversed: Boolean = false,
    val reverseReason: String? = null,
    val balance: Double? = null,
    val pdfUrl: String? = null,
)

/** One receipt as on paper, and what can be done with it. Opens over the list, or over "Fee received". */
@Composable
fun ReceiptPage(r: ReceiptView, schoolName: String?, c: FeeActions, onRemind: (() -> Unit)? = null, onReverse: (() -> Unit)? = null) = LargeTitlePage("Receipt") {
    part("receipt") {
        TCard(padding = PaddingValues(horizontal = 18.dp, vertical = 16.dp), spacing = 0.dp) {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Received from", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(r.student ?: "—", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                MoneyText(
                    Formats.money(r.amount), Modifier.padding(top = 6.dp), color = if (r.reversed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp, lineHeight = 42.sp, textDecoration = if (r.reversed) TextDecoration.LineThrough else null).titleScaled(1.3f),
                )
                if (r.reversed) Pill("Reversed" + (r.reverseReason?.let { ": $it" } ?: ""), PillTone.Bad, Modifier.padding(top = 4.dp))
            }
            DashedLine()
            Column(Modifier.padding(top = 8.dp)) {
                Fact("Receipt no.", r.group)
                r.admissionNo?.let { Fact("Admission no.", it) }
                r.method?.let { Fact("Paid by", it) }
                r.reference?.let { Fact("Transaction ID", it) }
                r.paidOn?.let { Fact("Date", Formats.date(it)) }
                if (r.discount > 0) Fact("Discount", Formats.money(r.discount))
                r.balance?.let { Fact("Still due", if (it > 0) Formats.money(it) else "Nothing") }
                r.by?.let { Fact("Received by", it) }
                schoolName?.let { Fact("School", it) }
            }
        }
    }
    part("buttons") {
        val big = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (r.pdfUrl != null) {
                Button(onClick = { c.shareReceipt(r.group, r.pdfUrl, "Fee receipt ${r.group}") }, modifier = big) { Labelled(TkIcons.Share, "Share receipt") }
                SoftButton(onClick = { c.openReceipt(r.group, r.pdfUrl) }, modifier = big) { Labelled(TkIcons.Document, "Open or print") }
            }
            if (onRemind != null) SoftButton(onClick = onRemind, modifier = big) { Labelled(TkIcons.Chat, "Remind parent on WhatsApp") }
            if (onReverse != null) TextButton(onClick = onReverse, modifier = big) { Text("Reverse receipt", color = LocalTaleemColors.current.danger) }
        }
    }
}

@Composable
private fun Labelled(icon: ImageVector, text: String) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Icon(icon, null, Modifier.size(20.dp))
    Text(text)
}

/** "Paid by   Cash". A long value goes on more lines, at its own side; with large text it stands below the name. */
@Composable
internal fun Fact(name: String, value: String) {
    val line = Modifier.fillMaxWidth().padding(vertical = 7.dp).semantics(mergeDescendants = true) { }
    val label = @Composable { Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    val style = MaterialTheme.typography.titleSmall
    val money = value.startsWith("Rs")
    if (LocalDensity.current.fontScale > 1.4f) BothEnds(line, label) { if (money) MoneyText(value, style = style) else Text(value, Modifier.wholeWords(), style = style) }
    else Row(line, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        label()
        if (money) Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { MoneyText(value, style = style) }
        else Text(value, Modifier.weight(1f), style = style, textAlign = TextAlign.End)
    }
}

@Composable
private fun DashedLine() {
    val dash = LocalTaleemColors.current.dash
    Box(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 1.dp).drawBehind {
        drawLine(dash, Offset.Zero, Offset(size.width, 0f), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())))
    })
}

/** Asks for a reason before something is taken back. */
@Composable
internal fun ReasonBox(title: String, message: String, confirm: String, error: String?, busy: Boolean, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var reason by rememberSaveable { mutableStateOf("") }
    ConfirmBox(title, message, confirm, onConfirm = { onConfirm(reason) }, onDismiss = onDismiss, busy = busy, enabled = reason.isNotBlank()) {
        TextInput(reason, { reason = it.take(255) }, "Reason *", error = error)
    }
}
