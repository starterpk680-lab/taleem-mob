package store.taleemerp.app.ui.notifications

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.taleemerp.app.push.Notifier
import store.taleemerp.app.push.PushManager
import store.taleemerp.app.ui.parent.InfoCard
import store.taleemerp.app.ui.parent.LazyScreenFrame
import store.taleemerp.app.ui.parent.LoadMoreNearEnd
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.Paging
import store.taleemerp.app.ui.parent.parts
import store.taleemerp.app.ui.parent.showMore
import store.taleemerp.core.data.Resource
import store.taleemerp.core.network.NotificationItem
import store.taleemerp.core.network.PushStatus
import store.taleemerp.core.util.Formats

/** Why this phone may not get instant notifications, in plain words (null = all good). */
enum class PushProblem { NotInBuild, ServerNotSetUp, PermissionOff }

fun pushProblem(inBuild: Boolean, server: PushStatus?, allowed: Boolean): PushProblem? = when {
    !inBuild -> PushProblem.NotInBuild
    !allowed -> PushProblem.PermissionOff
    server != null && !server.available -> PushProblem.ServerNotSetUp
    else -> null
}

fun iconForType(type: String): ImageVector = when (type) {
    "homework" -> Icons.AutoMirrored.Outlined.Assignment
    "diary" -> Icons.Outlined.EditNote
    "notice" -> Icons.Outlined.Campaign
    "result" -> Icons.Outlined.WorkspacePremium
    "fees" -> Icons.Outlined.Payments
    "attendance" -> Icons.Outlined.EventAvailable
    "reminder" -> Icons.Outlined.Alarm
    else -> Icons.Outlined.NotificationsNone
}

/** Re-checks the phone's notification setting whenever the screen comes back (e.g. from Settings). */
@Composable
fun rememberNotificationsAllowed(): Boolean {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    return remember(tick) { Notifier.allowed(context) }
}

fun openAppNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= 26) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    }
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/**
 * Asks to turn notifications on, with the reason first. On Android 13+ the
 * system permission is asked once; after that (or on older phones) the
 * button opens the app's notification settings.
 */
@Composable
fun PushCard(problem: PushProblem?, onDone: () -> Unit = {}) {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (!granted) openAppNotificationSettings(context); onDone() }
    if (problem == null) return
    val (title, text) = when (problem) {
        PushProblem.PermissionOff -> "Turn on notifications" to "Get diary, homework and notices the moment the school sends them — like a message, even on slow internet."
        PushProblem.ServerNotSetUp -> "Instant notifications are not active yet" to "Your school's TaleemERP server has not switched on phone notifications yet. New items still appear in this list."
        PushProblem.NotInBuild -> "Instant notifications are off in this version" to "This test version of the app was built without notifications. New items still appear in this list."
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(if (problem == PushProblem.PermissionOff) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff, null, tint = MaterialTheme.colorScheme.primary)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(text, style = MaterialTheme.typography.bodySmall)
                if (problem == PushProblem.PermissionOff) {
                    Button(onClick = {
                        if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else openAppNotificationSettings(context)
                    }) { Text("Turn on") }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(vm: NotificationsViewModel, server: PushStatus?, onOpen: (NotificationItem) -> Unit) {
    val res by vm.list.collectAsStateWithLifecycle()
    val paging by vm.paging.collectAsStateWithLifecycle()
    val allowed = rememberNotificationsAllowed()
    LaunchedEffect(Unit) { vm.load() }
    NotificationsContent(res, paging.more, pushProblem(PushManager.inBuild, server, allowed), { vm.load() }, vm::loadMore, { vm.markRead(null) }, { n -> vm.markRead(n.id); onOpen(n) }, paging)
}

@Composable
fun NotificationsContent(
    res: Resource<List<NotificationItem>>,
    hasMore: Boolean,
    problem: PushProblem?,
    onRefresh: () -> Unit,
    onMore: () -> Unit,
    onReadAll: () -> Unit,
    onOpen: (NotificationItem) -> Unit,
    paging: Paging = Paging(hasMore),
) {
    val list = rememberLazyListState()
    LoadMoreNearEnd(list, paging, onMore = onMore)
    LazyScreenFrame(res, onRefresh, state = list, header = {
        PushCard(problem)
        if (res.data.orEmpty().any { !it.read }) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClick = onReadAll) { Text("Mark all as read") } }
        }
    }, empty = { it.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.NotificationsNone, "No notifications yet", "Diary, homework, notices and results from the school appear here.")
    }) { items ->
        parts(items, "note", { it.id }) { n -> NotificationRow(n) { onOpen(n) } }
        showMore(paging, label = "Show older", onMore = onMore)
    }
}

@Composable
private fun NotificationRow(n: NotificationItem, onClick: () -> Unit) {
    InfoCard(onClick = onClick) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)), contentAlignment = Alignment.Center) {
                Icon(iconForType(n.type), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = if (n.read) FontWeight.Normal else FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                n.body?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                Formats.isoMillis(n.createdAt)?.let { Text(Formats.ago(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (!n.read) Surface(Modifier.padding(top = 6.dp).size(9.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primary) {}
        }
    }
}

/**
 * Asks once, after sign-in, whether to turn notifications on, explaining why
 * before Android's own question. "Not now" is remembered; Profile and the
 * Notifications screen still offer it later.
 */
@Composable
fun PushPrompt(available: Boolean) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("push", Context.MODE_PRIVATE) }
    var show by remember { androidx.compose.runtime.mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(available) {
        show = available && PushManager.inBuild && Build.VERSION.SDK_INT >= 33 && !Notifier.allowed(context) && !prefs.getBoolean("asked", false)
    }
    if (!show) return
    val done = { prefs.edit().putBoolean("asked", true).apply(); show = false }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = done,
        icon = { Icon(Icons.Outlined.NotificationsActive, null) },
        title = { Text("Get school updates instantly?") },
        text = { Text("Diary, homework, results and notices arrive the moment the school sends them, like a message — even on slow internet. You can choose which kinds make a sound.") },
        confirmButton = { Button(onClick = { done(); if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Turn on") } },
        dismissButton = { TextButton(onClick = done) { Text("Not now") } },
    )
}
