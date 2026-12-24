package store.taleemerp.app.ui.school

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.admin.ReasonBox
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.parts
import store.taleemerp.app.ui.teacher.NoticeStrip
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.EvenRow
import store.taleemerp.core.designsystem.FieldLabel
import store.taleemerp.core.designsystem.FormPage
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Meter
import store.taleemerp.core.designsystem.PageWithBar
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.SelectChip
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TextInput
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.designsystem.ticking
import store.taleemerp.core.network.LeaveBalance
import store.taleemerp.core.network.LeaveItem
import store.taleemerp.core.network.LeavePage
import store.taleemerp.core.util.Formats

private fun leaveTone(s: String) = when (s) { "approved" -> PillTone.Good; "rejected" -> PillTone.Bad; "cancelled" -> PillTone.Muted; else -> PillTone.Warn }

private fun days(n: Double) = "${Formats.number(n)} ${if (n == 1.0) "day" else "days"}"

private fun LeaveItem.dates() = range(from, to) + ", " + if (halfDay) "half a day" else days(days)

/**
 * Leave of the staff: one's own balance and applications, and for those who decide, the ones that
 * wait. [busy]: applications whose answer is on its way.
 */
@Composable
fun LeaveScreen(res: Resource<LeavePage>, notice: Told?, onRefresh: () -> Unit, onNew: () -> Unit, onDecide: (Long, Boolean, String?) -> Unit, onCancel: (Long) -> Unit, busy: Set<Long> = emptySet()) {
    var rejecting by rememberSaveable { mutableStateOf<Long?>(null) }
    var cancelling by rememberSaveable { mutableStateOf<Long?>(null) }
    val apply = res.data?.let { it.can.apply && it.me != null } == true
    PageWithBar(if (apply) ({ PrimaryButton("Apply for leave", onNew, Modifier.weight(1f)) }) else null) {
        TitleFrame("Leave", res, onRefresh, header = if (notice != null) ({ NoticeStrip(notice) }) else null) { d ->
            val mayDecide = { l: LeaveItem -> d.can.approve && !l.mine && l.status == "pending" }
            val (waiting, others) = d.items.partition(mayDecide)
            d.me?.balance?.takeIf { it.isNotEmpty() }?.let { list -> part("balance") { Balance(list) } }
            if (waiting.isNotEmpty()) part("waiting") { SectionHeader("Waiting for you") }
            parts(waiting, "wait", { it.id }) { l ->
                TCard(spacing = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Avatar(l.employee?.name ?: "?")
                        Column(Modifier.weight(1f)) {
                            Text(l.employee?.name ?: "Staff", style = MaterialTheme.typography.titleMedium)
                            Text(listOfNotNull(l.type, l.dates()).joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    l.reason?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    val on = l.id !in busy
                    val yes: @Composable (Modifier) -> Unit = { m -> Button(onClick = { onDecide(l.id, true, null) }, enabled = on, modifier = m.heightIn(min = 48.dp)) { Text("Approve") } }
                    val no: @Composable (Modifier) -> Unit = { m -> SoftButton(onClick = { rejecting = l.id }, enabled = on, modifier = m.heightIn(min = 48.dp)) { Text("Reject") } }
                    // With large text the two words do not fit beside each other.
                    if (LocalDensity.current.fontScale > 1.3f) { yes(Modifier.fillMaxWidth()); no(Modifier.fillMaxWidth()) }
                    else EvenRow { yes(Modifier.weight(1f)); no(Modifier.weight(1f)) }
                }
            }
            if (others.isNotEmpty()) part("others") { SectionHeader(if (d.can.approve) "This year" else "Your applications") }
            cardRows(others, "leave", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { l ->
                ListRow(
                    if (l.mine || l.employee == null) l.type ?: "Leave" else l.employee!!.name, text = listOfNotNull(l.type.takeIf { !l.mine && l.employee != null }, l.dates()).joinToString(", "),
                    picture = { if (l.mine || l.employee == null) IconTile(TkIcons.Leave, accent = Accent.Gold) else Avatar(l.employee!!.name) },
                    under = {
                        l.reason?.takeIf { it.isNotBlank() }?.let { Text(it, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium) }
                        l.decisionNote?.takeIf { it.isNotBlank() }?.let { Text("${l.decidedBy ?: "Office"}: $it", Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (l.mine && l.status == "pending") TextButton(onClick = { cancelling = l.id }, enabled = l.id !in busy, contentPadding = PaddingValues(0.dp)) { Text("Cancel application", color = LocalTaleemColors.current.danger) }
                    },
                ) { Pill(if (l.status == "pending") "Waiting" else l.status.replaceFirstChar { it.uppercase() }, leaveTone(l.status)) }
            }
            if (d.items.isEmpty()) part("none") { NothingHere(TkIcons.Leave, "No leave this year", if (apply) "Ask for leave with the button below." else "Leave applications appear here.") }
        }
    }
    val asked = res.data?.items?.firstOrNull { it.id == rejecting }
    if (asked != null) ReasonBox("Reject this leave?", "${asked.employee?.name ?: "Leave"}, ${asked.dates()}", "Reject", null, false, { onDecide(asked.id, false, it); rejecting = null }, { rejecting = null })
    cancelling?.let { id -> ConfirmBox("Cancel this application?", "The school will no longer see it.", "Cancel application", onConfirm = { onCancel(id); cancelling = null }, onDismiss = { cancelling = null }, cancel = "Keep it") }
}

@Composable
private fun Balance(list: List<LeaveBalance>) = TCard(spacing = 14.dp) {
    Text("Left this year", style = MaterialTheme.typography.titleMedium)
    list.forEach { b ->
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(b.type, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Text(if (b.allowed > 0) "${Formats.number(b.remaining)} of ${Formats.number(b.allowed)} days" else "${days(b.used)} used", style = MaterialTheme.typography.labelLarge)
            }
            if (b.allowed > 0) Meter((b.remaining / b.allowed).toFloat().coerceIn(0f, 1f), color = if (b.remaining <= 0) LocalTaleemColors.current.danger else LocalTaleemColors.current.good)
        }
    }
}

/** An application for leave. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LeaveFormPage(f: LeaveForm, page: LeavePage?, onChange: ((LeaveForm) -> LeaveForm) -> Unit, onSave: () -> Unit) {
    FormPage("Apply for leave", bar = {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            f.save.error?.let { Text(it, Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            PrimaryButton("Send application", onSave, Modifier.fillMaxWidth(), loading = f.save.busy, enabled = !f.save.busy)
        }
    }) {
        TCard(spacing = 10.dp) {
            FieldLabel("Type of leave")
            val types = page?.types.orEmpty().filter { it.isActive }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                types.forEach { t -> SelectChip(t.name, t.id == f.typeId) { onChange { it.copy(typeId = t.id) } } }
            }
            if (types.any { it.id == f.typeId && !it.isPaid }) Text("This leave is not paid.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = LocalTaleemColors.current.warning)
        }
        TCard(spacing = 14.dp) {
            DateButton(if (f.halfDay) "Day" else "First day", f.from) { v -> onChange { it.copy(from = v, to = if (it.to < v) v else it.to) } }
            if (!f.halfDay) DateButton("Last day", f.to) { v -> onChange { it.copy(to = v) } }
        }
        TCard(padding = RowsPadding) {
            ListRow("Half a day", Modifier.toggleable(f.halfDay, role = Role.Switch, onValueChange = ticking { v -> onChange { it.copy(halfDay = v) } }), picture = { IconTile(TkIcons.Clock) }) { Switch(checked = f.halfDay, onCheckedChange = null) }
        }
        TCard { TextInput(f.reason, { v -> onChange { it.copy(reason = v.take(500)) } }, "Reason", singleLine = false, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), fieldModifier = Modifier.heightIn(min = 90.dp)) }
    }
}
