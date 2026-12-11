package store.taleemerp.app.ui.profile

import kotlinx.coroutines.launch

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.taleemerp.app.BuildConfig
import store.taleemerp.app.ui.home.HomeViewModel
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.InitialsAvatar
import store.taleemerp.core.designsystem.SchoolLogo
import store.taleemerp.core.designsystem.ThemeMode

@Composable
fun ProfileScreen(vm: HomeViewModel, onAddSchool: () -> Unit, onChangePassword: () -> Unit, onSignedOut: (Boolean) -> Unit) {
    val me by vm.me.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val theme by vm.theme.collectAsStateWithLifecycle()
    val (accounts, activeKey) = vm.accounts.collectAsStateWithLifecycle().value
    var confirmSignOut by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.loadDevices() }

    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            me?.let { m ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        InitialsAvatar(m.user.name, size = 56.dp)
                        Column(Modifier.weight(1f)) {
                            Text(m.user.name, style = MaterialTheme.typography.titleLarge)
                            Text(m.user.roleLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            listOfNotNull(m.user.phone, m.user.email, m.user.username).firstOrNull()?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            Section("School accounts") {
                accounts.forEach { a ->
                    ListItem(
                        headlineContent = { Text(a.schoolName) },
                        supportingContent = { Text("${a.userName} · ${a.roleLabel}") },
                        leadingContent = { SchoolLogo(a.schoolName, a.schoolLogo, size = 40.dp) },
                        trailingContent = { if (a.key == activeKey) Icon(Icons.Outlined.CheckCircle, "Active", tint = MaterialTheme.colorScheme.primary) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.clickable(enabled = a.key != activeKey) { vm.switchTo(a.key) {} },
                    )
                }
                ListItem(
                    headlineContent = { Text("Add another school") },
                    supportingContent = { Text("For parents with children in more than one school") },
                    leadingContent = { Icon(Icons.Outlined.Add, null, tint = MaterialTheme.colorScheme.primary) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.clickable(onClick = onAddSchool),
                )
            }

            Section("Appearance") {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(12.dp)) {
                    val options = listOf(ThemeMode.System to "System", ThemeMode.Light to "Light", ThemeMode.Dark to "Dark")
                    options.forEachIndexed { i, (mode, label) ->
                        SegmentedButton(selected = theme == mode, onClick = { vm.setTheme(mode) }, shape = SegmentedButtonDefaults.itemShape(i, options.size)) { Text(label) }
                    }
                }
            }

            Section("Notifications") {
                val allowed = store.taleemerp.app.ui.notifications.rememberNotificationsAllowed()
                val context = androidx.compose.ui.platform.LocalContext.current
                val problem = store.taleemerp.app.ui.notifications.pushProblem(store.taleemerp.app.push.PushManager.inBuild, me?.push, allowed)
                ListItem(
                    headlineContent = { Text(if (problem == null) "Instant notifications are on" else "Instant notifications are off") },
                    supportingContent = {
                        Text(
                            when (problem) {
                                null -> "Diary, homework and notices arrive the moment the school sends them. Choose which kinds make a sound in phone settings."
                                store.taleemerp.app.ui.notifications.PushProblem.PermissionOff -> "Notifications are turned off for this app on your phone."
                                store.taleemerp.app.ui.notifications.PushProblem.ServerNotSetUp -> "The school's server has not switched on phone notifications yet."
                                store.taleemerp.app.ui.notifications.PushProblem.NotInBuild -> "This version of the app was built without notifications."
                            },
                        )
                    },
                    leadingContent = { Icon(if (problem == null) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff, null) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.clickable { store.taleemerp.app.ui.notifications.openAppNotificationSettings(context) },
                )
                me?.let { m ->
                    val r = m.reminders
                    if (r.evening || r.morning) {
                        HorizontalDivider()
                        Text("Homework reminders", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp))
                        if (r.evening) ReminderSwitch("Evening · ${clock(r.eveningTime)}", if (m.user.userType == "parent" || m.user.userType == "student") "Homework due tomorrow" else "Hand-ins waiting to be checked", m.preferences.remindersEvening) { vm.setReminders(evening = it) }
                        if (r.morning && (m.user.userType == "parent" || m.user.userType == "student")) ReminderSwitch("Morning · ${clock(r.morningTime)}", "Homework due today", m.preferences.remindersMorning) { vm.setReminders(morning = it) }
                        ui.prefsError?.let { ErrorNote(it, Modifier.padding(12.dp)) }
                    }
                }
            }

            Section("Security") {
                ListItem(
                    headlineContent = { Text("Change password") },
                    leadingContent = { Icon(Icons.Outlined.Key, null) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.clickable(onClick = onChangePassword),
                )
                HorizontalDivider()
                Text("Phones signed in", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp))
                ui.devicesError?.let { ErrorNote(it, Modifier.padding(12.dp)) }
                ui.devices?.forEach { d ->
                    ListItem(
                        headlineContent = { Text(d.deviceModel ?: d.name) },
                        supportingContent = { Text(listOfNotNull(d.osVersion, d.appVersion?.let { "App $it" }, if (d.push) "Notifications on" else null, if (d.current) "This phone" else null).joinToString(" · ")) },
                        leadingContent = { Icon(Icons.Outlined.PhoneAndroid, null) },
                        trailingContent = { if (!d.current) TextButton(onClick = { vm.signOutDevice(d.id) }) { Text("Sign out") } },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    )
                }
            }

            Section(null) {
                ListItem(
                    headlineContent = { Text("Sign out of ${me?.school?.name ?: "this school"}", color = MaterialTheme.colorScheme.error) },
                    leadingContent = { Icon(Icons.AutoMirrored.Outlined.Logout, null, tint = MaterialTheme.colorScheme.error) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.clickable { confirmSignOut = true },
                )
            }

            val context = androidx.compose.ui.platform.LocalContext.current
            val updater = (context.applicationContext as? store.taleemerp.app.TaleemApp)?.container?.updater
            val upd by (updater?.state ?: kotlinx.coroutines.flow.MutableStateFlow(store.taleemerp.core.update.UpdateState.Idle)).collectAsStateWithLifecycle()
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            Column(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("TaleemERP ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (updater != null) {
                    androidx.compose.material3.TextButton(onClick = { scope.launch { updater.check(force = true) } }, enabled = upd !is store.taleemerp.core.update.UpdateState.Checking) {
                        Text(
                            when (upd) {
                                is store.taleemerp.core.update.UpdateState.Checking -> "Checking…"
                                is store.taleemerp.core.update.UpdateState.UpToDate -> "You have the latest version · Check again"
                                else -> "Check for updates"
                            },
                        )
                    }
                }
            }
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out?") },
            text = { Text("You will need your password to sign in again on this phone.") },
            confirmButton = { TextButton(onClick = { confirmSignOut = false; vm.signOut(onSignedOut) }) { Text("Sign out") } },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Section(title: String?, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        title?.let { Text(it, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp)) }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column { content() }
        }
    }
}

@Composable
private fun ReminderSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(Icons.Outlined.Alarm, null) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
    )
}

/** "20:00" → "8:00 PM". */
internal fun clock(hhmm: String): String {
    val (h, m) = hhmm.split(":").let { (it.getOrNull(0)?.toIntOrNull() ?: 0) to (it.getOrNull(1) ?: "00") }
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "$h12:$m ${if (h < 12) "AM" else "PM"}"
}
