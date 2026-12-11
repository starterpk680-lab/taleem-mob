package store.taleemerp.gateway

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.SimCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.PrimaryButton

/** Centered, readable column on any phone or tablet; scrolls when text is large. */
@Composable
private fun Page(content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) { content() }
        }
    }
}

@Composable
private fun Header(title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Outlined.Sms, null, Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun InfoBox(icon: ImageVector, tint: androidx.compose.ui.graphics.Color, title: String, body: String? = null, action: (@Composable () -> Unit)? = null) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, Modifier.size(24.dp), tint = tint)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                body?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                action?.invoke()
            }
        }
    }
}

@Composable
private fun SimList(sims: List<Sim>, chosen: Int?) {
    sims.forEach { s ->
        val label = "SIM ${s.slot + 1}" + (s.carrier?.let { " · $it" } ?: "") + (s.number?.let { " · $it" } ?: "")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.SimCard, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(label + if (chosen == s.slot) "  (sends)" else "", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
    }
}

/** First screen: type the school address and the code from the website. */
@Composable
fun PairScreen(
    form: PairForm,
    device: DeviceInfo,
    sims: List<Sim>,
    perms: Perms,
    onSchool: (String) -> Unit,
    onCode: (String) -> Unit,
    onAllow: () -> Unit,
    onConnect: () -> Unit,
) = Page {
    Header("TaleemERP SMS", "Use this phone's SIM to send your school's SMS")
    Text(
        "On the website open Communication → SMS settings → School phone → Connect a phone. Type the school address and the 6-digit code shown there.",
        style = MaterialTheme.typography.bodyMedium,
    )
    if (!perms.sms || !perms.phone) {
        InfoBox(Icons.Outlined.ErrorOutline, LocalTaleemColors.current.warning, "Allow SMS and phone access", "SMS: to send the school's messages. Phone: to see which SIM cards are in this phone.") {
            OutlinedButton(onClick = onAllow, modifier = Modifier.heightIn(min = 48.dp)) { Text("Allow") }
        }
    }
    OutlinedTextField(
        value = form.school, onValueChange = onSchool, label = { Text("School address") }, placeholder = { Text("e.g. al-noor") },
        singleLine = true, enabled = !form.busy, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
    )
    OutlinedTextField(
        value = form.code, onValueChange = onCode, label = { Text("6-digit code") }, singleLine = true, enabled = !form.busy,
        textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center),
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
    )
    form.error?.let { ErrorNote(it) }
    PrimaryButton("Connect", onConnect, Modifier.fillMaxWidth(), loading = form.busy)
    Text("Found on this phone", style = MaterialTheme.typography.titleSmall)
    Text("${device.brand} ${device.model} · Android ${device.android}", style = MaterialTheme.typography.bodyMedium)
    if (perms.phone) SimList(sims, null) else Text("SIM cards will show after you allow phone access.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(
        "Use a SIM with an SMS package. Normal SMS charges of your network apply. Keep the phone charging and on Wi-Fi or mobile data.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** After connecting: is it sending, what is waiting, and what needs attention. */
@Composable
fun StatusScreen(
    pairing: GatewayStore.Pairing,
    live: LiveStatus,
    sims: List<Sim>,
    perms: Perms,
    batteryFree: Boolean,
    stopped: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onAllow: () -> Unit,
    onBattery: () -> Unit,
    confirmDisconnect: Boolean,
    onDisconnect: () -> Unit,
    onCancelDisconnect: () -> Unit,
    onConfirmDisconnect: () -> Unit,
) = Page {
    val colors = LocalTaleemColors.current
    Header(pairing.schoolName.ifBlank { "TaleemERP SMS" }, "This phone: ${pairing.phoneName.ifBlank { "School phone" }}")
    val s = live.state
    val problem = live.problem ?: s?.let(GatewayText::stateProblem)
    when {
        stopped -> InfoBox(Icons.Outlined.PauseCircle, colors.warning, "Stopped on this phone", "SMS will wait on the website until you start again.")
        !live.running -> InfoBox(Icons.Outlined.ErrorOutline, colors.warning, "Not running", "Press Start sending.")
        problem != null -> InfoBox(Icons.Outlined.ErrorOutline, colors.warning, problem)
        else -> InfoBox(Icons.Outlined.CheckCircle, colors.success, "Sending is on", GatewayText.summary(s, live.sentHere))
    }
    if (s != null) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Stat("Waiting", s.waiting.toString())
            Stat("Sent today", "${s.sentToday} / ${s.dailyLimit}")
            Stat("Sent by this app", live.sentHere.toString())
            if (live.failedHere > 0) Stat("Could not send", live.failedHere.toString())
        }
    }
    if (!perms.sms || !perms.notifications) {
        InfoBox(Icons.Outlined.ErrorOutline, MaterialTheme.colorScheme.error, "Permission needed", if (!perms.sms) "SMS permission is off, so nothing can be sent." else "Allow notifications so Android keeps sending in the background.") {
            OutlinedButton(onClick = onAllow, modifier = Modifier.heightIn(min = 48.dp)) { Text("Allow") }
        }
    }
    if (!batteryFree) {
        InfoBox(Icons.Outlined.BatteryAlert, colors.warning, "Let it run in the background", "Some phones stop apps to save battery. Allow TaleemERP SMS to run without battery limits.") {
            OutlinedButton(onClick = onBattery, modifier = Modifier.heightIn(min = 48.dp)) { Text("Allow") }
        }
    }
    Text("SIM cards", style = MaterialTheme.typography.titleSmall)
    SimList(sims, s?.simSlot ?: sims.firstOrNull()?.slot)
    Text("Choose which SIM sends, the daily limit or pause on the website (SMS settings).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (live.running) OutlinedButton(onClick = onStop, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Stop sending on this phone") }
    else PrimaryButton("Start sending", onStart, Modifier.fillMaxWidth())
    TextButton(onClick = onDisconnect, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Disconnect from school", color = MaterialTheme.colorScheme.error) }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = onCancelDisconnect,
            title = { Text("Disconnect this phone?") },
            text = { Text("It stops sending for ${pairing.schoolName.ifBlank { "the school" }}. To use it again you will need a new code from the website.") },
            confirmButton = { TextButton(onClick = onConfirmDisconnect) { Text("Disconnect", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = onCancelDisconnect) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Card(Modifier.widthIn(min = 140.dp)) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 2)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
