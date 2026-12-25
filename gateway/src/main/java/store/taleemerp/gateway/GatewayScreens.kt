package store.taleemerp.gateway

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TkIcons

/*
 * Plain Compose only (no pictures, no animations beyond a simple fade), so the
 * app stays small and quick on old phones. Everything scrolls, so large text
 * and small screens never cut anything off.
 */

@Composable
private fun Page(content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) { content() }
        }
    }
}

/** Round tinted icon used for the brand and for the big status. */
@Composable
private fun Badge(icon: ImageVector, tint: Color, size: Int = 48) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(LocalTaleemColors.current.tile), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size((size * 0.55).dp), tint = tint)
    }
}

@Composable
private fun Brand(title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Badge(TkIcons.Chat, MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
}

@Composable
internal fun SoftCard(content: @Composable () -> Unit) = TCard(Modifier.fillMaxWidth(), spacing = 10.dp) { content() }

@Composable
private fun NumberedStep(n: Int, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(LocalTaleemColors.current.button), contentAlignment = Alignment.Center) {
            Text("$n", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(top = 2.dp))
    }
}

@Composable
private fun SimLines(sims: List<Sim>, chosen: Int?) {
    sims.forEach { s ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(TkIcons.Sim, null, Modifier.size(20.dp), tint = if (chosen == s.slot) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text("SIM ${s.slot + 1}" + (s.carrier?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodyMedium, fontWeight = if (chosen == s.slot) FontWeight.SemiBold else FontWeight.Normal)
                s.number?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (chosen == s.slot) Text("Sends", style = MaterialTheme.typography.labelMedium, color = LocalTaleemColors.current.link)
        }
    }
}

@Composable
private fun BigButton(text: String, icon: ImageVector?, onClick: () -> Unit, enabled: Boolean = true) {
    Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        icon?.let { Icon(it, null, Modifier.size(22.dp)); Text("  ") }
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/* ------------------------------------------------------------ Connect */

@Composable
fun PairScreen(
    form: PairForm,
    device: DeviceInfo,
    sims: List<Sim>,
    onScan: () -> Unit,
    onType: () -> Unit,
    onCode: (String) -> Unit,
    onConnect: () -> Unit,
    update: @Composable () -> Unit = {},
) = Page {
    Brand("TaleemERP SMS", "Send your school's SMS from this phone's SIM")
    update()
    SoftCard {
        NumberedStep(1, "On the website open Communication → SMS settings → Connect a phone.")
        NumberedStep(2, "Tap Scan QR code below and point the camera at the code on the screen.")
        NumberedStep(3, "Allow SMS when Android asks. That's it — the school is found by itself.")
    }
    if (form.busy) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
            Text("   Connecting to your school…", style = MaterialTheme.typography.bodyLarge)
        }
    } else {
        BigButton("Scan QR code", TkIcons.Scan, onScan)
        if (!form.typing) {
            TextButton(onClick = onType, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) {
                Icon(TkIcons.Keyboard, null, Modifier.size(18.dp)); Text("  Type the code instead")
            }
        }
    }
    AnimatedVisibility(form.typing && !form.busy) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = form.code, onValueChange = onCode, label = { Text("8-digit code") }, singleLine = true,
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center, letterSpacing = MaterialTheme.typography.headlineSmall.letterSpacing),
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onConnect() }),
            )
            SoftButton(onClick = onConnect, enabled = form.code.length == 8, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Text("Connect") }
        }
    }
    form.error?.let { ErrorNote(it) }
    Section("This phone")
    SoftCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(TkIcons.Mobile, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("${device.brand} ${device.model} · Android ${device.android}", style = MaterialTheme.typography.bodyMedium)
        }
        SimLines(sims, null)
    }
    Text(
        "Use a SIM with an SMS package — normal SMS charges apply. Keep the phone charging and on Wi-Fi or mobile data.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/* ------------------------------------------------------------ Connected */

@Composable
fun StatusScreen(
    pairing: GatewayStore.Pairing,
    live: LiveStatus,
    sims: List<Sim>,
    perms: Perms,
    smsHelpOpen: Boolean,
    startBlocked: Boolean,
    batteryFree: Boolean,
    stopped: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onAllow: () -> Unit,
    onAppInfo: () -> Unit,
    onBattery: () -> Unit,
    confirmDisconnect: Boolean,
    onDisconnect: () -> Unit,
    onCancelDisconnect: () -> Unit,
    onConfirmDisconnect: () -> Unit,
    update: @Composable () -> Unit = {},
    /** Battery saver is in effect (sleeps until the website wakes it). */
    saver: Boolean = false,
    /** The person chose "Always on". */
    alwaysOn: Boolean = false,
    /** Why battery saver cannot work yet, or null when it can. */
    saverBlocked: String? = null,
    onAlwaysOn: (Boolean) -> Unit = {},
    /** The person ticked the phone maker's auto-start step / locking the app in recents. */
    autostartDone: Boolean = false,
    lockedDone: Boolean = false,
    onAutostart: () -> Unit = {},
    onMarkAutostart: (Boolean) -> Unit = {},
    onMarkLocked: (Boolean) -> Unit = {},
    maker: String = android.os.Build.MANUFACTURER ?: "",
    /** "18 Dec, 10:17 pm · Answered in 3 s, nothing waiting." or null before the first wake-up. */
    lastWake: String? = null,
    /** Data Saver lets this app use the internet in the background. */
    backgroundData: Boolean = true,
    onBackgroundData: () -> Unit = {},
    /** Why the phone cannot send at the moment although it is connected, also while the service sleeps. */
    trouble: String? = null,
    /** The school's account is paused / Android does not let sending stay on. */
    schoolPaused: Boolean = false,
    startRefused: Boolean = false,
    /** Was the last wake-up answered in time, and when one last was ("25 Dec, 3:00 PM"). */
    wakeOk: Boolean? = null,
    wakeOkAt: String? = null,
    lastContact: String? = null,
    charging: Boolean = false,
    modeAsked: Boolean = true,
    onModeAsked: () -> Unit = {},
    screenLock: Boolean = false,
    unlockNoted: Boolean = false,
    onMarkUnlock: (Boolean) -> Unit = {},
    /** When the app was stopped completely ("25 Dec, 3:00 PM"), until the person has seen it. */
    forceStopped: String? = null,
    onForceStopSettings: () -> Unit = {},
    onForceStopSeen: () -> Unit = {},
    events: List<EventLog.Event> = emptyList(),
    onShareLog: () -> Unit = {},
) = Page {
    val colors = LocalTaleemColors.current
    val s = live.state
    Brand(pairing.schoolName.ifBlank { "TaleemERP SMS" }, "Connected · ${pairing.phoneName.ifBlank { "School phone" }}")
    update()

    // One big, clear status.
    val problem = live.problem ?: trouble ?: s?.let(GatewayText::stateProblem)
    val blocked = when {
        !perms.sms -> "SMS permission is off, so nothing can be sent. Allow it below."
        startRefused -> GatewayText.START_REFUSED
        !backgroundData -> "Data Saver blocks TaleemERP SMS from the internet while it is in the background. Allow it below under Background internet."
        else -> null
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val (icon, tint, title, line) = when (PhoneStatus.of(stopped, schoolPaused, blocked != null, problem, GatewayText.slow(s) != null, saver, live.running, wakeOk)) {
        PhoneStatus.Stopped -> Quad(TkIcons.Pause, muted, "Stopped on this phone", "SMS wait on the website until you start again.")
        PhoneStatus.SchoolPaused -> Quad(TkIcons.Pause, colors.warning, "School paused", trouble ?: problem ?: "The school's account is paused. The phone stays connected.")
        PhoneStatus.Blocked -> Quad(TkIcons.Alert, colors.warning, "Phone blocks the app", blocked!!)
        PhoneStatus.Attention -> Quad(TkIcons.Alert, colors.warning, "Needs your attention", problem!!)
        PhoneStatus.Slow -> Quad(TkIcons.Clock, colors.success, "Sending slowly", "${GatewayText.slow(s)!!.removePrefix("Sending slowly: ")}. ${GatewayText.slowWhy(s)} It goes on by itself.")
        PhoneStatus.Ready -> Quad(TkIcons.Moon, colors.success, "Asleep and ready", "It answered the last wake-up from the school${wakeOkAt?.let { " ($it)" } ?: ""}. It wakes up by itself for SMS. You can close the app.")
        PhoneStatus.Unconfirmed -> Quad(
            TkIcons.Moon, colors.warning, if (wakeOkAt != null) "Not confirmed since $wakeOkAt" else "Asleep, not confirmed yet",
            (if (wakeOk == false) "The last wake-up from the school was not answered in time." else "The school has not woken this phone yet.") +
                " Do the steps below, then test it on the website: SMS settings → Test wake-up. It is also tested once a day.",
        )
        PhoneStatus.NotRunning -> Quad(TkIcons.Pause, muted, "Not running", "Tap Start sending.")
        PhoneStatus.Connected -> Quad(TkIcons.Done, colors.success, "Connected", GatewayText.summary(s, live.sentHere))
    }
    SoftCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Badge(icon, tint, 56)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (s != null) {
            HorizontalDivider()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Figure(s.waiting.toString(), "waiting")
                Figure("${s.sentToday}/${s.dailyLimit}", "sent today")
                if (live.failedHere > 0) Figure(live.failedHere.toString(), "not sent")
            }
        }
        if (lastContact != null || lastWake != null) HorizontalDivider()
        if (lastContact != null) Text("Last contact with the school: $lastContact", style = MaterialTheme.typography.bodySmall, color = muted)
        if (lastWake != null) {
            Text("Last wake-up from the school: $lastWake", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (forceStopped != null) {
        SoftCard {
            Text("This app was stopped completely", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                "On $forceStopped a cleaner app, the phone's power manager or a person used Force stop. Android then blocks everything until the app is opened, also wake-ups, so SMS waited. Take TaleemERP SMS out of the cleaner's list and allow auto-start.",
                style = MaterialTheme.typography.bodySmall, color = muted,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton(onClick = onForceStopSettings, modifier = Modifier.heightIn(min = 48.dp)) { Text("Open settings") }
                TextButton(onClick = onForceStopSeen, modifier = Modifier.heightIn(min = 48.dp)) { Text("OK") }
            }
        }
    }
    if (PhoneStatus.recommendAlwaysOn(charging, alwaysOn, modeAsked)) {
        SoftCard {
            Text("Does this phone stay on the charger?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("It is charging now. For a phone that stays in the office, Always on is the most reliable: it does not depend on wake-ups.", style = MaterialTheme.typography.bodySmall, color = muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SoftButton(onClick = { onModeAsked(); onAlwaysOn(true) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Use Always on") }
                TextButton(onClick = onModeAsked, modifier = Modifier.heightIn(min = 48.dp)) { Text("Keep battery saver") }
            }
        }
    }

    if (!perms.sms) SmsPermissionCard(pairing.schoolName, smsHelpOpen, startBlocked, onAllow, onAppInfo)

    // One checklist for everything that keeps sending working while the phone sleeps.
    if (perms.sms) {
        KeepReadyCard(
            readySteps(
                maker = maker, batteryFree = batteryFree, notifications = perms.notifications,
                wakeReady = saverBlocked == null, wakeProblem = saverBlocked,
                autostartDone = autostartDone, lockedDone = lockedDone,
                onBattery = onBattery, onNotifications = onAllow, onAutostart = onAutostart,
                onMarkAutostart = onMarkAutostart, onMarkLocked = onMarkLocked,
                backgroundData = backgroundData, onBackgroundData = onBackgroundData,
                screenLock = screenLock, unlockNoted = unlockNoted, onMarkUnlock = onMarkUnlock,
            ),
        )
        RunModeCard(saver, alwaysOn, charging, saverBlocked, onAlwaysOn)
        ScreenOffHelp()
    }

    Section("SIM cards")
    SoftCard {
        SimLines(sims, s?.simSlot ?: sims.firstOrNull()?.slot)
        Text("Choose the SIM, the daily limit or pause from the website (SMS settings).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    LogCard(events, onShareLog)

    if ((live.running || saver) && !stopped) {
        SoftButton(onClick = onStop, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Text("Stop sending on this phone") }
    } else {
        BigButton("Start sending", null, onStart)
    }
    TextButton(onClick = onDisconnect, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Text("Disconnect from school", color = MaterialTheme.colorScheme.error) }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = onCancelDisconnect,
            title = { Text("Disconnect this phone?") },
            text = { Text("It stops sending for ${pairing.schoolName.ifBlank { "the school" }}. To use it again you will need a new QR code from the website.") },
            confirmButton = { TextButton(onClick = onConfirmDisconnect) { Text("Disconnect", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = onCancelDisconnect) { Text("Cancel") } },
        )
    }
}

/** The last events on this phone, and "Share log" for when someone has to help. */
@Composable
private fun LogCard(events: List<EventLog.Event>, onShare: () -> Unit) {
    if (events.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    SoftCard {
        Text("What this phone did", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        events.takeLast(if (open) EventLog.KEEP else 3).asReversed().forEach { e ->
            Column {
                Text(e.what + if (e.detail.isBlank()) "" else ": ${e.detail}", style = MaterialTheme.typography.bodySmall)
                Text(EventLog.time(e.at), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text("Only on this phone. Numbers are shortened and message texts are never kept.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SoftButton(onClick = onShare, modifier = Modifier.heightIn(min = 48.dp)) { Text("Share log") }
            if (events.size > 3) TextButton(onClick = { open = !open }, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (open) "Show less" else "Show all ${events.size}") }
        }
    }
}

/** Battery saver (sleep until the school sends SMS) or Always on. */
@Composable
private fun RunModeCard(saver: Boolean, alwaysOn: Boolean, charging: Boolean, blocked: String?, onAlwaysOn: (Boolean) -> Unit) {
    Section("How it runs")
    SoftCard {
        ModeRow(
            selected = !alwaysOn,
            title = if (charging) "Battery saver" else "Battery saver (recommended)",
            line = "Sleeps and wakes up only when the school sends SMS, like WhatsApp does for a new message.",
            onClick = { onAlwaysOn(false) },
        )
        HorizontalDivider()
        ModeRow(
            selected = alwaysOn,
            title = if (charging) "Always on (recommended while charging)" else "Always on",
            line = "Stays awake and checks every few seconds. Fastest, but uses more battery — keep the phone on charge.",
            onClick = { onAlwaysOn(true) },
        )
        if (!alwaysOn && !saver && blocked != null) {
            Text(blocked, style = MaterialTheme.typography.bodySmall, color = LocalTaleemColors.current.warning)
        }
    }
}

@Composable
private fun ModeRow(selected: Boolean, title: String, line: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        androidx.compose.material3.RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(top = 2.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private data class Quad(val icon: ImageVector, val tint: Color, val title: String, val line: String)

@Composable
private fun Figure(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Notice(icon: ImageVector, tint: Color, title: String, body: String, action: String, onAction: () -> Unit) {
    SoftCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, Modifier.size(24.dp), tint = tint)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SoftButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(action) }
            }
        }
    }
}

/**
 * Shown only once the phone is connected and SMS is not allowed. Apps installed
 * from a website are blocked from SMS on Android 13+ until "Allow restricted
 * settings" is switched on, so the steps for that are always one tap away.
 */
@Composable
fun SmsPermissionCard(school: String, helpOpen: Boolean, startBlocked: Boolean, onAllow: () -> Unit, onAppInfo: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val showHelp = open || helpOpen
    SoftCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(TkIcons.Chat, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.error)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Allow SMS permission", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
                Text(
                    if (startBlocked) "This phone cannot send SMS without this permission. Allow it first, then tap Start sending."
                    else "This phone is connected to ${school.ifBlank { "your school" }}, but Android has not allowed it to send SMS yet. No SMS will be sent until you allow it.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Button(onClick = onAllow, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Text("Allow SMS") }
        if (!showHelp) {
            TextButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Text("“Allow” not showing or not working?") }
        } else {
            HorizontalDivider()
            Text("If Allow is not visible or SMS stays off", style = MaterialTheme.typography.titleSmall)
            NumberedStep(1, "Tap Open app info below.")
            NumberedStep(2, "Tap the three dots ⋮ at the top-right corner and choose “Allow restricted settings”. Confirm with your phone's PIN or fingerprint if asked.")
            NumberedStep(3, "Go back to App info, tap Permissions → SMS → Allow.")
            NumberedStep(4, "Come back to this app. Sending starts by itself.")
            SoftButton(onClick = onAppInfo, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Text("Open app info") }
            Text("Common reasons SMS is off", style = MaterialTheme.typography.titleSmall)
            listOf(
                "Android 13 and newer block SMS for apps installed from a website until “Allow restricted settings” is on (steps above). The ⋮ menu appears only after you have tried to allow SMS once.",
                "“Don't allow” was tapped twice, so Android stopped asking. Allow it from App info → Permissions → SMS.",
                "A phone cleaner, security or battery app removed the permission. Allow it again and keep TaleemERP SMS out of that app's list.",
                "On some phones (Xiaomi, Oppo, Vivo, Realme) also allow “Send SMS” in the phone's own Security / Permissions app.",
            ).forEach { reason ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("•")
                    Text(reason, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Steps for the phone's own power manager, which can stop the app when the screen is off. */
internal object ScreenOffSteps {
    private val tecno = listOf(
        "Open Phone Master (or Settings → App management) → Auto-start → turn on TaleemERP SMS.",
        "Settings → Battery → App battery management (or Power saving) → TaleemERP SMS → No restrictions / Allow background running.",
        "Open recent apps, then pull the TaleemERP SMS card down (or tap its lock) so it is locked.",
    )
    private val xiaomi = listOf(
        "Settings → Apps → TaleemERP SMS → Autostart → on.",
        "Same page → Battery saver → No restrictions.",
        "Open recent apps, long-press TaleemERP SMS and tap the lock.",
    )
    private val oppo = listOf(
        "Settings → Battery → App battery management → TaleemERP SMS → allow background activity and auto launch.",
        "Open recent apps and lock TaleemERP SMS (pull it down or use its menu).",
    )
    private val samsung = listOf(
        "Settings → Battery → Background usage limits → Never sleeping apps → add TaleemERP SMS.",
        "Make sure TaleemERP SMS is not in Sleeping or Deep sleeping apps.",
    )
    private val other = listOf(
        "Settings → Apps → TaleemERP SMS → Battery → Unrestricted (or allow background use).",
        "If your phone has an Auto-start or app-lock option, turn it on for TaleemERP SMS.",
    )

    fun forMaker(maker: String): Pair<String, List<String>> = when (maker.lowercase().trim()) {
        "tecno", "infinix", "itel", "transsion" -> "TECNO / Infinix / itel" to tecno
        "xiaomi", "redmi", "poco" -> "Xiaomi / Redmi / POCO" to xiaomi
        "oppo", "realme", "oneplus", "vivo" -> "Oppo / Realme / Vivo" to oppo
        "samsung" -> "Samsung" to samsung
        else -> "Your phone" to other
    }
}

@Composable
private fun ScreenOffHelp() {
    var open by rememberSaveable { mutableStateOf(false) }
    val (label, steps) = ScreenOffSteps.forMaker(android.os.Build.MANUFACTURER ?: "")
    SoftCard {
        Text("Keep sending with the screen off", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text("If the website says “not seen for a while” when the screen is off, the phone's power saver is stopping this app. Keep the phone on charge and do these steps once.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AnimatedVisibility(open) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                steps.forEachIndexed { i, step -> NumberedStep(i + 1, step) }
            }
        }
        TextButton(onClick = { open = !open }, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (open) "Hide steps" else "Show steps for $label") }
    }
}
