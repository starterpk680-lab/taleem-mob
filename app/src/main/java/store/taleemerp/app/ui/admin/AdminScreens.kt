package store.taleemerp.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.NoticeCard
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.parts
import store.taleemerp.app.ui.teacher.NoticeStrip
import store.taleemerp.app.ui.teacher.Picker
import store.taleemerp.app.ui.teacher.dayLabel
import store.taleemerp.core.data.NoticeDraft
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.FilterChip
import store.taleemerp.core.designsystem.FormPage
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.OpenedPart
import store.taleemerp.core.designsystem.PageWithBar
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SearchField
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextInput
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.designsystem.ticking
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.NoticesBoard
import store.taleemerp.core.network.StaffRow

/** Round photo, or initials when there is none (never stretched). */
@Composable
fun Avatar(url: String?, name: String, size: Dp = 46.dp, modifier: Modifier = Modifier) {
    if (url != null) store.taleemerp.core.designsystem.RoundPhoto(url, size, modifier)
    else store.taleemerp.core.designsystem.Avatar(name, size, modifier)
}

/* ------------------------------------------------------------ Staff */

/** Everyone who works at the school. A tap shows how to reach them. */
@Composable
fun StaffScreen(res: Resource<List<StaffRow>>, onRefresh: () -> Unit) {
    var q by rememberSaveable { mutableStateOf("") }
    var open by rememberSaveable { mutableStateOf<Long?>(null) }
    val all = res.data.orEmpty()
    val shown = remember(all, q) { q.trim().let { w -> all.filter { s -> w.isEmpty() || listOf(s.name, s.designation, s.department, s.employeeNo).any { it?.contains(w, true) == true } } } }
    TitleFrame(
        "Staff", res, onRefresh,
        header = if (all.isEmpty()) null else ({ SearchField(q, { q = it }, "Search ${all.size} staff") }),
        empty = { it.isEmpty() }, emptyContent = { NothingHere(TkIcons.People, "No staff yet", "Staff added on the website appear here.") },
    ) {
        if (shown.isEmpty()) part("none") { NothingHere(TkIcons.Search, "Nobody found", "No one on the staff matches “$q”.") }
        cardRows(shown, "staff", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { s -> StaffLine(s, open == s.id) { open = if (open == s.id) null else s.id } }
    }
}

@Composable
private fun StaffLine(s: StaffRow, open: Boolean, onOpen: () -> Unit) = Column {
    val reach = !s.phone.isNullOrBlank()
    ListRow(
        s.name, text = listOfNotNull(s.designation, s.department).joinToString(", ").ifBlank { "Staff" }, picture = { store.taleemerp.core.designsystem.Avatar(s.name) },
        onClick = if (reach || s.employeeNo != null) onOpen else null,
    ) { s.today?.let { Pill(it.replace('_', ' ').replaceFirstChar { c -> c.uppercase() }, when (it) { "absent" -> PillTone.Bad; "present" -> PillTone.Good; "leave" -> PillTone.Info; else -> PillTone.Warn }) } }
    OpenedPart(open) {
        Text(listOfNotNull(s.phone?.takeIf { reach }, s.employeeNo?.let { "Employee no.\u00A0$it" }).joinToString("\n"), Modifier.padding(start = 74.dp, end = 16.dp, bottom = 10.dp), style = MaterialTheme.typography.bodyMedium)
        if (reach) Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) { ContactButtons(s.phone) }
    }
}

/* ------------------------------------------------------------ Notices */

@Composable
fun AdminNoticesScreen(res: Resource<NoticesBoard>, notice: Told?, onRefresh: () -> Unit, onNew: () -> Unit, onDelete: (Long) -> Unit, onOpen: (Attachment) -> Unit) {
    var confirm by rememberSaveable { mutableStateOf<Long?>(null) }
    PageWithBar(if (res.data?.can?.create == true) ({ PrimaryButton("Write a notice", onNew, Modifier.weight(1f)) }) else null) {
        TitleFrame("Notices", res, onRefresh, header = if (notice != null) ({ NoticeStrip(notice) }) else null, empty = { it.data.isEmpty() }, emptyContent = {
            NothingHere(TkIcons.Megaphone, "No notices", "Notices you post reach parents, students and staff in the app.")
        }) { b ->
            parts(b.data, "notice", { it.id }) { n ->
                val to = n.classes.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: n.audienceLabel
                NoticeCard(
                    n.id, n.title, listOfNotNull(to?.let { "To $it" }, dayLabel(n.publishOn, b.today), n.author).joinToString(", "), n.body, n.pinned, n.attachments, onOpen,
                    pill = when (n.state) { "scheduled" -> "Scheduled" to PillTone.Info; "expired" -> "Expired" to PillTone.Muted; else -> null },
                    onRemove = if (b.can.delete) ({ confirm = n.id }) else null,
                )
            }
        }
    }
    confirm?.let { id ->
        ConfirmBox("Remove this notice?", "People will no longer see it in the app.", "Remove", onConfirm = { onDelete(id); confirm = null }, onDismiss = { confirm = null })
    }
}

/** A new notice: what it says and who sees it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoticeForm(ed: NoticeEditor, board: NoticesBoard?, onChange: ((NoticeDraft) -> NoticeDraft) -> Unit, onPost: () -> Unit) {
    val d = ed.draft
    val busy = ed.save.saving
    FormPage("Write a notice", bar = {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ed.save.error?.let { Text(it, Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            PrimaryButton("Post notice", onPost, Modifier.fillMaxWidth(), loading = busy, enabled = !busy)
        }
    }) {
        TCard(spacing = 14.dp) {
            TextInput(d.title, { v -> if (!busy) onChange { it.copy(title = v.take(150)) } }, "Title", keyboardOptions = Sentences)
            TextInput(d.body, { v -> if (!busy) onChange { it.copy(body = v.take(5000)) } }, "Notice", singleLine = false, keyboardOptions = Sentences, fieldModifier = Modifier.heightIn(min = 130.dp))
        }
        TCard(spacing = 14.dp) {
            val audiences = board?.audiences.orEmpty().ifEmpty { listOf(store.taleemerp.core.network.ValueLabel("everyone", "Everyone")) }
            Picker("Who should see it", audiences.map { it.value to it.label }, d.audience, enabled = !busy) { v -> onChange { it.copy(audience = v) } }
            if (d.audience == "classes") FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                board?.classes.orEmpty().forEach { c ->
                    FilterChip(selected = c.id in d.classIds, onClick = { onChange { it.copy(classIds = if (c.id in it.classIds) it.classIds - c.id else it.classIds + c.id) } }, enabled = !busy, label = { Text(c.name) })
                }
            }
        }
        TCard(padding = RowsPadding) {
            ListRow("Pin at the top", Modifier.toggleable(d.pinned, enabled = !busy, role = Role.Switch, onValueChange = ticking { v -> onChange { it.copy(pinned = v) } }), picture = { IconTile(TkIcons.Pin, accent = Accent.Gold) }) { Switch(checked = d.pinned, onCheckedChange = null) }
        }
        Text("It is posted today and everyone it is for gets a notification in the app. Attachments and scheduling are on the website.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val Sentences = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
