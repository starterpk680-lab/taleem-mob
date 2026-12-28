package store.taleemerp.app.ui.profile

import android.app.Activity
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import store.taleemerp.app.BuildConfig
import store.taleemerp.app.look.TextSize
import store.taleemerp.app.look.TextSizeSheet
import store.taleemerp.app.look.TextSizes
import store.taleemerp.app.look.textScale
import store.taleemerp.app.push.PushManager
import store.taleemerp.app.ui.home.HomeUi
import store.taleemerp.app.ui.home.HomeViewModel
import store.taleemerp.app.ui.notifications.PushProblem
import store.taleemerp.app.ui.notifications.openAppNotificationSettings
import store.taleemerp.app.ui.notifications.pushProblem
import store.taleemerp.app.ui.notifications.rememberNotificationsAllowed
import store.taleemerp.app.ui.parent.part
import store.taleemerp.core.data.Account
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.HeroPage
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SchoolLogo
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.Selector
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.ticking
import store.taleemerp.core.network.Me
import store.taleemerp.core.update.UpdateState

/** What can be done on the profile page. */
interface ProfileActions {
    fun switchTo(account: String) {}
    fun addSchool() {}
    fun theme(mode: ThemeMode) {}
    fun textSize(size: TextSize) {}
    fun notificationSettings() {}
    fun reminders(evening: Boolean? = null, morning: Boolean? = null) {}
    fun password() {}
    fun signOutPhone(id: Long) {}
    fun signOut() {}
    fun checkUpdate() {}

    /** Five taps on the version number. */
    fun checkSmoothness() {}
}

@Composable
fun ProfileScreen(vm: HomeViewModel, onAddSchool: () -> Unit, onChangePassword: () -> Unit, onSwitched: () -> Unit, onSignedOut: (Boolean) -> Unit) {
    val me by vm.me.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val theme by vm.theme.collectAsStateWithLifecycle()
    val (accounts, activeKey) = vm.accounts.collectAsStateWithLifecycle().value
    val context = LocalContext.current
    val app = (context.applicationContext as? store.taleemerp.app.TaleemApp)?.container
    val updater = app?.updater
    val update by (updater?.state ?: remember { MutableStateFlow(UpdateState.Idle) }).collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { vm.loadDevices() }
    val problem = pushProblem(PushManager.inBuild, me?.push, rememberNotificationsAllowed())
    val texts = remember { TextSizes(context) }
    var textSize by remember { mutableStateOf(texts.chosen) }
    val phone = ((context as? Activity)?.baseContext ?: context).resources.configuration
    val actions = remember(vm, updater) {
        object : ProfileActions {
            override fun switchTo(account: String) { vm.switchTo(account, onSwitched) }
            override fun addSchool() = onAddSchool()
            override fun theme(mode: ThemeMode) { vm.setTheme(mode) }
            override fun textSize(size: TextSize) { (context as? Activity)?.let { texts.choose(size, it); textSize = size } }
            override fun notificationSettings() = openAppNotificationSettings(context)
            override fun reminders(evening: Boolean?, morning: Boolean?) { vm.setReminders(evening, morning) }
            override fun password() = onChangePassword()
            override fun signOutPhone(id: Long) { vm.signOutDevice(id) }
            override fun signOut() { vm.signOut(onSignedOut) }
            override fun checkUpdate() { scope.launch { updater?.check(force = true) } }
            override fun checkSmoothness() { (context as? Activity)?.let { app?.smoothness?.start(it) } }
        }
    }
    val updateText = if (updater == null) null else when (update) {
        is UpdateState.Checking -> "Checking…"
        is UpdateState.UpToDate -> "You have the latest version"
        else -> "Check for updates"
    }
    ProfileContent(me, ui, theme, accounts, activeKey, problem, actions, updateText, textSize) { texts.scale(phone, it) }
}

/** Who is signed in, their schools, how the app looks, notifications, password and phones, and the way out. */
@Composable
fun ProfileContent(me: Me?, ui: HomeUi, theme: ThemeMode, accounts: List<Account>, activeKey: String?, problem: PushProblem?, actions: ProfileActions, updateText: String? = null, textSize: TextSize = TextSize.Fit, scaleOf: (TextSize) -> Float = { textScale(it, phone = 1f, width = 360) }) {
    var leaving by rememberSaveable { mutableStateOf(false) }
    var phone by rememberSaveable { mutableStateOf<Long?>(null) }
    var sizes by rememberSaveable { mutableStateOf(false) }
    HeroPage("Profile", hero = { Who(me) }) {
        part("schools", gap = 0.dp) {
            Rows("Schools") {
                accounts.forEach { a ->
                    row {
                        ListRow(a.schoolName, text = "${a.userName}, ${a.roleLabel}", picture = { SchoolLogo(a.schoolName, a.schoolLogo, size = 42.dp) }, onClick = if (a.key != activeKey) ({ actions.switchTo(a.key) }) else null) {
                            if (a.key == activeKey) Icon(TkIcons.Tick, "Open now", Modifier.size(22.dp), tint = LocalTaleemColors.current.link)
                        }
                    }
                }
                row { ListRow("Add another school", text = "For children in more than one school", picture = { IconTile(TkIcons.Plus) }, onClick = actions::addSchool) { Arrow() } }
            }
        }
        part("look") {
            SectionHeader("Appearance")
            val modes = listOf(ThemeMode.System, ThemeMode.Light, ThemeMode.Dark)
            Selector(listOf("As the phone", "Light", "Dark"), modes.indexOf(theme), { actions.theme(modes[it]) })
            TCard(padding = RowsPadding, spacing = 0.dp) { ListRow("Text size", text = textSize.label, picture = { IconTile(TkIcons.Letters) }, onClick = { sizes = true }) { Arrow() } }
        }
        part("notifications") { Notifications(me, ui, problem, actions) }
        part("security") {
            Rows("Security") {
                row { ListRow("Change password", picture = { IconTile(TkIcons.Key, accent = Accent.Gold) }, onClick = actions::password) { Arrow() } }
                ui.devices.orEmpty().forEach { d ->
                    row {
                        ListRow(
                            d.deviceModel ?: d.name, picture = { IconTile(TkIcons.Mobile) },
                            text = listOfNotNull(d.osVersion, d.appVersion?.let { "app $it" }, if (d.push) "notifications on" else null).joinToString(", "),
                        ) { if (d.current) Pill("This phone", PillTone.Good) else TextButton(onClick = { phone = d.id }, modifier = Modifier.heightIn(min = Dimens.Touch)) { Text("Sign out") } }
                    }
                }
            }
            ui.devicesError?.let { ErrorNote(it) }
        }
        part("out") {
            TCard(onClick = { leaving = true }) {
                Row(Modifier.fillMaxWidth().heightIn(min = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    Icon(TkIcons.LogOut, null, Modifier.size(22.dp), tint = LocalTaleemColors.current.danger)
                    Text("Log out", style = MaterialTheme.typography.titleMedium, color = LocalTaleemColors.current.danger)
                }
            }
        }
        part("version") {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                var taps by remember { mutableIntStateOf(0) }
                Text("TaleemERP ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", Modifier.pointerInput(Unit) { detectTapGestures { if (++taps == 5) { taps = 0; actions.checkSmoothness() } } }.padding(vertical = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                updateText?.let { TextButton(onClick = actions::checkUpdate, enabled = it != "Checking…") { Text(it) } }
            }
        }
    }
    TextSizeSheet(sizes, textSize, scaleOf, asking = false, onChoose = { sizes = false; actions.textSize(it) }, onClose = { sizes = false })
    if (leaving) ConfirmBox("Log out of ${me?.school?.name ?: "this school"}?", "You will need your password to sign in again on this phone.", "Log out", onConfirm = { leaving = false; actions.signOut() }, onDismiss = { leaving = false })
    phone?.let { id ->
        ConfirmBox("Sign out this phone?", "${ui.devices?.firstOrNull { it.id == id }?.let { it.deviceModel ?: it.name } ?: "It"} will need the password again.", "Sign out", onConfirm = { phone = null; actions.signOutPhone(id) }, onDismiss = { phone = null })
    }
}

@Composable
private fun Who(me: Me?) = Row(Modifier.fillMaxWidth().heightIn(min = 92.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    if (me == null) return@Row
    if (LocalDensity.current.fontScale <= 1.4f) Avatar(me.user.name, 72.dp, selected = true)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(me.user.name, style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Text(listOf(me.user.roleLabel, me.school.name).filter { it.isNotBlank() }.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted)
        listOfNotNull(me.user.phone, me.user.email, me.user.username).firstOrNull()?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted) }
    }
}

@Composable
private fun Notifications(me: Me?, ui: HomeUi, problem: PushProblem?, actions: ProfileActions) {
    val family = me?.user?.userType == "parent" || me?.user?.userType == "student"
    Rows("Notifications") {
        row {
            ListRow(
                if (problem == null) "Notifications are on" else "Notifications are off", onClick = actions::notificationSettings,
                picture = { IconTile(if (problem == null) TkIcons.Bell else TkIcons.BellOff, accent = if (problem == null) Accent.Green else Accent.Gold) },
                text = when (problem) {
                    null -> "Choose in the phone's settings which kinds make a sound."
                    PushProblem.PermissionOff -> "They are turned off for this app on your phone. Tap to turn them on."
                    PushProblem.ServerNotSetUp -> "The school's server has not switched them on yet."
                    PushProblem.NotInBuild -> "This version of the app was built without them."
                },
            ) { Arrow() }
        }
        if (problem == null && store.taleemerp.app.push.Notifier.hidesBanners(android.os.Build.MANUFACTURER)) row {
            ListRow(
                "Banners over other apps", onClick = actions::notificationSettings, picture = { IconTile(TkIcons.Mobile, accent = Accent.Gold) },
                text = "This phone may keep them off. Tap, then switch on Banner (or Floating) for TaleemERP.",
            ) { Arrow() }
        }
        val r = me?.reminders ?: return@Rows
        if (r.evening) row { Reminder("Evening, ${clock(r.eveningTime)}", if (family) "Homework due tomorrow" else "Hand-ins waiting to be checked", me.preferences.remindersEvening) { actions.reminders(evening = it) } }
        if (r.morning && family) row { Reminder("Morning, ${clock(r.morningTime)}", "Homework due today", me.preferences.remindersMorning) { actions.reminders(morning = it) } }
    }
    ui.prefsError?.let { ErrorNote(it) }
}

@Composable
private fun Reminder(title: String, text: String, on: Boolean, onChange: (Boolean) -> Unit) = ListRow(
    title, Modifier.toggleable(on, role = Role.Switch, onValueChange = ticking(onChange)), text = text, picture = { IconTile(TkIcons.Clock) },
) { Switch(checked = on, onCheckedChange = null) }

@Composable
private fun Arrow() = Icon(TkIcons.Forward, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)

/** The rows of one card, collected first, so a line stands between any two and nowhere else. */
private class RowsScope { val rows = mutableListOf<@Composable () -> Unit>(); fun row(content: @Composable () -> Unit) { rows += content } }

@Composable
private fun Rows(title: String, build: RowsScope.() -> Unit) {
    SectionHeader(title)
    val scope = RowsScope().apply(build)
    TCard(padding = RowsPadding, spacing = 0.dp) {
        scope.rows.forEachIndexed { i, row -> if (i > 0) ListDivider(); row() }
    }
}

/** "20:00" → "8:00 PM". */
internal fun clock(hhmm: String): String {
    val (h, m) = hhmm.split(":").let { (it.getOrNull(0)?.toIntOrNull() ?: 0) to (it.getOrNull(1) ?: "00") }
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "$h12:$m ${if (h < 12) "AM" else "PM"}"
}
