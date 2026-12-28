package store.taleemerp.app.ui.office

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.admin.Fact
import store.taleemerp.app.ui.admin.pagingOf
import store.taleemerp.app.ui.admin.pulled
import store.taleemerp.app.ui.parent.HeroFrame
import store.taleemerp.app.ui.parent.LoadMoreNearEnd
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.showMore
import store.taleemerp.app.ui.school.DateButton
import store.taleemerp.app.ui.teacher.Picker
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.FormPage
import store.taleemerp.core.designsystem.HeroAmount
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.Meter
import store.taleemerp.core.designsystem.MoneyText
import store.taleemerp.core.designsystem.PageWithBar
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RoundIconButton
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SearchField
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.Selector
import store.taleemerp.core.designsystem.SkeletonForm
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.rowEnd
import store.taleemerp.core.util.Formats

/* ------------------------------------------------------------ Invoices */

private fun InvoiceRow.pill(): Pair<String, PillTone>? = when {
    status == "paid" -> "Paid" to PillTone.Good
    status == "cancelled" -> "Cancelled" to PillTone.Muted
    overdue -> "Overdue" to PillTone.Bad
    status == "partial" -> "Part paid" to PillTone.Warn
    else -> null
}

/** Every fee invoice: what is still to come, found by student or class. A tap opens it. */
@Composable
fun InvoicesScreen(s: InvoicesState, onLoad: (more: Boolean) -> Unit, onSearch: (String) -> Unit, onStatus: (Int) -> Unit, onClass: (Long?) -> Unit, onOpen: (InvoiceRow) -> Unit) {
    val list = rememberLazyListState()
    val paging = pagingOf(s.page?.items, s.loading, s.error)
    LoadMoreNearEnd(list, paging) { onLoad(true) }
    var hidden by rememberSaveable { mutableStateOf(false) }
    val (res, refresh) = pulled(s.page, s.loading, s.error) { onLoad(false) }
    HeroFrame(
        "Invoices", res, refresh, state = list,
        header = {
            SearchField(s.search, onSearch, "Student, admission or invoice no.")
            Selector(listOf("Unpaid", "Overdue", "Paid"), s.status, onStatus)
            val classes = s.page?.classes.orEmpty()
            if (classes.size > 1) Picker("Class", listOf(Pair<Long?, String>(null, "All classes")) + classes.map { Pair<Long?, String>(it.id, it.name) }, s.classId, onSelect = onClass)
        },
        hero = { p ->
            val sums = p?.summary
            HeroAmount(
                when (s.status) { 1 -> "Overdue"; 2 -> "Paid"; else -> "Still to come" }, if (s.status == 2) sums?.paid else sums?.balance, hidden, { hidden = it },
                below = sums?.let { "%,d %s".format(java.util.Locale.US, it.count, if (it.count == 1) "invoice" else "invoices") } ?: " ",
            )
        },
        empty = { s.rows.isEmpty() && !s.loading },
        emptyContent = { NothingHere(TkIcons.Document, "No invoices", if (s.search.isBlank()) "There are none of this kind." else "Nothing was found for \"${s.search}\".") },
    ) {
        cardRows(s.rows, "invoice", { it.id }, padding = PaddingValues(0.dp), between = 0.dp, divider = { ListDivider() }) { r ->
            ListRow(
                r.student?.name ?: r.invoiceNo, picture = { Avatar(r.student?.name ?: "?") }, onClick = { onOpen(r) },
                text = listOfNotNull(r.className.ifBlank { null }, r.title, r.dueDate?.let { "due " + Formats.dateShort(it) }).joinToString(", "),
            ) {
                Column(horizontalAlignment = rowEnd()) {
                    MoneyText(Formats.money(if (r.status == "paid") r.paid else r.balance), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                    r.pill()?.let { (text, tone) -> Pill(text, tone) }
                }
            }
        }
        showMore(paging, minHeight = 48.dp) { onLoad(true) }
    }
}

/** One invoice: what it is for, what was paid, and what can be done about it. */
@Composable
fun InvoiceScreen(r: InvoiceRow, res: Resource<InvoicePage>, onRefresh: () -> Unit, onCollect: ((Long) -> Unit)?) {
    val student = r.student
    val due = r.balance > 0 && r.status != "cancelled"
    PageWithBar(if (due && onCollect != null && student != null) ({ PrimaryButton("Collect ${Formats.plain(Formats.money(r.balance))}", { onCollect(student.id) }, Modifier.weight(1f)) }) else null) {
        TitleFrame("Invoice", res, onRefresh, header = {
            TCard(padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp), spacing = 0.dp) {
                Text(student?.name ?: "—", style = MaterialTheme.typography.titleMedium)
                Text(listOfNotNull(r.className.ifBlank { null }, student?.admissionNo).joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MoneyText(Formats.money(if (due) r.balance else r.total), Modifier.padding(top = 10.dp), style = MaterialTheme.typography.headlineLarge)
                Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) { r.pill()?.let { (text, tone) -> Pill(text, tone) } ?: Pill("Not paid yet", PillTone.Warn) }
                Fact("Invoice no.", r.invoiceNo)
                r.title?.let { Fact("For", it) }
                r.dueDate?.let { Fact("Due", Formats.date(it)) }
                if (r.paid > 0) Fact("Paid so far", Formats.money(r.paid))
            }
        }) { p ->
            p.invoice.cancelReason?.let { why -> part("cancelled") { ErrorNote("Cancelled: $why") } }
            if (p.invoice.items.isNotEmpty()) part("items") {
                SectionHeader("What it is for")
                TCard(padding = PaddingValues(horizontal = 18.dp, vertical = 8.dp), spacing = 0.dp) {
                    p.invoice.items.forEach { i -> Fact(i.description, Formats.money(i.amount)) }
                    if (p.invoice.discount > 0) Fact("Discount", "−" + Formats.money(p.invoice.discount))
                    if (p.invoice.lateFee > 0) Fact("Late fee", Formats.money(p.invoice.lateFee))
                    Fact("Total", Formats.money(r.total))
                }
            }
            if (p.payments.isNotEmpty()) part("payments") {
                SectionHeader("Payments")
                TCard(padding = RowsPadding, spacing = 0.dp) {
                    p.payments.forEachIndexed { i, x ->
                        if (i > 0) ListDivider()
                        ListRow(x.receiptNo ?: "Receipt", text = x.paidOn?.let { Formats.date(it) }, picture = { IconTile(TkIcons.Cash) }) { MoneyText(Formats.money(x.amount), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)) }
                    }
                }
            }
        }
    }
}

/* ------------------------------------------------------------ Generate fees */

/** The monthly fee for everybody or for one class. Whoever has this month's fee already is skipped by the school. */
@Composable
fun GenerateFeesScreen(s: GenerateState, onShift: (Int) -> Unit, onChange: ((GenerateState) -> GenerateState) -> Unit, onMake: () -> Unit, onRetry: () -> Unit, onWebsite: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }
    val page = s.page
    val month = remember(s.period) { if (s.period.isBlank()) "" else Formats.month(s.period) }
    val who = page?.classes?.firstOrNull { it.id == s.classId }?.name
    val running = s.run?.finished == false
    val ready = page?.session != null
    FormPage("Generate fees", bar = if (!ready) null else ({
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            s.save.error?.let { ErrorNote(it) }
            PrimaryButton("Make the fee of $month", { asking = true }, Modifier.fillMaxWidth(), loading = s.save.busy, enabled = !s.save.busy && !running)
        }
    })) {
        when {
            page == null && s.error != null -> { ErrorNote(s.error); PrimaryButton("Try again", onRetry) }
            page == null -> SkeletonForm()
            page.session == null -> NothingHere(TkIcons.Calendar, "No current session", "Set up this year's session on the website first.")
            else -> {
                s.run?.let { Result(it, s.message) }
                TCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        RoundIconButton(TkIcons.Back, "Previous month", { onShift(-1) })
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(month, style = MaterialTheme.typography.titleLarge)
                            val made = page.made(s.period)
                            Text(if (made > 0) "$made ${if (made == 1) "student has" else "students have"} it already" else "Not made yet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RoundIconButton(TkIcons.Forward, "Next month", { onShift(1) })
                    }
                }
                TCard(spacing = 14.dp) {
                    Picker("For", listOf(Pair<Long?, String>(null, "The whole school")) + page.classes.map { Pair<Long?, String>(it.id, it.name) }, s.classId, enabled = !s.save.busy) { id -> onChange { it.copy(classId = id) } }
                    DateButton("Last day to pay", s.dueDate) { v -> onChange { it.copy(dueDate = v) } }
                    s.errors["due_date"]?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
                Text("Each student gets the monthly fee from his own fee plan. Whoever has this month's fee already is skipped.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OnTheWebsite("Other fees (exam, books, one student)", onWebsite)
            }
        }
    }
    if (asking) ConfirmBox(
        "Make the fee of $month?", "For ${who ?: "the whole school"}. Last day to pay: ${Formats.date(s.dueDate)}.", "Make fees",
        onConfirm = { asking = false; onMake() }, onDismiss = { asking = false }, danger = false,
    )
}

@Composable
private fun Result(run: FeeRun, message: String?) = TCard(padding = RowsPadding, spacing = 0.dp) {
    ListRow(
        when { run.status == "failed" -> "It stopped halfway"; run.finished -> if (run.created == 1) "1 invoice made" else "${run.created} invoices made"; else -> "Making invoices…" },
        text = when {
            run.status == "failed" -> "Make it again: what is there already is skipped."
            run.finished -> if (run.skipped > 0) "${run.skipped} skipped: made before, or nothing to charge." else "Everybody has it now."
            else -> message ?: "You can leave this page; it goes on."
        },
        picture = { IconTile(if (run.status == "failed") TkIcons.Alert else if (run.finished) TkIcons.Done else TkIcons.Clock, accent = if (run.status == "failed") Accent.Red else Accent.Green) },
        under = if (!run.finished && run.total > 0) ({ Meter(run.processed.toFloat() / run.total, Modifier.padding(top = 8.dp)) }) else null,
    )
}
