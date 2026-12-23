package store.taleemerp.app.ui.admin

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.motion.AppSheet
import store.taleemerp.app.ui.parent.Attachments
import store.taleemerp.app.ui.parent.Chip
import store.taleemerp.app.ui.parent.InfoCard
import store.taleemerp.app.ui.parent.LazyScreenFrame
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.SectionTitle
import store.taleemerp.app.ui.parent.Tone
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.parts
import store.taleemerp.app.ui.teacher.NoticeStrip
import store.taleemerp.app.ui.teacher.Picker
import store.taleemerp.app.ui.teacher.dayLabel
import store.taleemerp.core.data.NoticeDraft
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.FilterChip
import store.taleemerp.core.designsystem.LargeTitle
import store.taleemerp.core.designsystem.MoneyText
import store.taleemerp.core.designsystem.MoneyTotal
import store.taleemerp.core.designsystem.ResponsiveGrid
import store.taleemerp.core.designsystem.SearchField
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.designsystem.ticking
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.FeesBoard
import store.taleemerp.core.network.NoticesBoard
import store.taleemerp.core.network.StaffRow
import store.taleemerp.core.util.Formats

/** Round photo, or initials when there is none (never stretched). */
@Composable
fun Avatar(url: String?, name: String, size: Dp = 46.dp, modifier: Modifier = Modifier) {
    if (url != null) store.taleemerp.core.designsystem.RoundPhoto(url, size, modifier)
    else store.taleemerp.core.designsystem.Avatar(name, size, modifier)
}

/* ------------------------------------------------------------ Staff */

@Composable
fun StaffScreen(res: Resource<List<StaffRow>>, onRefresh: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val shown = remember(res.data, q) { res.data.orEmpty().filter { q.isBlank() || it.name.contains(q, true) || it.designation.orEmpty().contains(q, true) } }
    LazyScreenFrame(res, onRefresh, header = {
        LargeTitle("Staff")
        SearchField(q, { q = it }, "Name or designation")
    }, empty = { it.isEmpty() }, emptyContent = { NothingHere(TkIcons.People, "No staff yet", "Staff added on the website appear here.") }) {
        parts(shown, "staff", { it.id }) { s ->
            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Avatar(null, s.name)
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(listOfNotNull(s.designation, s.department).joinToString(" · ").ifBlank { "Staff" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    s.today?.let { Chip(it.replace('_', ' ').replaceFirstChar { c -> c.uppercase() }, if (it == "absent") Tone.Bad else if (it == "present") Tone.Good else Tone.Warn) }
                }
                ContactButtons(s.phone)
            }
        }
    }
}

/* ------------------------------------------------------------ Fees */

@Composable
fun FeesBoardScreen(
    res: Resource<FeesBoard>,
    schoolName: String?,
    onRefresh: () -> Unit,
    actions: List<Pair<String, String>> = emptyList(),
    onAction: (String) -> Unit = {},
    onCollectFor: ((Long) -> Unit)? = null,
) {
    LazyScreenFrame(res, onRefresh, header = { LargeTitle("Fees") }) { b ->
        if (actions.isNotEmpty()) part("actions") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                actions.forEachIndexed { i, (key, label) ->
                    if (i == 0) Button(onClick = { onAction(key) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp)) { Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge) }
                    else SoftButton(onClick = { onAction(key) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp)) { Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge) }
                }
            }
        }
        b.summary?.let { f -> part("summary") {
            // The month's amount is the longest, so it gets the full width; a tablet has room for all three in a row.
            val tile: @Composable (String, Double, Modifier) -> Unit = { label, amount, m ->
                InfoCard(m) {
                    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MoneyTotal(amount)
                }
            }
            androidx.compose.foundation.layout.BoxWithConstraints {
                val rest = listOf("Today" to f.today, "Owed" to f.outstanding)
                if (maxWidth >= 480.dp) Row(horizontalArrangement = Arrangement.spacedBy(Dimens.Gap)) {
                    (listOf("This month" to f.month) + rest).forEach { (l, a) -> tile(l, a, Modifier.weight(1f)) }
                } else Column(verticalArrangement = Arrangement.spacedBy(Dimens.Gap)) {
                    tile("This month", f.month, Modifier)
                    ResponsiveGrid(rest.size, minItemWidth = 130.dp, maxPerRow = 2, spacing = Dimens.Gap) { i, m -> tile(rest[i].first, rest[i].second, m) }
                }
            }
        } }
        part("today-title") {
            SectionTitle("Received today")
            if (b.today.isEmpty()) Text("No fees received yet today.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        cardRows(b.today, "today", { it.receiptNo }) { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(r.student ?: "—", style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(r.receiptNo, r.method).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                MoneyText(remember(r.amount) { Formats.money(r.amount) }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }
        }
        part("overdue-title") {
            SectionTitle("Fees past the due date")
            if (b.overdue.isEmpty()) Text("Nobody is overdue.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        parts(b.overdue, "overdue", { it.studentId }) { o ->
            InfoCard {
                val owed = remember(o.balance) { Formats.money(o.balance) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(o.name ?: "Student", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(listOfNotNull(o.className, o.guardian, o.oldestDue?.let { "since " + Formats.date(it) }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    MoneyText(owed, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                }
                if (onCollectFor != null) TextButton(onClick = { onCollectFor(o.studentId) }) { Text("Collect fee") }
                ContactButtons(o.phone, "Assalam-o-Alaikum${o.guardian?.let { " $it" } ?: ""}, a reminder from ${schoolName ?: "the school"}: the fee of ${o.name ?: "your child"} (${Formats.plain(owed)}) is past the due date. Please pay at the school office. Thank you.")
            }
        }
    }
}

/* ------------------------------------------------------------ Notices */

@Composable
fun AdminNoticesScreen(res: Resource<NoticesBoard>, notice: Told?, onRefresh: () -> Unit, onNew: () -> Unit, onDelete: (Long) -> Unit, onOpen: (Attachment) -> Unit) {
    var confirm by remember { mutableStateOf<Long?>(null) }
    LazyScreenFrame(res, onRefresh, header = {
        NoticeStrip(notice)
        LargeTitle("Notices")
        if (res.data?.can?.create == true) Button(onClick = onNew, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Icon(TkIcons.Megaphone, null); Text("  Post a notice") }
    }, empty = { it.data.isEmpty() }, emptyContent = { NothingHere(TkIcons.Megaphone, "No notices", "Notices you post reach parents, students and staff in the app.") }) { b ->
        parts(b.data, "notice", { it.id }) { n ->
            InfoCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(n.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    when (n.state) {
                        "scheduled" -> Chip("Scheduled", Tone.Info)
                        "expired" -> Chip("Expired", Tone.Muted)
                        else -> if (n.pinned) Chip("Pinned", Tone.Good) else Unit
                    }
                }
                Text(listOfNotNull(n.audienceLabel, n.classes.takeIf { it.isNotEmpty() }?.joinToString(", "), dayLabel(n.publishOn, b.today), n.author).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(n.body, style = MaterialTheme.typography.bodyMedium, maxLines = 8, overflow = TextOverflow.Ellipsis)
                Attachments(n.attachments, onOpen)
                if (b.can.delete) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClick = { confirm = n.id }) { Text("Remove", color = MaterialTheme.colorScheme.error) } }
            }
        }
    }
    confirm?.let { id ->
        ConfirmBox("Remove this notice?", "People will no longer see it in the app.", "Remove", onConfirm = { onDelete(id); confirm = null }, onDismiss = { confirm = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoticeEditorSheet(ed: NoticeEditor?, board: NoticesBoard?, onChange: ((NoticeDraft) -> NoticeDraft) -> Unit, onPost: () -> Unit, onClose: () -> Unit) {
    AppSheet(ed, onClose, locked = ed?.save?.saving == true) { NoticeEditorForm(it, board, onChange, onPost) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoticeEditorForm(ed: NoticeEditor, board: NoticesBoard?, onChange: ((NoticeDraft) -> NoticeDraft) -> Unit, onPost: () -> Unit) {
    val d = ed.draft
    val busy = ed.save.saving
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Post a notice", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(d.title, { v -> onChange { it.copy(title = v.take(150)) } }, label = { Text("Title") }, enabled = !busy, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(d.body, { v -> onChange { it.copy(body = v.take(5000)) } }, label = { Text("Notice") }, enabled = !busy, minLines = 4, modifier = Modifier.fillMaxWidth())
        val audiences = board?.audiences.orEmpty().ifEmpty { listOf(store.taleemerp.core.network.ValueLabel("everyone", "Everyone")) }
        Picker("Who should see it", audiences.map { it.value to it.label }, d.audience, enabled = !busy) { v -> onChange { it.copy(audience = v) } }
        if (d.audience == "classes") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                board?.classes.orEmpty().forEach { c ->
                    FilterChip(selected = c.id in d.classIds, onClick = { onChange { it.copy(classIds = if (c.id in it.classIds) it.classIds - c.id else it.classIds + c.id) } }, enabled = !busy, label = { Text(c.name) })
                }
            }
        }
        Row(Modifier.fillMaxWidth().toggleable(d.pinned, enabled = !busy, role = Role.Switch, onValueChange = ticking { v -> onChange { it.copy(pinned = v) } }), verticalAlignment = Alignment.CenterVertically) {
            Text("Pin at the top", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(checked = d.pinned, onCheckedChange = null)
        }
        Text("It is posted today and everyone it is for gets a notification in the app. Attachments and scheduling are on the website.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ed.save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Button(onClick = onPost, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Text("Post notice") }
    }
}
