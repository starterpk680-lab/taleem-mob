package store.taleemerp.app.ui.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.motion.OpenOver
import store.taleemerp.app.ui.parent.HeroFrame
import store.taleemerp.app.ui.parent.LoadMoreNearEnd
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.showMore
import store.taleemerp.app.ui.school.DateButton
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.ChipRow
import store.taleemerp.core.designsystem.FieldLabel
import store.taleemerp.core.designsystem.FormPage
import store.taleemerp.core.designsystem.HeroAmount
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.MoneyText
import store.taleemerp.core.designsystem.PageWithBar
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.Selector
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TextInput
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.rowEnd
import store.taleemerp.core.network.ExpenseRow
import store.taleemerp.core.network.ExpensesPage
import store.taleemerp.core.util.Formats

@Composable
fun ExpensesScreen(s: ExpensesState, c: FeeActions) {
    OpenOver(s.adding, onBack = c::cancelExpense, Modifier.fillMaxSize(), name = "add-expense", under = { ExpensesList(s, c) }) { ExpenseForm(it, s.page, c) }
    s.rejecting?.let { row -> ReasonBox("Reject this expense?", "${row.category ?: "Expense"}, ${Formats.money(row.amount)}", "Reject", null, false, { c.decide(row, false, it) }, { c.askReject(null) }) }
}

/** What was spent this month or last month. Expenses that wait for approval are approved or rejected here. */
@Composable
private fun ExpensesList(s: ExpensesState, c: FeeActions) {
    val list = rememberLazyListState()
    val paging = pagingOf(s.page?.items, s.loading, s.error)
    LoadMoreNearEnd(list, paging) { c.loadExpenses(more = true) }
    var hidden by rememberSaveable { mutableStateOf(false) }
    val (res, refresh) = pulled(s.page, s.loading, s.error) { c.loadExpenses() }
    val add: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = if (s.page?.can?.create == true) ({ PrimaryButton("Add expense", c::startExpense, Modifier.weight(1f)) }) else null
    PageWithBar(add) {
        HeroFrame(
            "Expenses", res, refresh, state = list,
            header = { Selector(listOf("This month", "Last month"), s.range, { c.loadExpenses(range = it) }) },
            hero = { p ->
                val waits = p?.totals?.pending ?: 0.0
                HeroAmount(if (s.range == 0) "Spent this month" else "Spent last month", p?.totals?.approved, hidden, { hidden = it }, below = if (waits > 0 && !hidden) "${Formats.money(waits)} waits for approval" else null, belowColor = Tk.FillGold)
            },
            empty = { s.rows.isEmpty() && !s.loading },
            emptyContent = { NothingHere(TkIcons.Cash, "No expenses", "Nothing recorded in this period.") },
        ) { p ->
            if (p.byCategory.size > 1 && !hidden) {
                part("categories") {
                    SectionHeader("Where it went")
                    TCard(spacing = 0.dp) { p.byCategory.take(6).forEach { t -> Fact(t.name, Formats.money(t.total)) } }
                }
                part("latest") { SectionHeader("Latest") }
            }
            cardRows(s.rows, "expense", { it.id }, padding = PaddingValues(0.dp), between = 0.dp, divider = { ListDivider() }) { x -> ExpenseRowView(x, p.can.approve, c) }
            showMore(paging, minHeight = 48.dp) { c.loadExpenses(more = true) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpenseRowView(x: ExpenseRow, canApprove: Boolean, c: FeeActions) {
    val amount = remember(x.amount) { Formats.money(x.amount) }
    val line = remember(x) { listOfNotNull(listOfNotNull(x.payee, x.spentOn?.let { Formats.dayMonth(it) }).joinToString(", ").ifBlank { null }, x.description, x.by?.let { "Added by $it" }).joinToString("\n") }
    Column {
        ListRow(x.category ?: "Expense", text = line, picture = { IconTile(TkIcons.Cash, accent = when (x.status) { "pending" -> Accent.Gold; "rejected" -> Accent.Red; else -> Accent.Green }) }) {
            Column(horizontalAlignment = rowEnd()) {
                MoneyText(amount, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                when (x.status) { "pending" -> Pill("Waiting", PillTone.Warn); "rejected" -> Pill("Rejected", PillTone.Bad) }
            }
        }
        if (x.status == "pending" && canApprove) FlowRow(Modifier.padding(start = 74.dp, end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton(onClick = { c.decide(x, true) }, modifier = Modifier.heightIn(min = 44.dp)) { Text("Approve") }
            TextButton(onClick = { c.askReject(x) }, modifier = Modifier.heightIn(min = 44.dp)) { Text("Reject", color = LocalTaleemColors.current.danger) }
        }
    }
}

@Composable
private fun ExpenseForm(d: ExpenseDraft, page: ExpensesPage?, c: FeeActions) {
    val col = LocalTaleemColors.current
    var cameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = cameraPath; cameraPath = null
        if (path != null) { if (ok) c.billFromCamera(java.io.File(path)) else store.taleemerp.app.Discard.file(java.io.File(path)) }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(c::billFromGallery) }
    FormPage("Add expense", bar = {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            d.error?.let { Text(it, Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            PrimaryButton("Save expense", c::saveExpense, Modifier.fillMaxWidth(), loading = d.busy, enabled = !d.busy)
        }
    }) {
        if (page?.approval == true && !page.can.approve) Text("It is counted when somebody has approved it.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = col.subtle)
        TCard(padding = PaddingValues(14.dp), spacing = 10.dp) {
            FieldLabel("What was it for? *")
            val cats = page?.categories.orEmpty().filter { it.isActive }
            ChipRow(cats.map { it.id }, d.categoryId, { id -> cats.first { it.id == id }.name }, { id -> c.editExpense { it.copy(categoryId = id, errors = it.errors - "category_id") } })
            (d.errors["category_id"])?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            TextInput(d.amount, { v -> c.editExpense { it.copy(amount = v.filter { ch -> ch.isDigit() || ch == '.' }.take(10), errors = it.errors - "amount") } }, "Amount *", prefix = "Rs", error = d.errors["amount"], keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            DateButton("Spent on", d.spentOn) { v -> c.editExpense { it.copy(spentOn = v) } }
            d.errors["spent_on"]?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            val methods = page?.methods.orEmpty().ifEmpty { mapOf("cash" to "Cash") }
            FieldLabel("Paid by")
            val keys = methods.keys.toList()
            Selector(keys.map { shortMethod(it, methods.getValue(it)) }, keys.indexOf(d.method), { i -> c.editExpense { it.copy(method = keys[i]) } }, wrap = true)
            TextInput(d.payee, { v -> c.editExpense { it.copy(payee = v.take(120)) } }, "Paid to (optional)", placeholder = "Shop or person", error = d.errors["payee"])
            TextInput(d.description, { v -> c.editExpense { it.copy(description = v.take(500)) } }, "Details (optional)", singleLine = false, error = d.errors["description"])
        }
        TCard(padding = PaddingValues(14.dp), spacing = 10.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(TkIcons.Clip, null, tint = col.subtle)
                Text(if (d.bill != null) "Bill photo added" else "Photo of the bill (optional)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
            SoftButton(onClick = { c.billCameraTarget()?.let { (f, u) -> cameraPath = f.absolutePath; camera.launch(u) } }, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
                Icon(TkIcons.Camera, null, Modifier.size(16.dp)); Text("  Take photo")
            }
            SoftButton(onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) { Text("From gallery") }
            d.errors["attachment"]?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
