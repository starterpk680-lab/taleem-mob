package store.taleemerp.app.outbox

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import store.taleemerp.core.data.OutboxItem
import store.taleemerp.core.designsystem.LocalTaleemColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Thin strip under the top of every screen while saves are waiting on the phone. */
@Composable
fun OutboxStrip(items: List<OutboxItem>, online: Boolean, onOpen: () -> Unit) {
    if (items.isEmpty()) return
    val refused = items.count { it.refused }
    val waiting = items.size - refused
    val warn = LocalTaleemColors.current.warning
    Surface(color = if (refused > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.clickable(onClick = onOpen)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(if (refused > 0) Icons.Outlined.ErrorOutline else Icons.Outlined.CloudUpload, null, Modifier.size(18.dp), tint = if (refused > 0) MaterialTheme.colorScheme.error else warn)
            Text(
                stripText(waiting, refused, online),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            Text("View", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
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
fun OutboxSheet(items: List<OutboxItem>, onSendNow: () -> Unit, onRetry: (OutboxItem) -> Unit, onDelete: (OutboxItem) -> Unit, onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose) {
        OutboxList(items, onSendNow, onRetry, onDelete, onClose)
    }
}

@Composable
fun OutboxList(items: List<OutboxItem>, onSendNow: () -> Unit, onRetry: (OutboxItem) -> Unit, onDelete: (OutboxItem) -> Unit, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Saved on this phone", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            "These were saved when there was no internet. They are sent by themselves as soon as there is signal, even if the app is closed. You do not need to do anything.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (items.isEmpty()) Text("Everything has been sent.", style = MaterialTheme.typography.bodyMedium)
        items.forEach { item ->
            HorizontalDivider()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    "Saved ${savedAt(item.createdAt)}" + if (item.files.isNotEmpty()) " · ${item.files.size} file${if (item.files.size > 1) "s" else ""}" else "",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (item.refused) {
                    Text("Not sent: ${item.lastError ?: "the school did not accept it."}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onRetry(item) }) { Text("Try again") }
                        TextButton(onClick = { onDelete(item) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    }
                } else {
                    Text("Waiting to send", style = MaterialTheme.typography.bodySmall, color = LocalTaleemColors.current.warning)
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (items.any { !it.refused }) Button(onClick = onSendNow, modifier = Modifier.heightIn(min = 48.dp)) { Text("Send now") }
            TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close") }
        }
    }
}

private fun savedAt(ms: Long): String {
    val day = SimpleDateFormat("yyyyMMdd", Locale.ENGLISH)
    val time = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(ms))
    return if (day.format(Date(ms)) == day.format(Date())) "today at $time" else SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(ms)) + " at $time"
}
