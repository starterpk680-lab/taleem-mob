package store.taleemerp.app.ui.home

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import store.taleemerp.app.navigation.NavItem
import store.taleemerp.app.push.OpenRequest
import store.taleemerp.app.ui.notifications.NotificationsScreen
import store.taleemerp.app.ui.notifications.NotificationsViewModel
import store.taleemerp.app.ui.notifications.PushPrompt
import store.taleemerp.app.navigation.RoleNav
import store.taleemerp.app.ui.profile.ProfileScreen
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.SchoolLogo

fun iconFor(key: String): ImageVector = when (key) {
    "home" -> Icons.Outlined.Home
    "diary" -> Icons.Outlined.EditNote
    "homework" -> Icons.AutoMirrored.Outlined.Assignment
    "attendance" -> Icons.Outlined.EventAvailable
    "results", "marks", "exams" -> Icons.Outlined.WorkspacePremium
    "fees" -> Icons.Outlined.Payments
    "notices" -> Icons.Outlined.Campaign
    "timetable", "classes" -> Icons.Outlined.CalendarMonth
    "students" -> Icons.Outlined.Groups
    "staff" -> Icons.Outlined.Badge
    "academics" -> Icons.AutoMirrored.Outlined.MenuBook
    "reports" -> Icons.Outlined.BarChart
    "profile" -> Icons.Outlined.AccountCircle
    "notifications" -> Icons.Outlined.Notifications
    "messages" -> Icons.Outlined.Forum
    "leave" -> Icons.Outlined.EventBusy
    "calendar" -> Icons.Outlined.Event
    "library" -> Icons.AutoMirrored.Outlined.LibraryBooks
    "certificates" -> Icons.Outlined.Verified
    "inventory" -> Icons.Outlined.Inventory2
    else -> Icons.Outlined.Workspaces
}

/** Opens a page of the school's TaleemERP website in the phone's browser. */
fun openWebsite(context: android.content.Context, base: String?, path: String) {
    val url = (base ?: "https://taleemerp.store").trimEnd('/') + (if (path.isBlank()) "" else "/$path")
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
fun HomeShell(
    vm: HomeViewModel,
    parentVm: store.taleemerp.app.ui.parent.ParentViewModel,
    onAddSchool: () -> Unit,
    onChangePassword: () -> Unit,
    onSignedOut: (anotherAccountLeft: Boolean) -> Unit,
    notifVm: NotificationsViewModel? = null,
    openRequests: MutableStateFlow<OpenRequest?>? = null,
    teacherVm: store.taleemerp.app.ui.teacher.TeacherViewModel? = null,
    adminVm: store.taleemerp.app.ui.admin.AdminViewModel? = null,
    saver: store.taleemerp.core.data.OfflineSaver? = null,
    outboxSent: kotlinx.coroutines.flow.SharedFlow<Int>? = null,
    chatVm: store.taleemerp.app.ui.chat.ChatViewModel? = null,
    schoolVm: store.taleemerp.app.ui.school.SchoolViewModel? = null,
) {
    val me by vm.me.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val activeKey = vm.accounts.collectAsStateWithLifecycle().value.second
    val outboxAll by (saver?.outbox?.items ?: MutableStateFlow(emptyList())).collectAsStateWithLifecycle()
    val waiting = outboxAll.filter { it.account == activeKey }
    var outboxOpen by rememberSaveable { mutableStateOf(false) }
    var chatThread by rememberSaveable { mutableStateOf<Long?>(null) }
    val chatUnreadLive by (chatVm?.unread ?: MutableStateFlow(0)).collectAsStateWithLifecycle()
    LaunchedEffect(me?.chat?.unread) { me?.chat?.unread?.let { chatVm?.unread?.value = it } }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // Back online: send at once instead of waiting for Android's next try.
    LaunchedEffect(online, waiting.any { !it.refused }) { if (online && waiting.any { !it.refused }) saver?.kick() }
    // Saved items reached the school: refresh what is on screen.
    LaunchedEffect(outboxSent) { outboxSent?.collect { teacherVm?.loadHome(); adminVm?.loadNotices(); parentVm.load("homework", force = true) } }
    var selected by rememberSaveable { mutableStateOf("home") }
    val unread by (notifVm?.unread ?: MutableStateFlow(0)).collectAsStateWithLifecycle()
    val request by (openRequests ?: MutableStateFlow<OpenRequest?>(null)).collectAsStateWithLifecycle()

    val items = me?.let { RoleNav.items(it.user.userType, it.user.isOwner, it.permissions, it.school.modules, chat = it.chat.enabled && chatVm != null) }
        ?: listOf(NavItem("home", "Home", 1, ""), NavItem("profile", "Profile", 1, ""))
    if (items.none { it.key == selected }) selected = "home"

    // A tapped notification: switch to its school if needed, then open its screen (and child).
    LaunchedEffect(request, me?.school?.slug) {
        val r = request ?: return@LaunchedEffect
        val m = me ?: return@LaunchedEffect
        if (r.school != null && r.school != m.school.slug) {
            val target = vm.accounts.value.first.firstOrNull { it.schoolSlug == r.school }
            if (target != null) {
                vm.switchTo(target.key) {}
                return@LaunchedEffect // runs again once that school's profile is loaded
            }
        }
        openRequests?.value = null
        if (r.type == "outbox") { outboxOpen = true; return@LaunchedEffect }
        if (r.type == "chat") chatThread = r.thread
        r.child?.let { parentVm.selectChild(it) }
        selected = r.screen.takeIf { k -> items.any { it.key == k } } ?: "notifications".takeIf { k -> items.any { it.key == k } } ?: "home"
        notifVm?.load()
    }

    PushPrompt(available = me?.push?.available == true)

    if (outboxOpen) {
        store.taleemerp.app.outbox.OutboxSheet(
            waiting,
            onSendNow = { saver?.kick() },
            onRetry = { item -> scope.launch { saver?.outbox?.update(item.id) { it.copy(refused = false, lastError = null) }; saver?.kick() } },
            onDelete = { item -> scope.launch { saver?.outbox?.remove(item.id) } },
            onClose = { outboxOpen = false },
        )
    }

    // Self-update (the app is downloaded from taleemerp.store, not Play Store).
    val context = androidx.compose.ui.platform.LocalContext.current
    val updater = (context.applicationContext as? store.taleemerp.app.TaleemApp)?.container?.updater
    val upd by (updater?.state ?: MutableStateFlow(store.taleemerp.core.update.UpdateState.Idle)).collectAsStateWithLifecycle()
    LaunchedEffect(updater) { updater?.check() }
    androidx.lifecycle.compose.LifecycleResumeEffect(updater) {
        updater?.recheckPermission() // back from "Install unknown apps" settings
        onPauseOrDispose {}
    }

    ShellFrame(
        items, selected, { selected = it }, online, me?.school?.name, me?.school?.logoUrl, badges = mapOf("notifications" to unread, "messages" to chatUnreadLive),
        top = {
            store.taleemerp.app.outbox.OutboxStrip(waiting, online) { outboxOpen = true }
            if (updater != null) {
                store.taleemerp.core.update.UpdateCard(
                    upd,
                    onDownload = { r -> scope.launch { updater.download(r) } },
                    onInstall = { (upd as? store.taleemerp.core.update.UpdateState.Ready)?.let { runCatching { context.startActivity(updater.installIntent(it.file)) } } },
                    onAllow = { runCatching { context.startActivity(updater.permissionIntent()) } },
                    onDismiss = updater::dismiss,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        },
    ) { key, wide ->
        val item = items.firstOrNull { it.key == key } ?: items.first()
        val family = me?.user?.userType == "parent" || me?.user?.userType == "student"
        when {
            key in store.taleemerp.app.ui.school.SCHOOL_KEYS && schoolVm != null -> store.taleemerp.app.ui.school.SchoolTab(schoolVm, key, family, parentVm)
            key == "classes" && schoolVm != null && teacherVm != null -> store.taleemerp.app.ui.school.TeacherClassesTab(teacherVm, schoolVm)
            key == "students" && adminVm != null && me?.let { RoleNav.layout(it.user.userType, it.user.isOwner, it.permissions) } == store.taleemerp.app.navigation.Layout.Teacher ->
                store.taleemerp.app.ui.admin.AdminTab(adminVm, teacherVm, key, me?.user?.name, me?.school?.name) { selected = it }
            key == "messages" && chatVm != null -> store.taleemerp.app.ui.chat.ChatTab(chatVm, me?.user?.userType ?: "parent", chatThread) { chatThread = null }
            key == "notifications" && notifVm != null -> NotificationsScreen(notifVm, me?.push) { n -> openRequests?.value = OpenRequest(me?.school?.slug, n.type, n.child) }
            family && key in store.taleemerp.app.ui.parent.PARENT_KEYS -> store.taleemerp.app.ui.parent.ParentTab(parentVm, key, wide) { selected = it }
            adminVm != null && me?.let { RoleNav.layout(it.user.userType, it.user.isOwner, it.permissions) } == store.taleemerp.app.navigation.Layout.Admin && key in store.taleemerp.app.ui.admin.ADMIN_KEYS ->
                store.taleemerp.app.ui.admin.AdminTab(adminVm, teacherVm, key, me?.user?.name, me?.school?.name) { selected = it }
            teacherVm != null && me?.let { RoleNav.layout(it.user.userType, it.user.isOwner, it.permissions) } == store.taleemerp.app.navigation.Layout.Teacher && key in store.taleemerp.app.ui.teacher.TEACHER_KEYS ->
                store.taleemerp.app.ui.teacher.TeacherTab(teacherVm, key, me?.user?.name) { selected = it }
            key == "home" -> HomeScreen(vm, items, wide) { selected = it }
            key == "profile" -> ProfileScreen(vm, onAddSchool, onChangePassword, onSignedOut)
            else -> ComingSoon(item, me?.school?.websiteUrl)
        }
    }
}

/**
 * The app frame: bottom bar on phones (4 tabs + More), side rail on tablets,
 * foldables and landscape (600dp and wider), plus the offline strip.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShellFrame(
    items: List<NavItem>,
    selected: String,
    onSelect: (String) -> Unit,
    online: Boolean,
    schoolName: String?,
    schoolLogo: String?,
    badges: Map<String, Int> = emptyMap(),
    top: @Composable () -> Unit = {},
    content: @Composable (key: String, wide: Boolean) -> Unit,
) {
    // Small phone with large text: show only the selected tab's label, so labels are never cut to "Da…".
    val tight = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp / androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f) < 300
    val navIcon: @Composable (String) -> Unit = { key ->
        val n = badges[key] ?: 0
        if (n > 0) BadgedBox(badge = { Badge { Text(if (n > 99) "99+" else n.toString()) } }) { Icon(iconFor(key), null) } else Icon(iconFor(key), null)
    }
    var moreOpen by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        val body: @Composable (Modifier) -> Unit = { mod ->
            Column(mod) {
                AnimatedVisibility(!online, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.CloudOff, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Offline — showing saved information", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                top()
                AnimatedContent(targetState = selected, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tab") { key -> content(key, wide) }
            }
        }

        if (wide) {
            Row(Modifier.fillMaxSize()) {
                NavigationRail(
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                    header = { schoolName?.let { SchoolLogo(it, schoolLogo, size = 40.dp, modifier = Modifier.padding(vertical = 8.dp)) } },
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        items.forEach { item ->
                            NavigationRailItem(
                                selected = selected == item.key,
                                onClick = { onSelect(item.key) },
                                icon = { navIcon(item.key) },
                                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                }
                VerticalDivider()
                body(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing))
            }
        } else {
            val (primary, more) = RoleNav.split(items, maxPrimary = 4)
            Scaffold(
                bottomBar = {
                    NavigationBar {
                        primary.forEach { item ->
                            NavigationBarItem(
                                selected = selected == item.key,
                                onClick = { onSelect(item.key) },
                                icon = { navIcon(item.key) },
                                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                alwaysShowLabel = !tight,
                            )
                        }
                        if (more.isNotEmpty()) {
                            val hidden = more.sumOf { badges[it.key] ?: 0 }
                            NavigationBarItem(
                                selected = more.any { it.key == selected },
                                onClick = { moreOpen = true },
                                icon = { if (hidden > 0) BadgedBox(badge = { Badge() }) { Icon(Icons.Outlined.MoreHoriz, null) } else Icon(Icons.Outlined.MoreHoriz, null) },
                                label = { Text("More") },
                                alwaysShowLabel = !tight,
                            )
                        }
                    }
                },
            ) { padding -> body(Modifier.fillMaxSize().padding(padding)) }

            if (moreOpen) {
                ModalBottomSheet(onDismissRequest = { moreOpen = false }) {
                    Column(Modifier.padding(bottom = 24.dp)) {
                        more.forEach { item ->
                            ListItem(
                                headlineContent = { Text(item.label) },
                                leadingContent = { Icon(iconFor(item.key), null, tint = MaterialTheme.colorScheme.primary) },
                                trailingContent = { (badges[item.key] ?: 0).takeIf { it > 0 }?.let { Badge { Text(if (it > 99) "99+" else it.toString()) } } },
                                modifier = Modifier.fillMaxWidth().clickable { onSelect(item.key); moreOpen = false }.padding(horizontal = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Honest placeholder: this screen arrives in a later app update; the website already has it. */
@Composable
fun ComingSoon(item: NavItem, websiteUrl: String?) {
    val context = LocalContext.current
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        EmptyState(
            icon = iconFor(item.key),
            title = item.label,
            message = "${item.label} is coming to the app in an upcoming update. You can already use it on the TaleemERP website with the same account.",
            modifier = Modifier.padding(top = 48.dp),
            action = {
                Spacer(Modifier.height(4.dp))
                PrimaryButton("Open on website", onClick = { openWebsite(context, websiteUrl, item.webPath) }, modifier = Modifier.padding(horizontal = 24.dp))
            },
        )
    }
}
