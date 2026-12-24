package store.taleemerp.app.outbox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import store.taleemerp.app.ui.motion.AppSheet
import store.taleemerp.core.data.OutboxItem
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TkIcons

/** Thin strip under the top of every screen while saves are waiting on the phone. */
@Composable
fun OutboxStrip(items: List<OutboxItem>, online: Boolean, onOpen: () -> Unit) {
    if (items.isEmpty()) return
    val refused = items.count { it.refused }
    val waiting = items.size - refused
    val warn = LocalTaleemColors.current.warning
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.clickable(role = Role.Button, onClick = onOpen)) {
        Row(Modifier.fillMaxWidth().heightIn(min = Dimens.Touch).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(if (refused > 0) TkIcons.Alert else TkIcons.Share, null, Modifier.size(18.dp), tint = if (refused > 0) MaterialTheme.colorScheme.error else warn)
            Text(
                stripText(waiting, refused, online),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            Text("View", style = MaterialTheme.typography.labelLarge, color = LocalTaleemColors.current.link)
        }
    }
}

fun stripText(waiting: Int, refused: Int, online: Boolean): String = buildList {
    if (waiting > 0) add("$waiting saved on this phone — " + if (online) "sending…" else "will send when there is internet")
    if (refused > 0) add("$refused could not be sent")
}.joinToString(" · ")

/** Everything waiting: what it is, when it was saved, and why it failed if the school refused it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutboxSheet(waiting: List<OutboxItem>?, onSendNow: () -> Unit, onRetry: (OutboxItem) -> Unit, onDelete: (OutboxItem) -> Unit, onClose: () -> Unit) {
    AppSheet(waiting, onClose) { items ->
        OutboxList(items, onSendNow, onRetry, onDelete, onClose)
    }
}

@Composable
fun OutboxList(items: List<OutboxItem>, onSendNow: () -> Unit, onRetry: (OutboxItem) -> Unit, onDelete: (OutboxItem) -> Unit, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Saved on this phone", style = MaterialTheme.typography.titleLarge)
        Text(
            if (items.isEmpty()) "Everything has been sent."
            else "These were saved when there was no internet. They are sent by themselves as soon as there is signal, even if the app is closed. You do not need to do anything.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (items.isNotEmpty()) TCard(padding = RowsPadding, spacing = 0.dp) {
            items.forEachIndexed { i, item ->
                if (i > 0) ListDivider()
                WaitingLine(item, { onRetry(item) }, { onDelete(item) })
            }
        }
        if (items.any { !it.refused }) PrimaryButton("Send now", onSendNow, Modifier.fillMaxWidth())
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Close") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WaitingLine(item: OutboxItem, onRetry: () -> Unit, onDelete: () -> Unit) {
    val c = LocalTaleemColors.current
    ListRow(
        item.title, text = "Saved ${savedAt(item.createdAt)}" + if (item.files.isNotEmpty()) ", ${item.files.size} file${if (item.files.size > 1) "s" else ""}" else "",
        picture = { IconTile(if (item.refused) TkIcons.Alert else TkIcons.Clock, accent = if (item.refused) Accent.Red else Accent.Gold) },
        under = {
            if (item.refused) {
                Text("Not sent: ${item.lastError ?: "the school did not accept it."}", Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodySmall, color = c.danger)
                FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SoftButton(onClick = onRetry) { Text("Try again") }
                    TextButton(onClick = onDelete) { Text("Delete", color = c.danger) }
                }
            } else Text("Waiting to send", style = MaterialTheme.typography.bodySmall, color = c.warning)
        },
    )
}

private fun savedAt(ms: Long): String {
    val day = SimpleDateFormat("yyyyMMdd", Locale.ENGLISH)
    val time = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(ms))
    return if (day.format(Date(ms)) == day.format(Date())) "today at $time" else SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(ms)) + " at $time"
}
