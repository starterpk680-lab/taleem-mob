package store.taleemerp.app.ui.parent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.MoneyText
import store.taleemerp.core.designsystem.MoneyTotal
import store.taleemerp.core.designsystem.OpenedPart
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.titleScaled
import store.taleemerp.core.designsystem.wholeWords
import store.taleemerp.core.network.FeeTotals
import store.taleemerp.core.network.FeesPage
import store.taleemerp.core.network.Invoice
import store.taleemerp.core.util.Formats

/**
 * What is due for the child, what is paid. How to pay and sending a payment slip are not drawn: the
 * school's website has neither.
 */
@Composable
fun FeesScreen(res: Resource<FeesPage>, onRefresh: () -> Unit, header: @Composable () -> Unit, name: String? = null) {
    HeroFrame(
        "Fees", res, onRefresh,
        hero = { f ->
            header()
            Column(Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 92.dp)) { f?.let { Due(it.totals, name) } }
        },
    ) { f ->
        val open = f.invoices.filter { it.balance > 0 }
        val paid = f.invoices.filter { it.balance <= 0 }
        if (f.invoices.isEmpty() && f.receipts.isEmpty()) part("none", gap = 0.dp) { NothingHere(TkIcons.Wallet, "No fees yet", "Fee vouchers and payments appear here.") }
        cardRows(open, "voucher", { it.id }, gap = 0.dp, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { InvoiceRow(it) }
        if (f.receipts.isNotEmpty()) part("receipts-title", gap = if (open.isEmpty()) 0.dp else 14.dp) { SectionHeader("Paid before") }
        cardRows(f.receipts, "receipt", { it.group }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { r ->
            // Families look for the day; the receipt number is there for the office.
            ListRow(r.paidOn?.let { Formats.date(it) } ?: r.receiptNo, text = listOfNotNull(r.method, r.receiptNo.takeIf { r.paidOn != null }).joinToString(", "), picture = { IconTile(TkIcons.Tick) }) { Amount(r.amount) }
        }
        if (paid.isNotEmpty()) part("vouchers-title") { SectionHeader("Paid vouchers") }
        cardRows(paid, "paid", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { InvoiceRow(it) }
    }
}

@Composable
private fun Due(t: FeeTotals, name: String?) {
    val style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp, lineHeight = 42.sp).titleScaled(1.3f)
    if (t.balance > 0) {
        Text(if (name != null) "Due for ${firstName(name)}" else "Due", style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted)
        MoneyTotal(t.balance, style = style, color = Color.White)
        when {
            t.overdue > 0 && t.overdue < t.balance -> Text("${Formats.money(t.overdue)} of it is late", Modifier.wholeWords(), style = MaterialTheme.typography.bodySmall, color = Tk.HeroRed)
            t.overdue > 0 -> Text(if (t.nextDue != null) "Was due ${Formats.date(t.nextDue)}" else "Late", style = MaterialTheme.typography.bodySmall, color = Tk.HeroRed)
            t.nextDue != null -> Text("Until ${Formats.date(t.nextDue)}", style = MaterialTheme.typography.bodySmall, color = Tk.FillGold)
        }
    } else {
        Text(if (name != null) "Fees of ${firstName(name)}" else "Fees", style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted)
        Text("Nothing is due", style = style, color = Color.White)
        t.lastPaid?.let { Text("Last paid ${Formats.money(it.amount)}" + (it.paidOn?.let { d -> " on ${Formats.date(d)}" } ?: ""), Modifier.wholeWords(), style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted) }
    }
}

@Composable
private fun Amount(amount: Double) = MoneyText(remember(amount) { Formats.money(amount) }, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))

/** One voucher; a tap shows what it is made of. */
@Composable
private fun InvoiceRow(i: Invoice) {
    var open by rememberSaveable(i.id) { mutableStateOf(false) }
    val done = i.balance <= 0
    val late = i.status == "overdue"
    Column {
        ListRow(
            i.title ?: i.invoiceNo, onClick = { open = !open },
            text = i.dueDate?.let { if (late) "Due since ${Formats.date(it)}" else if (done) "Was due ${Formats.date(it)}" else "Due ${Formats.date(it)}" },
            picture = { IconTile(if (done) TkIcons.Tick else TkIcons.Wallet, accent = if (late) Accent.Red else if (done) Accent.Green else Accent.Gold) },
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Amount(if (done) i.total else i.balance)
                when {
                    done -> {}
                    late -> Pill("Late", PillTone.Bad)
                    i.paid > 0 -> Pill("Part paid", PillTone.Warn)
                }
            }
        }
        OpenedPart(open) {
            Column(Modifier.fillMaxWidth().padding(start = 74.dp, end = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                i.items.forEach { Line(it.name, it.amount) }
                if (i.paid > 0) { Line("Total", i.total); Line("Paid", i.paid); if (!done) Line("Still to pay", i.balance) }
                Text("Voucher ${i.invoiceNo}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Line(name: String, amount: Double) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
    MoneyText(Formats.money(amount), style = MaterialTheme.typography.bodyMedium)
}
