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
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import store.taleemerp.core.designsystem.GroupLabel
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.pressable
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
import androidx.compose.foundation.layout.PaddingValues
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.RowDivider
import store.taleemerp.core.designsystem.SearchField
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor

fun iconFor(key: String): ImageVector = when (key) {
    // Website pages ("web:<path>") get the icon of their area.
    "admit" -> Icons.Outlined.PersonAdd
    "collect" -> Icons.Outlined.Payments
    "staff-attendance" -> Icons.Outlined.Badge
    "receipts" -> Icons.AutoMirrored.Outlined.ReceiptLong
    "expenses" -> Icons.Outlined.Wallet
    "web:students/create", "web:students/promotion", "web:students/import" -> Icons.Outlined.Groups
    "web:academics/sessions", "web:academics/subjects", "web:academics/class-subjects" -> Icons.AutoMirrored.Outlined.MenuBook
    "web:academics/periods", "web:academics/timetable" -> Icons.Outlined.CalendarMonth
    "web:attendance/periods", "web:attendance/staff", "web:attendance/reports" -> Icons.Outlined.EventAvailable
    "web:question-papers" -> Icons.Outlined.WorkspacePremium
    "web:diary" -> Icons.Outlined.EditNote
    "web:homework" -> Icons.AutoMirrored.Outlined.Assignment
    "web:users", "web:roles", "web:staff" -> Icons.Outlined.Badge
    "web:settings", "web:branches", "web:settings/branding", "web:billing" -> Icons.Outlined.Settings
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
    else -> when {
        key.startsWith("web:fees") || key.startsWith("web:accounts") -> Icons.Outlined.Payments
        key.startsWith("web:communication") || key == "web:notices" || key == "web:chat" -> Icons.Outlined.Campaign
        key.startsWith("web:payroll") || key == "web:leave" -> Icons.Outlined.AccountBalanceWallet
        key.startsWith("web:") -> Icons.AutoMirrored.Outlined.OpenInNew
        else -> Icons.Outlined.Workspaces
    }
}

/** Plain role name for headers: "Owner", "Teacher", "Parent"… */
fun roleLabel(userType: String, isOwner: Boolean, permissions: Collection<String>): String = when {
    isOwner -> "Owner"
    userType == "parent" -> "Parent"
    userType == "student" -> "Student"
    RoleNav.layout(userType, isOwner, permissions) == store.taleemerp.app.navigation.Layout.Admin -> "Admin"
    else -> "Teacher"
}

fun websiteUrl(base: String?, path: String): String =
    (base ?: store.taleemerp.app.Site.base).trimEnd('/') + (if (path.isBlank()) "" else "/${path.trimStart('/')}")

fun openUrl(context: android.content.Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Opens a page of the school's TaleemERP website in the phone's browser. */
fun openWebsite(context: android.content.Context, base: String?, path: String) = openUrl(context, websiteUrl(base, path))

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
    val context = androidx.compose.ui.platform.LocalContext.current
    val unread by (notifVm?.unread ?: MutableStateFlow(0)).collectAsStateWithLifecycle()
    val request by (openRequests ?: MutableStateFlow<OpenRequest?>(null)).collectAsStateWithLifecycle()

    val items = me?.let { RoleNav.items(it.user.userType, it.user.isOwner, it.permissions, it.school.modules, chat = it.chat.enabled && chatVm != null) }
        ?: listOf(NavItem("home", "Home", 1, ""), NavItem("profile", "Profile", 1, ""))
    if (items.none { it.key == selected }) selected = "home"
    // Website pages open in the browser, already signed in; everything else is an app screen.
    val websiteBase = me?.school?.websiteUrl
    // Website pages open as an app screen (website in app mode, signed in, locked to the school).
    var webPage by remember { mutableStateOf<Pair<NavItem, String?>?>(null) }
    val webHost = remember(websiteBase) { android.net.Uri.parse(websiteBase ?: store.taleemerp.app.Site.base).host ?: "" }
    val openPage: (NavItem) -> Unit = { item ->
        // The page opens straight away (skeleton) while the one-time sign-in link is fetched.
        // Signing in again (website session ended) keeps the page that is open.
        if (webPage?.first?.key != item.key) webPage = item to null
        vm.openOnWebsite(item.webPath, websiteUrl(websiteBase, item.webPath), embed = true) { url -> if (webPage?.first?.key == item.key) webPage = item to url }
    }
    val choose: (String) -> Unit = { k ->
        val item = items.firstOrNull { it.key == k }
        if (item?.web == true) {
            openPage(item)
        } else {
            selected = k
        }
    }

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

    // Self-update (the app is downloaded from the TaleemERP website, not Play Store).
    val updater = (context.applicationContext as? store.taleemerp.app.TaleemApp)?.container?.updater
    val upd by (updater?.state ?: MutableStateFlow(store.taleemerp.core.update.UpdateState.Idle)).collectAsStateWithLifecycle()
    LaunchedEffect(updater) { updater?.check() }
    // Also look again whenever the app comes back to the front (at most once an hour).
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { scope.launch { updater?.check() } }
    androidx.lifecycle.compose.LifecycleResumeEffect(updater) {
        updater?.recheckPermission() // back from "Install unknown apps" settings
        onPauseOrDispose {}
    }

    Box(Modifier.fillMaxSize()) {
    ShellFrame(
        items, selected, choose, online, me?.school?.name, me?.school?.logoUrl, badges = mapOf("notifications" to unread, "messages" to chatUnreadLive),
        userName = me?.user?.name,
        userRole = me?.let { roleLabel(it.user.userType, it.user.isOwner, it.permissions) },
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
      androidx.compose.runtime.CompositionLocalProvider(LocalUnreadNotifications provides unread, LocalUserRole provides me?.let { roleLabel(it.user.userType, it.user.isOwner, it.permissions) }, LocalUserName provides me?.user?.name, LocalOpenable provides items.map { it.key }.toSet()) {
        val item = items.firstOrNull { it.key == key } ?: items.first()
        val family = me?.user?.userType == "parent" || me?.user?.userType == "student"
        val layout = me?.let { RoleNav.layout(it.user.userType, it.user.isOwner, it.permissions) } ?: store.taleemerp.app.navigation.Layout.Parent
        val adminTab = @Composable { adminVm?.let { store.taleemerp.app.ui.admin.AdminTab(it, teacherVm, key, me?.user?.name, me?.school?.name, choose, canAdmit = items.any { i -> i.key == "admit" }, has = { k -> items.any { i -> i.key == k } }) } }
        when (hostFor(key, layout)) {
            ScreenHost.School -> schoolVm?.let { store.taleemerp.app.ui.school.SchoolTab(it, key, family, parentVm) }
            ScreenHost.TeacherClasses -> if (schoolVm != null && teacherVm != null) store.taleemerp.app.ui.school.TeacherClassesTab(teacherVm, schoolVm) else Unit
            ScreenHost.Chat -> chatVm?.let { store.taleemerp.app.ui.chat.ChatTab(it, me?.user?.userType ?: "parent", chatThread) { chatThread = null } }
            ScreenHost.Notifications -> notifVm?.let { NotificationsScreen(it, me?.push) { n -> openRequests?.value = OpenRequest(me?.school?.slug, n.type, n.child) } }
            ScreenHost.Parent -> store.taleemerp.app.ui.parent.ParentTab(parentVm, key, wide, choose)
            ScreenHost.Admin -> adminTab()
            ScreenHost.Teacher -> teacherVm?.let { store.taleemerp.app.ui.teacher.TeacherTab(it, key, me?.user?.name, choose) }
            ScreenHost.Home -> HomeScreen(vm, items, wide, choose)
            ScreenHost.Profile -> ProfileScreen(vm, onAddSchool, onChangePassword, onSignedOut)
            ScreenHost.Website -> OnWebsite(item) { openPage(item) }
        }
      }
    }
    webPage?.let { (item, url) ->
        store.taleemerp.app.ui.web.InAppWebScreen(
            title = item.label, url = url, allowedHost = webHost,
            onBack = { webPage = null },
            onSignInAgain = { openPage(item) },
        )
    }
    }
}

/**
 * The app frame: the animated bottom tab bar on phones (4 tabs + More), a side
 * rail on tablets, foldables and landscape (600dp and wider), and the offline strip.
 * Switching tabs slides the page in from the side of the tab you tapped.
 */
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
    userName: String? = null,
    userRole: String? = null,
    content: @Composable (key: String, wide: Boolean) -> Unit,
) {
    val navIcon: @Composable (String) -> Unit = { key ->
        val n = badges[key] ?: 0
        if (n > 0) BadgedBox(badge = { Badge { Text(if (n > 99) "99+" else n.toString()) } }) { Icon(iconFor(key), null) } else Icon(iconFor(key), null)
    }
    var moreOpen by rememberSaveable { mutableStateOf(false) }
    var openedFromMore by rememberSaveable { mutableStateOf(false) }
    var lastTab by rememberSaveable { mutableStateOf<String?>(null) }
    val primaryKeys = RoleNav.split(items, maxPrimary = 4).first.map { it.key }
    LaunchedEffect(selected, primaryKeys) {
        if (selected in primaryKeys) { lastTab = selected; openedFromMore = false }
    }
    val order = items.map { it.key }
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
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
                AnimatedContent(
                    targetState = selected,
                    transitionSpec = {
                        // Slide towards the tab that was tapped: right-hand tab → page comes from the right.
                        val forward = order.indexOf(targetState) >= order.indexOf(initialState)
                        val dir = if (forward) 1 else -1
                        (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { w -> dir * w / 8 } + fadeIn(tween(220, delayMillis = 40)))
                            .togetherWith(slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { w -> -dir * w / 10 } + fadeOut(tween(160)))
                            .using(SizeTransform(clip = false))
                    },
                    label = "tab",
                ) { key -> content(key, wide) }
            }
        }

        if (wide) {
            Row(Modifier.fillMaxSize()) {
                NavigationRail(
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                    containerColor = Tk.Navy900, // like the website's sidebar
                    header = { schoolName?.let { SchoolLogo(it, schoolLogo, size = 40.dp, modifier = Modifier.padding(vertical = 8.dp)) } },
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        items.forEach { item ->
                            NavigationRailItem(
                                selected = selected == item.key,
                                onClick = { onSelect(item.key) },
                                icon = { navIcon(item.key) },
                                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = Tk.Green300,
                                    indicatorColor = Tk.Green600,
                                    unselectedIconColor = Color(0xFF8A97AB),
                                    unselectedTextColor = Color(0xFF8A97AB),
                                ),
                            )
                        }
                    }
                }
                VerticalDivider(color = Color.White.copy(alpha = 0.06f))
                body(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing))
            }
        } else {
            val (primary, more) = RoleNav.split(items, maxPrimary = 4)
            val tabs = primary.map { TabSpec(it.key, it.label, iconFor(it.key), badges[it.key] ?: 0) } +
                if (more.isNotEmpty()) listOf(TabSpec(MORE_KEY, "More", Icons.Outlined.GridView, more.sumOf { badges[it.key] ?: 0 })) else emptyList()
            // Which bottom tab is lit: a screen opened from inside a tab (Fees → Receipts,
            // Students → Admit) keeps that tab lit; only screens opened from the More menu light More.
            val current = tabFor(selected, primary.map { it.key }, moreOpen, openedFromMore, lastTab)
            Column(Modifier.fillMaxSize()) {
                body(Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars))
                TaleemTabBar(tabs, current) { key -> if (key == MORE_KEY) moreOpen = !moreOpen else { moreOpen = false; onSelect(key) } }
            }
            AnimatedVisibility(
                moreOpen,
                enter = fadeIn(tween(200)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 12 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { it / 16 },
            ) {
                androidx.activity.compose.BackHandler { moreOpen = false }
                Column(Modifier.fillMaxSize()) {
                    MoreMenu(more, selected, badges, userName, userRole, schoolName, Modifier.weight(1f)) { key -> openedFromMore = key !in primaryKeys; onSelect(key); moreOpen = false }
                    TaleemTabBar(tabs, MORE_KEY) { key -> if (key == MORE_KEY) moreOpen = false else { moreOpen = false; onSelect(key) } }
                }
            }
        }
    }
}

private const val MORE_KEY = "__more"

/** Which part of the app draws a menu item's screen. */
enum class ScreenHost { School, TeacherClasses, Chat, Notifications, Parent, Admin, Teacher, Home, Profile, Website }

/** The one place that decides where each menu item goes (checked by RoleNavTest for every role). */
fun hostFor(key: String, layout: store.taleemerp.app.navigation.Layout): ScreenHost {
    val family = layout == store.taleemerp.app.navigation.Layout.Parent || layout == store.taleemerp.app.navigation.Layout.Student
    return when {
        key in store.taleemerp.app.ui.school.SCHOOL_KEYS -> ScreenHost.School
        key == "classes" -> ScreenHost.TeacherClasses
        key == "messages" -> ScreenHost.Chat
        key == "notifications" -> ScreenHost.Notifications
        family && key in store.taleemerp.app.ui.parent.PARENT_KEYS -> ScreenHost.Parent
        layout == store.taleemerp.app.navigation.Layout.Admin && key in store.taleemerp.app.ui.admin.ADMIN_KEYS -> ScreenHost.Admin
        // Teachers use the admin screens for the student list and notices (the school decides what they may do).
        layout == store.taleemerp.app.navigation.Layout.Teacher && key in setOf("students", "notices") -> ScreenHost.Admin
        layout == store.taleemerp.app.navigation.Layout.Teacher && key in store.taleemerp.app.ui.teacher.TEACHER_KEYS -> ScreenHost.Teacher
        key == "home" -> ScreenHost.Home
        key == "profile" -> ScreenHost.Profile
        else -> ScreenHost.Website
    }
}

/**
 * The bottom tab to light for the open screen. A bottom tab lights itself; More lights while
 * the menu is open or for screens picked from it; any other screen keeps the tab it was
 * opened from (e.g. Receipts opened from the Fees tab keeps Fees lit).
 */
fun tabFor(selected: String, tabs: List<String>, moreOpen: Boolean, openedFromMore: Boolean, lastTab: String?): String = when {
    moreOpen -> MORE_KEY
    selected in tabs -> selected
    openedFromMore || lastTab == null || lastTab !in tabs -> MORE_KEY
    else -> lastTab
}

/** For tests: the key of the "More" tab. */
const val MORE_TAB = MORE_KEY

data class TabSpec(val key: String, val label: String, val icon: ImageVector, val badge: Int)

/**
 * Bottom tab bar (2026 refresh): a light bar with a thin top line and soft shadow. The active tab's
 * icon sits on a light-green pill that glides between tabs (soft spring), the icon gives a small
 * bounce, and the label turns green and bold. Every tab keeps its label: labels grow with the
 * phone's text size up to 1.3x, then shrink to fit, so they are never cut ("Ho…").
 * Follows the app's light/dark mode; [dark] is ignored (kept so older callers still build).
 */
@Composable
fun TaleemTabBar(tabs: List<TabSpec>, selected: String, dark: Boolean = false, onSelect: (String) -> Unit) {
    val c = LocalTaleemColors.current
    val night = c.dark
    val bg = if (night) Tk.DarkSurface else Color.White
    val line = if (night) Tk.DarkBorder else Tk.Border
    val active = if (night) Tk.Green300 else Tk.Green600
    val inactive = if (night) Tk.DarkMuted else Tk.Muted
    val pill = if (night) Color(0xFF143D2E) else Tk.Green50
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(0.85f)
    // 10.5sp at normal size, at most 1.3x bigger on screen with very large phone text.
    val labelMax = (10.5f * minOf(fontScale, 1.3f) / fontScale)
    val labelMin = (8.5f / fontScale).coerceAtMost(labelMax)
    val index = tabs.indexOfFirst { it.key == selected }.coerceAtLeast(0)
    Column(
        Modifier.fillMaxWidth()
            .shadow(12.dp, RectangleShape, clip = false, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.10f))
            .background(bg),
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(line))
        BoxWithConstraints(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).height(66.dp)) {
            val w = maxWidth / tabs.size.coerceAtLeast(1)
            val pillWidth = minOf(58.dp, w - 8.dp)
            // One label size for every tab: the largest at which the longest label still fits.
            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
            val density = androidx.compose.ui.platform.LocalDensity.current
            val base = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
            val labelSize = remember(tabs.map { it.label }, w, labelMax, labelMin) {
                val room = with(density) { (w - 6.dp).toPx() }
                var size = labelMax
                while (size > labelMin && tabs.any { measurer.measure(it.label, base.copy(fontSize = size.sp), maxLines = 1).size.width > room }) size -= 0.25f
                size
            }
            val labelStyle = MaterialTheme.typography.labelSmall.copy(fontSize = labelSize.sp)
            val x by animateDpAsState(w * index, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow), label = "tabPill")
            // Gliding pill behind the active icon.
            Box(Modifier.offset(x = x + (w - pillWidth) / 2, y = 9.dp).size(width = pillWidth, height = 30.dp).clip(CircleShape).background(pill))
            Row(Modifier.fillMaxSize()) {
                tabs.forEach { t ->
                    val on = t.key == selected
                    val tint by animateColorAsState(if (on) active else inactive, tween(200), label = "tabTint")
                    val bump by animateFloatAsState(if (on) 1.08f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "tabBump")
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { onSelect(t.key) }
                            .semantics { this.selected = on; contentDescription = t.label + if (t.badge > 0) ", ${t.badge} new" else "" }
                            .padding(top = 9.dp, bottom = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.height(30.dp), contentAlignment = Alignment.Center) {
                            Box {
                                Icon(t.icon, null, tint = tint, modifier = Modifier.size(22.dp).scale(bump))
                                if (t.badge > 0) {
                                    Box(
                                        Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-3).dp).size(9.dp).clip(CircleShape)
                                            .background(bg).padding(1.5.dp).clip(CircleShape).background(Tk.NotifDot),
                                    )
                                }
                            }
                        }
                        Text(
                            t.label,
                            color = tint,
                            style = labelStyle.copy(fontWeight = if (on) FontWeight.Bold else FontWeight.Medium),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 3.dp, start = 2.dp, end = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Group for items that carry none (older menus): the website's sidebar groups. */
fun groupFor(key: String): String = when (key) {
    "home", "reports" -> "Overview"
    "classes", "timetable", "academics" -> "Academics"
    "marks", "exams", "results" -> "Examinations"
    "students", "certificates" -> "Students"
    "attendance" -> "Attendance"
    "fees" -> "Fees & accounts"
    "diary", "homework", "calendar", "library", "inventory" -> "School life"
    "messages", "notices" -> "Communication"
    "staff" -> "People"
    "leave" -> "HR & payroll"
    "notifications", "profile" -> "Account"
    else -> "More"
}

/** Groups in menu order (the website's sidebar order); "Account" always last. */
fun menuGroups(items: List<NavItem>, query: String = ""): List<Pair<String, List<NavItem>>> {
    val q = query.trim()
    val shown = if (q.isEmpty()) items else items.filter { it.label.contains(q, ignoreCase = true) || it.group.contains(q, ignoreCase = true) }
    val groups = shown.groupBy { it.group.ifBlank { groupFor(it.key) } }.toList()
    return groups.filter { it.first != "Account" } + groups.filter { it.first == "Account" }
}

/** Colour of each menu group's icons, so groups are easy to tell apart. */
@Composable
private fun groupTone(group: String): Pair<Color, Color> {
    val c = LocalTaleemColors.current
    return when (group) {
        "Overview", "Academics" -> c.blue to c.blueBg
        "Students", "People", "My child", "My school day" -> c.success to c.successBg
        "Fees & accounts", "HR & payroll" -> Tk.Amber700 to c.warningBg
        "Attendance", "Examinations" -> c.purple to c.purpleBg
        "Communication", "School" -> Tk.Green600 to c.successBg
        "School life" -> c.blue to c.blueBg
        else -> c.text2 to c.track
    }
}

/**
 * The "More" screen: a profile card on top, then the rest of the menu as grouped lists
 * (the website's sidebar groups), with a search box. Website pages open inside the app.
 */
@Composable
fun MoreMenu(items: List<NavItem>, selected: String, badges: Map<String, Int>, userName: String?, userRole: String?, schoolName: String?, modifier: Modifier = Modifier, onSelect: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val c = LocalTaleemColors.current
    val list = items.filter { it.key != "profile" }
    Column(
        modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Profile card
        TCard(onClick = { onSelect("profile") }, padding = PaddingValues(16.dp), color = Tk.Navy900, borderColor = Tk.Navy900, shape = RoundedCornerShape(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(54.dp).clip(CircleShape).background(Tk.Green600), contentAlignment = Alignment.Center) {
                    Text(
                        (userName ?: "?").split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "?" },
                        color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(userName ?: "My profile", color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (userRole != null) Text(userRole, color = Tk.Green300, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                    if (schoolName != null) Text(schoolName, color = Color(0xFFAEB9CA), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Profile", color = Color(0xFFAEB9CA), style = MaterialTheme.typography.labelSmall)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Color.White)
                }
            }
        }
        if (list.size > 8) SearchField(query, { query = it }, "Search menu")
        val groups = menuGroups(list, query)
        if (groups.isEmpty()) {
            Text("Nothing matches “$query”.", color = c.subtle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 24.dp))
        }
        groups.forEach { (group, rows) ->
            GroupLabel(group, Modifier.padding(start = 4.dp, top = 8.dp))
            val (tint, tintBg) = groupTone(group)
            TCard(padding = PaddingValues(0.dp), spacing = 0.dp) {
                rows.forEachIndexed { i, item ->
                    if (i > 0) RowDivider(Modifier.padding(start = 62.dp))
                    MenuRow(item, item.key == selected, badges[item.key] ?: 0, tint, tintBg) { onSelect(item.key) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun MenuRow(item: NavItem, selected: Boolean, badge: Int, tint: Color, tintBg: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .background(if (selected) LocalTaleemColors.current.successBg else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(tintBg), contentAlignment = Alignment.Center) {
            Icon(iconFor(item.key), null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Text(item.label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (badge > 0) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(Tk.NotifDot).padding(horizontal = 7.dp, vertical = 2.dp)) {
                Text(if (badge > 99) "99+" else "$badge", color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
            }
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = LocalTaleemColors.current.subtle, modifier = Modifier.size(20.dp))
    }
}

/** Shown only if a menu item has no app screen: it opens on the website, signed in. */
@Composable
fun OnWebsite(item: NavItem, onOpen: () -> Unit) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        EmptyState(
            icon = iconFor(item.key),
            title = item.label,
            message = "Tap below to open ${item.label}.",
            modifier = Modifier.padding(top = 48.dp),
            action = {
                Spacer(Modifier.height(4.dp))
                PrimaryButton("Open ${item.label}", onClick = onOpen, modifier = Modifier.padding(horizontal = 24.dp))
            },
        )
    }
}
