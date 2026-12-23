package store.taleemerp.core.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TkIcons

/** True when [UpdateCard] has something to show. */
val UpdateState.showsCard: Boolean
    get() = when (this) {
        is UpdateState.Available, is UpdateState.Downloading, is UpdateState.Ready, is UpdateState.NeedsPermission -> true
        is UpdateState.Failed -> release != null
        else -> false
    }

/** Small card shown while an update is available, downloading or ready. Nothing is shown otherwise. */
@Composable
fun UpdateCard(state: UpdateState, onDownload: (Release) -> Unit, onInstall: () -> Unit, onAllow: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val (title, body) = when (state) {
        is UpdateState.Available -> "Update available · ${state.release.versionName}" to (state.release.notes.ifBlank { "A newer version of the app is ready." } + sizeText(state.release.size))
        is UpdateState.Downloading -> "Downloading update…" to "${(state.progress * 100).toInt()}% — you can keep using the app."
        is UpdateState.Ready -> "Update ready" to "Tap Install. Your sign-in and data stay as they are."
        is UpdateState.NeedsPermission -> "One-time permission" to "Allow this app to install its own updates: tap Allow, switch on “Allow from this source”, then come back."
        is UpdateState.Failed -> if (state.release != null) "Update not finished" to state.message else return
        else -> return
    }
    TCard(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconTile(TkIcons.Download)
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            }
            Text(body, style = MaterialTheme.typography.bodySmall)
            if (state is UpdateState.Downloading) LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                when (state) {
                    is UpdateState.Available -> { Button(onClick = { onDownload(state.release) }, modifier = Modifier.heightIn(min = 44.dp)) { Text("Update") }; TextButton(onClick = onDismiss) { Text("Later") } }
                    is UpdateState.Ready -> Button(onClick = onInstall, modifier = Modifier.heightIn(min = 44.dp)) { Text("Install") }
                    is UpdateState.NeedsPermission -> Button(onClick = onAllow, modifier = Modifier.heightIn(min = 44.dp)) { Text("Allow") }
                    is UpdateState.Failed -> { state.release?.let { r -> Button(onClick = { onDownload(r) }, modifier = Modifier.heightIn(min = 44.dp)) { Text("Try again") } }; TextButton(onClick = onDismiss) { Text("Later") } }
                    else -> Unit
                }
            }
        }
    }
}

private fun sizeText(bytes: Long) = if (bytes > 0) " (${"%.1f".format(bytes / 1048576.0)} MB)" else ""
