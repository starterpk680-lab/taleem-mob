package store.taleemerp.app.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import store.taleemerp.app.ui.motion.LocalCovered
import store.taleemerp.app.ui.motion.OpenOver
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.school.DateButton
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.FormPage
import store.taleemerp.core.designsystem.GroupLabel
import store.taleemerp.core.designsystem.Keypad
import store.taleemerp.core.designsystem.LargeTitlePage
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.MoneyText
import store.taleemerp.core.designsystem.PaidPage
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RoundIconButton
import store.taleemerp.core.designsystem.RowDivider
import store.taleemerp.core.designsystem.SearchField
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.Selector
import store.taleemerp.core.designsystem.Skeleton
import store.taleemerp.core.designsystem.SkeletonList
import store.taleemerp.core.designsystem.SlideToConfirm
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TextInput
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.titleScaled
import store.taleemerp.core.designsystem.wholeWords
import store.taleemerp.core.network.CollectPage
import store.taleemerp.core.network.CollectedReceipt
import store.taleemerp.core.util.Formats

/**
 * Collect fee: find the student, type the amount, slide to receive. "Fee received" comes only when
 * the school has confirmed the payment. [onBack] leaves for the screen Collect fee was opened from.
 */
@Composable
fun CollectFeeScreen(s: CollectState, c: FeeActions, onOpenUrl: (String) -> Unit, onBack: () -> Unit, schoolName: String? = null) {
    var receiptOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(s.done == null) { if (s.done == null) receiptOpen = false }
    OpenOver(s.done?.takeIf { receiptOpen }, onBack = { receiptOpen = false }, Modifier.fillMaxSize(), name = "new-receipt", under = {
        Box(Modifier.fillMaxSize()) {
            if (s.direct && s.studentId != null) CollectForm(s, c)
            // While a payment is on its way, Back leaves the whole screen; the answer comes as a message.
            else OpenOver(s.takeIf { it.studentId != null }, onBack = { if (s.busy) onBack() else c.changeStudent() }, Modifier.fillMaxSize(), name = "collect-form", under = { FindStudent(s, c) }) { CollectForm(it, c) }
            s.done?.let { r ->
                BackHandler(enabled = !LocalCovered.current, onBack = onBack)
                Received(r, s.doneMethod, onReceipt = { receiptOpen = true }, onAnother = c::collectAnother, onDone = onBack)
            }
        }
    }) { r ->
        ReceiptPage(
            ReceiptView(r.group, r.student, null, r.amount, r.discount, s.doneMethod, s.doneReference, r.paidOn, balance = r.balance, pdfUrl = r.pdfUrl), schoolName, c,
            onRemind = s.doneStudentId?.takeIf { r.balance > 0 }?.let { id -> { c.remind(id, onOpenUrl) } },
        )
    }
}

@Composable
private fun FindStudent(s: CollectState, c: FeeActions) {
    val recent = s.home?.recent.orEmpty()
    LargeTitlePage("Collect fee") {
        part("search", rises = false) {
            SearchField(s.query, c::search, "Name, admission no. or phone")
            if (s.searching && s.results.isEmpty()) SkeletonList(rows = 4, summary = false, sidePadding = 0.dp)
            else if (s.query.trim().length >= 2 && s.results.isEmpty()) Text("No student found for “${s.query.trim()}”.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
        cardRows(s.results, "student", { it.id }, padding = PaddingValues(0.dp), between = 0.dp, divider = { ListDivider() }) { st ->
            ListRow(
                st.name, text = listOfNotNull(listOfNotNull(st.className, st.admissionNo).joinToString(" · ").ifBlank { null }, st.fatherName).joinToString("\n"),
                picture = { Avatar(st.name) }, onClick = { c.pick(st.id) },
            ) { if (st.balance > 0) Pill(Formats.money(st.balance), PillTone.Bad) else Pill("Paid", PillTone.Good) }
        }
        if (s.query.isBlank() && recent.isNotEmpty()) {
            part("recent-title") { SectionHeader("You received") }
            cardRows(recent, "recent", { it.receiptNo }, padding = PaddingValues(0.dp), between = 0.dp, divider = { ListDivider() }) { r ->
                val gone = r.status == "reversed"
                ListRow(r.student ?: "—", text = listOfNotNull(r.receiptNo, r.at?.let { Formats.ago(Formats.isoMillis(it)) }, "reversed".takeIf { gone }).joinToString(" · "), picture = { Avatar(r.student ?: "?") }) {
                    MoneyText(Formats.money(r.amount), color = if (gone) MaterialTheme.colorScheme.onSurfaceVariant else LocalTaleemColors.current.success, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold, textDecoration = if (gone) TextDecoration.LineThrough else null))
                }
            }
        }
    }
}

@Composable
private fun CollectForm(s: CollectState, c: FeeActions) {
    val p = s.page
    val owes = s.invoices.isNotEmpty()
    FormPage(
        "Collect fee",
        action = { RoundIconButton(TkIcons.Search, "Another student", c::changeStudent) },
        bar = if (!owes) null else ({
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Why it cannot be sent stands next to the control: the amount may be scrolled away.
                (s.error ?: if (s.over > 0) "Only ${Formats.money(s.due - s.discount)} is due." else null)?.let { Text(it, Modifier.padding(horizontal = 4.dp).wholeWords(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                val amount = Formats.money(s.total)
                SlideToConfirm(
                    if (s.total > 0) "Slide to receive $amount" else if (s.discount > 0) "Slide to give the discount" else "Slide to receive", c::receive,
                    sending = s.busy || s.done != null, enabled = s.over <= 0 && (s.total > 0 || s.discount > 0), button = if (s.total > 0) "Receive $amount" else "Receive",
                )
            }
        }),
    ) {
        when {
            p == null && s.loadError == null -> listOf(150.dp, 48.dp, 230.dp).forEach { Skeleton(Modifier.fillMaxWidth().height(it)) }
            p == null -> EmptyState(TkIcons.Cash, "Couldn't open this student's fees", s.loadError ?: "Check the internet connection.", Modifier.padding(top = 24.dp), action = { PrimaryButton("Try again", { s.studentId?.let(c::pick) }, Modifier.padding(horizontal = 24.dp)) })
            !owes -> {
                s.error?.let { Text(it, Modifier.wholeWords(), style = MaterialTheme.typography.bodyMedium) }
                EmptyState(TkIcons.Done, "Nothing is due", "All fees of ${names(p.family.map { it.name })} are paid.", Modifier.padding(top = 24.dp))
            }
            else -> {
                Amount(s, p, c)
                val methods = p.methods.ifEmpty { mapOf("cash" to "Cash") }
                val keys = methods.keys.toList()
                Selector(keys.map { shortMethod(it, methods.getValue(it)) }, keys.indexOf(s.method), { i -> c.edit { it.copy(method = keys[i], errors = it.errors - "reference") } }, wrap = true)
                if (s.method in METHODS_WITH_REFERENCE) TextInput(s.reference, { v -> c.edit { it.copy(reference = v.take(80), errors = it.errors - "reference") } }, if (s.method == "cheque") "Cheque number *" else "Transaction ID *", error = s.errors["reference"])
                Keypad(c::key, enabled = !s.busy, keyHeight = if (LocalConfiguration.current.screenHeightDp < 700) 46.dp else 54.dp)
                WhatItPays(s, p, c)
                TCard(spacing = 10.dp) {
                    DateButton("Received on", s.paidOn) { v -> c.edit { it.copy(paidOn = v, errors = it.errors - "paid_on") } }
                    s.errors["paid_on"]?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    TextInput(s.note, { v -> c.edit { it.copy(note = v.take(255)) } }, "Note (optional)")
                }
            }
        }
    }
}

/** "Ahmed Raza", "Ahmed and Fatima", "3 children". */
private fun names(all: List<String>): String = when (all.size) {
    0 -> "this student"
    1 -> all[0]
    2 -> all.joinToString(" and ") { it.substringBefore(' ') }
    else -> "${all.size} children"
}

/** Who the payment is for, and how much. A child of the family is left out, or taken in again, with a tap. */
@Composable
private fun Amount(s: CollectState, p: CollectPage, c: FeeActions) = Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    val children = p.family.filter { it.invoices.isNotEmpty() }
    val colors = LocalTaleemColors.current
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        children.forEach { child ->
            val on = child.id !in s.without
            Column(
                Modifier.clip(RoundedCornerShape(18.dp)).then(if (children.size > 1) Modifier.toggleable(on, role = Role.Checkbox) { c.child(child.id) } else Modifier).width(76.dp).padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(Modifier.border(2.5.dp, if (on) colors.button else Color.Transparent, CircleShape).padding(5.dp)) { Avatar(child.name, 52.dp) }
                if (children.size > 1) Text(child.name.substringBefore(' '), Modifier.wholeWords(), style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp).titleScaled(1.3f), color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
    val paying = children.filter { it.id !in s.without }
    Text("Amount for " + names(paying.map { it.name }), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    MoneyText(Formats.money(s.total), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 44.sp, lineHeight = 52.sp).titleScaled(1.3f), color = if (s.over > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
    val open = s.due - s.discount
    val left = open - s.total
    Text(
        when {
            s.over > 0 -> "${Formats.money(s.over)} more than is due"
            left < 0.005 -> "Everything that is due" + if (s.discount > 0) ", with ${Formats.money(s.discount)} discount" else ""
            s.total > 0 -> "${Formats.money(left)} stays due"
            else -> "${Formats.money(open)} is due"
        },
        Modifier.wholeWords(), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
        color = if (s.over > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** How the amount is spread over the invoices of each child; every one can be changed. */
@Composable
private fun WhatItPays(s: CollectState, p: CollectPage, c: FeeActions) {
    val col = LocalTaleemColors.current
    val number = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    SectionHeader("What it pays")
    p.family.forEach { child ->
        if (child.invoices.isEmpty()) return@forEach
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (p.family.size > 1) GroupLabel(listOfNotNull(child.name, child.className).joinToString(", "), Modifier.padding(start = 4.dp))
            TCard(padding = PaddingValues(14.dp), spacing = 12.dp) {
                child.invoices.forEachIndexed { i, inv ->
                    if (i > 0) RowDivider()
                    val what: @Composable (Modifier) -> Unit = { m ->
                        Column(m) {
                            Text(inv.title ?: inv.invoiceNo ?: "Invoice", Modifier.wholeWords(), style = MaterialTheme.typography.titleMedium)
                            Text(
                                Formats.money(inv.balance) + " due" + (inv.dueDate?.let { ", " + (if (inv.overdue) "since " else "by ") + Formats.dateShort(it) } ?: ""),
                                Modifier.wholeWords(), style = MaterialTheme.typography.bodySmall, color = if (inv.overdue) col.danger else col.subtle,
                            )
                        }
                    }
                    val amount: @Composable (Modifier) -> Unit = { m ->
                        TextInput(s.lines[inv.id]?.amount.orEmpty(), { v -> c.line(inv.id, amount = v) }, "", m, prefix = "Rs", error = s.errors["lines.${inv.id}"], keyboardOptions = number)
                    }
                    if (LocalDensity.current.fontScale > 1.4f) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { what(Modifier); amount(Modifier.fillMaxWidth()) }
                    else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { what(Modifier.weight(1f)); amount(Modifier.weight(0.9f)) }
                    if (s.showDiscount) TextInput(s.lines[inv.id]?.discount.orEmpty(), { v -> c.line(inv.id, discount = v) }, "Discount on this invoice", prefix = "Rs", keyboardOptions = number)
                }
            }
        }
    }
    p.family.filter { it.invoices.isEmpty() }.takeIf { it.isNotEmpty() }?.let { paid -> Text("Nothing is due for ${names(paid.map { it.name })}.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = col.subtle) }
    if (p.can.discount && !s.showDiscount) TextButton(onClick = { c.edit { it.copy(showDiscount = true) } }) { Text("Give a discount") }
    if (s.showDiscount) TextInput(s.discountReason, { v -> c.edit { it.copy(discountReason = v.take(150), errors = it.errors - "discount_reason") } }, "Reason for the discount *", error = s.errors["discount_reason"])
}

/** The school has confirmed the payment. */
@Composable
private fun Received(r: CollectedReceipt, method: String?, onReceipt: () -> Unit, onAnother: () -> Unit, onDone: () -> Unit) = PaidPage(
    "Fee received", Formats.money(r.amount),
    listOfNotNull(r.student?.let { "from $it" }, method?.let { "by $it" }).joinToString(", ") + if (r.balance > 0) "\n${Formats.money(r.balance)} is still due" else "",
) {
    val big = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)
    Button(onReceipt, big, colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Tk.Green)) { Text("See receipt", textAlign = TextAlign.Center) }
    val quiet = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.15f), contentColor = Color.White)
    Button(onAnother, big, colors = quiet) { Text("Collect another fee", textAlign = TextAlign.Center) }
    Button(onDone, big, colors = quiet) { Text("Done") }
}
