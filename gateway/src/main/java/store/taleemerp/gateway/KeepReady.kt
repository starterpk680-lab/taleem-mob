package store.taleemerp.gateway

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TkIcons

/**
 * Phone makers' own "auto-start" / background screens. Xiaomi, Oppo, Vivo, TECNO, Infinix
 * and Huawei stop apps that are not allowed here, even when Android itself would let them run,
 * which is why the SMS app "falls asleep until it is opened". The screens move between phone
 * versions, so each is tried in turn and App info is the last resort.
 */
internal object MakerSettings {
    private val screens: Map<String, List<Pair<String, String>>> = mapOf(
        "xiaomi" to listOf(
            "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
            "com.miui.securitycenter" to "com.miui.powercenter.PowerSettings",
        ),
        "oppo" to listOf(
            "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
            "com.oppo.safe" to "com.oppo.safe.permission.startup.StartupAppListActivity",
            "com.coloros.oppoguardelf" to "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity",
        ),
        "vivo" to listOf(
            "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
            "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
            "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager",
        ),
        "transsion" to listOf(
            "com.transsion.phonemaster" to "com.cyin.himgr.autostart.AutoStartActivity",
            "com.transsion.phonemaster" to "com.cyin.himgr.powermanager.views.activity.PowerManagerActivity",
        ),
        "huawei" to listOf(
            "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "com.huawei.systemmanager" to "com.huawei.systemmanager.optimize.process.ProtectActivity",
        ),
        "samsung" to listOf(
            "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity",
            "com.samsung.android.sm" to "com.samsung.android.sm.battery.ui.BatteryActivity",
        ),
        "oneplus" to listOf(
            "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity",
        ),
        "asus" to listOf(
            "com.asus.mobilemanager" to "com.asus.mobilemanager.entry.FunctionActivity",
        ),
    )

    /** Which group a phone maker belongs to (null = plain Android, no extra screen). */
    fun group(maker: String): String? = when (maker.lowercase().trim()) {
        "xiaomi", "redmi", "poco" -> "xiaomi"
        "oppo", "realme" -> "oppo"
        "vivo", "iqoo" -> "vivo"
        "tecno", "infinix", "itel", "transsion" -> "transsion"
        "huawei", "honor" -> "huawei"
        "samsung" -> "samsung"
        "oneplus" -> "oneplus"
        "asus" -> "asus"
        else -> null
    }

    fun hasScreen(maker: String): Boolean = group(maker) != null

    /** The maker screens to try for this phone, most likely first. */
    fun candidates(maker: String): List<Pair<String, String>> = screens[group(maker)].orEmpty()

    /** Opens the maker's auto-start screen, or App info when none opens. */
    fun open(context: Context, maker: String = android.os.Build.MANUFACTURER ?: "") {
        for ((pkg, cls) in candidates(maker)) {
            val ok = runCatching {
                context.startActivity(Intent().setComponent(ComponentName(pkg, cls)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
            if (ok) return
        }
        runCatching {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** One thing the phone needs so SMS go out while it sleeps. */
internal data class ReadyStep(
    val title: String,
    val body: String,
    val done: Boolean,
    val action: String? = null,
    val onAction: () -> Unit = {},
    /** Android cannot tell us; the person ticks it after doing it. */
    val onMark: ((Boolean) -> Unit)? = null,
)

/** The steps for this phone, in order. Pure so it can be tested. */
internal fun readySteps(
    maker: String,
    batteryFree: Boolean,
    notifications: Boolean,
    wakeReady: Boolean,
    wakeProblem: String?,
    autostartDone: Boolean,
    lockedDone: Boolean,
    onBattery: () -> Unit = {},
    onNotifications: () -> Unit = {},
    onAutostart: () -> Unit = {},
    onMarkAutostart: (Boolean) -> Unit = {},
    onMarkLocked: (Boolean) -> Unit = {},
    backgroundData: Boolean = true,
    onBackgroundData: () -> Unit = {},
    /** The phone has a screen lock (PIN, pattern…). */
    screenLock: Boolean = false,
    unlockNoted: Boolean = false,
    onMarkUnlock: (Boolean) -> Unit = {},
): List<ReadyStep> = buildList {
    add(ReadyStep("No battery limits", "Android may not stop TaleemERP SMS to save battery.", batteryFree, if (batteryFree) null else "Allow", onBattery))
    add(ReadyStep("Background internet", "Data Saver is on and blocks TaleemERP SMS from the internet while it is in the background, so it wakes up but cannot collect SMS. Allow \"Unrestricted data\" (or \"Background data\") for it.", backgroundData, if (backgroundData) null else "Allow", onBackgroundData))
    add(ReadyStep("Notifications allowed", "Android keeps an app working in the background when its small notification may show.", notifications, if (notifications) null else "Allow", onNotifications))
    if (MakerSettings.hasScreen(maker)) {
        val (label, steps) = ScreenOffSteps.forMaker(maker)
        add(ReadyStep("$label: auto-start on", steps.first() + " Then come back and tick this.", autostartDone, "Open settings", onAutostart, onMarkAutostart))
    }
    add(ReadyStep("Locked in recent apps", "Open recent apps and lock TaleemERP SMS (long-press it or pull it down), so clearing recent apps does not close it.", lockedDone, null, {}, onMarkLocked))
    if (screenLock && maker.isEmpty()) {
        add(ReadyStep("After a restart, unlock it once", "This phone has a screen lock. After a restart Android starts no app until it was unlocked once, so SMS wait. Tick this when everyone who uses the phone knows.", unlockNoted, null, {}, onMarkUnlock))
    }
    add(ReadyStep("Wake-ups from the school", wakeProblem ?: "The website can wake this phone when SMS are waiting. Test it on the website: SMS settings → Test wake-up.", wakeReady))
}

/** "Keep this phone ready": what makes SMS go out while the phone sleeps, with live ticks. */
@Composable
internal fun KeepReadyCard(steps: List<ReadyStep>) {
    val done = steps.count { it.done }
    var open by rememberSaveable { mutableStateOf(done < steps.size) }
    val colors = LocalTaleemColors.current
    SoftCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Keep this phone ready", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    if (done == steps.size) "All done. SMS go out even while the phone sleeps." else "$done of ${steps.size} done. Phones stop apps to save battery; these steps stop that.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        LinearProgressIndicator(progress = { done / steps.size.toFloat() }, modifier = Modifier.heightIn(min = 6.dp), color = if (done == steps.size) colors.good else colors.attention, trackColor = colors.track, drawStopIndicator = {})
        if (open) {
            steps.forEach { step ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        if (step.done) TkIcons.Done else TkIcons.Ring,
                        contentDescription = if (step.done) "Done" else "Not done",
                        tint = if (step.done) colors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(step.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        if (!step.done) Text(step.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (step.action != null && !step.done) SoftButton(onClick = step.onAction, modifier = Modifier.heightIn(min = 44.dp)) { Text(step.action) }
                            step.onMark?.let { mark ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = step.done, onCheckedChange = mark)
                                    Text("Done", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
        TextButton(onClick = { open = !open }, modifier = Modifier.heightIn(min = 48.dp)) { Text(if (open) "Hide" else "Show the steps") }
    }
}
