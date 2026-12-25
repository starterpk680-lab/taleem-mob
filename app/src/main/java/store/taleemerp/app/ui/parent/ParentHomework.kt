package store.taleemerp.app.ui.parent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.OpenedPart
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SchoolText
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.HomeworkItem
import store.taleemerp.core.network.HomeworkPage
import store.taleemerp.core.util.Formats

/** Something is left to do for the family: not handed in, sent back by the teacher, or (without hand-in) not checked as done. */
internal val HomeworkItem.toDo: Boolean get() = when (submission?.status) {
    null -> check == null || check == "not_done"
    "returned" -> true
    else -> false
}

/** Homework that is due, then that of the last 30 days. A tap opens the details; work is handed in from the row itself. */
@Composable
fun HomeworkScreen(res: Resource<HomeworkPage>, onRefresh: () -> Unit, onOpen: (Attachment) -> Unit, header: @Composable () -> Unit, pending: Set<Long> = emptySet(), onHandIn: ((HomeworkItem) -> Unit)? = null, waiting: Set<Long> = emptySet()) {
    TitleFrame("Homework", res, onRefresh, header = { header() }, empty = { it.upcoming.isEmpty() && it.past.isEmpty() }, emptyContent = {
        NothingHere(TkIcons.Book, "No homework", "Homework set by teachers appears here.")
    }) { p ->
        val row: @Composable (HomeworkItem) -> Unit = { HomeworkRow(it, onOpen, it.id in pending, onHandIn, it.id in waiting) }
        if (p.upcoming.isEmpty()) part("nothing-due") { Text("Nothing is due.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        cardRows(p.upcoming, "due", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { row(it) }
        if (p.past.isNotEmpty()) part("past-title") { SectionHeader("Last 30 days") }
        cardRows(p.past, "past", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { row(it) }
    }
}

/** "Done", "Handed in", "To do"… */
private fun HomeworkItem.state(): Pair<String, PillTone> = when (submission?.status) {
    "submitted", "resubmitted" -> "Handed in" to PillTone.Info
    "returned" -> "Correct it" to PillTone.Warn
    "completed" -> "Done" to PillTone.Good
    else -> when (check) {
        "done" -> "Done" to PillTone.Good
        "late" -> "Done late" to PillTone.Warn
        "not_done" -> "Not done" to PillTone.Bad
        // Past, and no teacher has marked it: nobody knows, so nothing is claimed.
        else -> if ((Formats.daysFromToday(dueOn) ?: 0) < 0) "Not checked" to PillTone.Muted else "To do" to PillTone.Warn
    }
}

@Composable
private fun HomeworkRow(h: HomeworkItem, onOpen: (Attachment) -> Unit, hasDraft: Boolean, onHandIn: ((HomeworkItem) -> Unit)?, waiting: Boolean) {
    val sub = h.submission
    // What the teacher wants corrected is seen without a tap.
    var open by rememberSaveable(h.id) { mutableStateOf(sub?.status == "returned") }
    val (label, tone) = h.state()
    val c = LocalTaleemColors.current
    Column {
        ListRow(
            h.title, text = "${h.subject ?: "General"}, ${Formats.due(h.dueOn).lowercaseFirst()}",
            picture = { if (tone == PillTone.Good) IconTile(TkIcons.Tick) else IconTile(TkIcons.Book, accent = if (h.toDo) Accent.Gold else Accent.Green) },
            onClick = { open = !open },
            under = when {
                waiting -> ({ Text("Waits for internet, then it is sent by itself", style = MaterialTheme.typography.bodySmall, color = c.warning) })
                hasDraft && h.canHandIn -> ({ Text("Not sent yet, saved on this phone", style = MaterialTheme.typography.bodySmall, color = c.warning) })
                else -> null
            },
        ) { Pill(label, tone) }
        val hands = onHandIn != null && h.canHandIn && !waiting
        val first = sub == null || sub.status == "returned" || hasDraft
        // The first hand-in has its button in the list; sending again is in the details.
        if (hands && first) Button(onClick = { onHandIn?.invoke(h) }, modifier = Modifier.padding(start = After, end = 16.dp, bottom = 12.dp).heightIn(min = Dimens.Touch)) {
            Icon(TkIcons.Share, null, Modifier.size(18.dp))
            Text("  " + when { sub?.status == "returned" -> "Send corrected work"; hasDraft -> "Finish and send"; else -> "Hand in" })
        }
        OpenedPart(open) {
            Column(Modifier.fillMaxWidth().padding(start = After, end = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val feedback = sub?.feedback?.takeIf { it.isNotBlank() }
                if (feedback != null) FeedbackNote(feedback, returned = sub.status == "returned")
                h.description?.takeIf { it.isNotBlank() }?.let { SchoolText(it, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium) }
                Text("Given ${Formats.dayShort(h.assignedOn)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Attachments(h.attachments, onOpen)
                if (sub != null) {
                    sub.body?.takeIf { it.isNotBlank() }?.let { SchoolText("Sent: $it", style = MaterialTheme.typography.bodySmall, maxLines = 6, overflow = TextOverflow.Ellipsis) }
                    Attachments(sub.attachments, onOpen)
                }
                if (hands && !first) SoftButton(onClick = { onHandIn?.invoke(h) }, modifier = Modifier.heightIn(min = Dimens.Touch)) { Text("Send again") }
            }
        }
    }
}

/** Under the title of a row with an icon. */
private val After = 74.dp
