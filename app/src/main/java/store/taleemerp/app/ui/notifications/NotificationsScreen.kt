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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.taleemerp.app.push.Notifier
import store.taleemerp.app.push.PushManager
import store.taleemerp.app.ui.parent.LoadMoreNearEnd
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.Paging
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.showMore
import store.taleemerp.app.ui.teacher.dayLabel
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.Selector
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TkIcons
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
    "homework" -> TkIcons.Book
    "diary" -> TkIcons.Diary
    "notice" -> TkIcons.Megaphone
    "result" -> TkIcons.Star
    "fees" -> TkIcons.Cash
    "attendance" -> TkIcons.Attendance
    "reminder" -> TkIcons.Clock
    "chat" -> TkIcons.Chat
    else -> TkIcons.Bell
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
    TCard(padding = RowsPadding, spacing = 0.dp) {
        ListRow(title, text = text, picture = { IconTile(if (problem == PushProblem.PermissionOff) TkIcons.Bell else TkIcons.BellOff, accent = Accent.Gold) })
        if (problem == PushProblem.PermissionOff) Button(
            onClick = { if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else openAppNotificationSettings(context) },
            modifier = Modifier.padding(start = 74.dp, end = 16.dp, bottom = 14.dp).heightIn(min = Dimens.Touch),
        ) { Text("Turn on") }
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

/** What the list can be narrowed to: the name, and what the server calls it. */
private val KINDS = listOf(
    "Homework" to setOf("homework", "reminder"), "Diary" to setOf("diary"), "Fees" to setOf("fees"), "Attendance" to setOf("attendance"),
    "Results" to setOf("result"), "Notices" to setOf("notice"), "Chats" to setOf("chat"),
)

private fun accentForType(type: String): Accent = when (type) {
    "homework", "result", "attendance", "notice" -> Accent.Gold
    else -> Accent.Green
}

/** What the school told this person, by day. A tap opens the screen it is about. */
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
    val all = res.data.orEmpty()
    // Only kinds that are there can be chosen.
    val kinds = remember(all) { KINDS.filter { (_, types) -> all.any { it.type in types } } }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val kind = kinds.firstOrNull { it.first == chosen }
    val days = remember(all, kind) {
        all.filter { kind == null || it.type in kind.second }.groupBy { Formats.isoMillis(it.createdAt)?.let(Formats::dayOf) }.toList()
    }
    val list = rememberLazyListState()
    // With one kind chosen, older ones come on a tap: the next page may hold none of them.
    LoadMoreNearEnd(list, if (kind == null) paging else paging.copy(more = false), onMore = onMore)
    val header: (@Composable ColumnScope.() -> Unit)? = if (problem == null && kinds.size < 2) null else ({
        PushCard(problem)
        if (kinds.size > 1) Selector(listOf("All") + kinds.map { it.first }, kinds.indexOf(kind) + 1, { chosen = kinds.getOrNull(it - 1)?.first })
    })
    TitleFrame("Notifications", res, onRefresh, state = list, header = header, empty = { it.isEmpty() }, emptyContent = {
        NothingHere(TkIcons.Bell, "No notifications yet", "Diary, homework, notices and results from the school appear here.")
    }) {
        val today = Formats.today()
        days.forEachIndexed { i, (day, items) ->
            part("day:$day", contentType = "day") {
                SectionHeader(day?.let { dayLabel(it, today) } ?: "Earlier", link = if (i == 0 && all.any { !it.read }) "Mark all as read" else null, onLink = onReadAll)
            }
            cardRows(items, "note:$day", { it.id }, contentType = "note", padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { n -> NotificationRow(n) { onOpen(n) } }
        }
        showMore(paging, label = "Show older", onMore = onMore)
    }
}

@Composable
private fun NotificationRow(n: NotificationItem, onClick: () -> Unit) = ListRow(
    n.title, text = n.body, picture = { IconTile(iconForType(n.type), accent = accentForType(n.type)) }, onClick = onClick,
) {
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        n.createdAt?.let { at -> Text(remember(at) { Formats.time(at).orEmpty() }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (!n.read) Box(Modifier.size(9.dp).clip(CircleShape).background(LocalTaleemColors.current.good).semantics { contentDescription = "New" })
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
    ConfirmBox(
        "Get school updates instantly?",
        "Diary, homework, results and notices arrive the moment the school sends them, like a message — even on slow internet. You can choose which kinds make a sound.",
        "Turn on", onConfirm = { done(); if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS) }, onDismiss = done, danger = false, cancel = "Not now",
    )
}
