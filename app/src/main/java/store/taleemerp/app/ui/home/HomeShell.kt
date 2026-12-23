package store.taleemerp.app.ui.home

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import store.taleemerp.app.navigation.NavItem
import store.taleemerp.app.navigation.RoleNav
import store.taleemerp.app.push.OpenRequest
import store.taleemerp.app.ui.motion.FirstOpening
import store.taleemerp.app.ui.motion.LocalCovered
import store.taleemerp.app.ui.motion.LocalGoBack
import store.taleemerp.app.ui.motion.LocalOpenedScreens
import store.taleemerp.app.ui.motion.OpenOver
import store.taleemerp.app.ui.motion.TabPages
import store.taleemerp.app.ui.motion.rememberOpenedScreens
import store.taleemerp.app.ui.notifications.NotificationsScreen
import store.taleemerp.app.ui.notifications.NotificationsViewModel
import store.taleemerp.app.ui.notifications.PushPrompt
import store.taleemerp.app.ui.profile.ProfileScreen
import store.taleemerp.core.designsystem.DarkCard
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.GroupLabel
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Motion
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RowDivider
import store.taleemerp.core.designsystem.SchoolLogo
import store.taleemerp.core.designsystem.SearchField
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TabLabel
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons

fun iconFor(key: String): ImageVector = when (key) {
    // Website pages ("web:<path>") get the icon of their area.
    "admit" -> TkIcons.AddPerson
    "collect" -> TkIcons.Cash // next to "Fees" in the tab bar, so not the same picture
    "staff-attendance" -> TkIcons.Attendance
    "receipts" -> TkIcons.Document
    "expenses" -> TkIcons.Cash
    "web:students/create", "web:students/promotion", "web:students/import" -> TkIcons.Students
    "web:academics/sessions", "web:academics/subjects", "web:academics/class-subjects" -> TkIcons.Book
    "web:academics/periods", "web:academics/timetable" -> TkIcons.Calendar
    "web:attendance/periods", "web:attendance/staff", "web:attendance/reports" -> TkIcons.Attendance
    "web:question-papers" -> TkIcons.Document
    "web:diary" -> TkIcons.Diary
    "web:homework" -> TkIcons.Book
    "web:users", "web:roles", "web:staff" -> TkIcons.People
    "web:settings", "web:branches", "web:settings/branding", "web:billing" -> TkIcons.Settings
    "home" -> TkIcons.Home
    "diary" -> TkIcons.Diary
    "homework" -> TkIcons.Book
    "attendance" -> TkIcons.Attendance
    "results", "exams" -> TkIcons.Star
    "marks" -> TkIcons.Pen
    "fees" -> TkIcons.Wallet
    "notices" -> TkIcons.Megaphone
    "timetable", "classes" -> TkIcons.Calendar
    "students" -> TkIcons.Students
    "staff" -> TkIcons.People
    "academics" -> TkIcons.Building
    "reports" -> TkIcons.Bars
    "profile" -> TkIcons.Person
    "notifications" -> TkIcons.Bell
    "messages" -> TkIcons.Chat
    "leave" -> TkIcons.Leave
    "calendar" -> TkIcons.Calendar
    "library" -> TkIcons.Library
    "certificates" -> TkIcons.Certificate
    "inventory" -> TkIcons.Box
    else -> when {
        key.startsWith("web:fees") || key.startsWith("web:accounts") -> TkIcons.Cash
        key.startsWith("web:communication") || key == "web:notices" || key == "web:chat" -> TkIcons.Megaphone
        key.startsWith("web:payroll") || key == "web:leave" -> TkIcons.Wallet
        key.startsWith("web:") -> TkIcons.OpenOutside
        else -> TkIcons.Grid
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

    val items = remember(me, chatVm != null) {
        me?.let { RoleNav.items(it.user.userType, it.user.isOwner, it.permissions, it.school.modules, chat = it.chat.enabled && chatVm != null) }
            ?: listOf(NavItem("home", "Home", 1, ""), NavItem("profile", "Profile", 1, ""))
    }
    val openable = remember(items) { items.map { it.key }.toSet() }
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

    store.taleemerp.app.outbox.OutboxSheet(
        waiting.takeIf { outboxOpen },
        onSendNow = { saver?.kick() },
        onRetry = { item -> scope.launch { saver?.outbox?.update(item.id) { it.copy(refused = false, lastError = null) }; saver?.kick() } },
        onDelete = { item -> scope.launch { saver?.outbox?.remove(item.id) } },
        onClose = { outboxOpen = false },
    )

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

    androidx.compose.runtime.CompositionLocalProvider(LocalOpenedScreens provides rememberOpenedScreens()) {
    // A website page slides over the whole app; the app under it stays as it is.
    OpenOver(webPage, onBack = { webPage = null }, Modifier.fillMaxSize(), keepUnder = true, under = {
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
      androidx.compose.runtime.CompositionLocalProvider(LocalUnreadNotifications provides unread, LocalUserRole provides me?.let { roleLabel(it.user.userType, it.user.isOwner, it.permissions) }, LocalUserName provides me?.user?.name, LocalOpenable provides openable) {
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
    }) { (item, url) ->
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
 * Tabs fade into each other and keep their scroll position. Any other screen slides over the tab
 * (or the More menu) it was opened from, and Back returns there; Back on a tab goes to Home first.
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
    val c = LocalTaleemColors.current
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
    // A screen opened from elsewhere (a tapped notification) takes the place of the More menu.
    var shown by rememberSaveable { mutableStateOf(selected) }
    LaunchedEffect(selected) { if (selected != shown) { shown = selected; moreOpen = false } }
    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val wide = maxWidth >= 600.dp
        val home = items.first().key
        // With the side menu every screen is a tab; on a phone only the four at the bottom and More.
        val tab = when {
            wide -> selected
            moreOpen -> MORE_KEY
            selected in primaryKeys -> selected
            openedFromMore -> MORE_KEY
            else -> lastTab?.takeIf { it in primaryKeys } ?: home
        }
        val opened = selected.takeIf { !wide && !moreOpen && it !in primaryKeys }
        val close: () -> Unit = { if (openedFromMore) moreOpen = true else onSelect(tab) }
        val more = remember(items) { RoleNav.split(items, maxPrimary = 4).second }
        androidx.activity.compose.BackHandler(enabled = opened == null && tab != home && !LocalCovered.current) { moreOpen = false; onSelect(home) }
        val body: @Composable (Modifier) -> Unit = { mod ->
            Column(mod) {
                AnimatedVisibility(!online, enter = fadeIn(Motion.quick()), exit = fadeOut(Motion.quick())) {
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(TkIcons.CloudOff, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Offline — showing saved information", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                top()
                OpenOver(opened, onBack = close, Modifier.weight(1f).fillMaxWidth(), underKey = tab, under = {
                    TabPages(tab, Modifier.fillMaxSize()) { key ->
                        if (key == MORE_KEY) {
                            MoreMenu(more, "", badges, userName, userRole, schoolName) { picked ->
                                // A website page opens over the menu, so the menu stays open under it.
                                if (items.firstOrNull { it.key == picked }?.web != true) { openedFromMore = picked !in primaryKeys; moreOpen = false }
                                onSelect(picked)
                            }
                        } else FirstOpening(key) { content(key, wide) }
                    }
                }) { key ->
                    // One opened screen leads to another (a notification while Library is open): like a tab.
                    TabPages(key, Modifier.fillMaxSize()) { k ->
                        androidx.compose.runtime.CompositionLocalProvider(LocalGoBack provides close) { FirstOpening(k) { content(k, wide) } }
                    }
                }
            }
        }

        if (wide) {
            Row(Modifier.fillMaxSize()) {
                NavigationRail(
                    // Only its own side: the other side (camera hole, phone buttons) belongs to the page.
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)),
                    containerColor = c.hero,
                    header = { schoolName?.let { SchoolLogo(it, schoolLogo, size = 40.dp, modifier = Modifier.padding(vertical = 8.dp)) } },
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        items.forEach { item ->
                            NavigationRailItem(
                                selected = selected == item.key,
                                onClick = { onSelect(item.key) },
                                icon = { navIcon(item.key) },
                                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TabLabel) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = c.heroIcon,
                                    indicatorColor = c.button,
                                    unselectedIconColor = c.heroMuted,
                                    unselectedTextColor = c.heroMuted,
                                ),
                            )
                        }
                    }
                }
                VerticalDivider(color = Color.White.copy(alpha = 0.06f))
                body(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)))
            }
        } else {
            val primary = RoleNav.split(items, maxPrimary = 4).first
            val tabs = primary.map { TabSpec(it.key, it.label, iconFor(it.key), badges[it.key] ?: 0) } +
                if (more.isNotEmpty()) listOf(TabSpec(MORE_KEY, "More", TkIcons.Grid, more.sumOf { badges[it.key] ?: 0 })) else emptyList()
            // Which bottom tab is lit: a screen opened from inside a tab (Fees → Receipts,
            // Students → Admit) keeps that tab lit; only screens opened from the More menu light More.
            val current = tabFor(selected, primary.map { it.key }, moreOpen, openedFromMore, lastTab)
            Column(Modifier.fillMaxSize()) {
                // The tab bar already keeps clear of the phone's own buttons, so a screen must not leave
                // that space again (a gap under "Save attendance"), nor the bar's height above the keyboard.
                val below = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom).add(WindowInsets(bottom = TabBarHeight + Dimens.Hairline))
                body(Modifier.weight(1f).fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).consumeWindowInsets(below))
                TaleemTabBar(tabs, current) { key -> if (key == MORE_KEY) moreOpen = true else { moreOpen = false; onSelect(key) } }
            }
        }
    }
}

private const val MORE_KEY = "__more"

private val TabBarHeight = 66.dp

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
 * icon sits on a light-grey pill that glides between tabs (soft spring), the icon gives a small
 * bounce, and the label turns green and bold. Every tab keeps its label: labels grow with the
 * phone's text size up to 1.3x, then shrink to fit, so they are never cut ("Ho…").
 * Follows the app's light/dark mode; [dark] is ignored (kept so older callers still build).
 */
@Composable
fun TaleemTabBar(tabs: List<TabSpec>, selected: String, dark: Boolean = false, onSelect: (String) -> Unit) {
    val c = LocalTaleemColors.current
    val bg = MaterialTheme.colorScheme.surface
    val active = c.link
    val inactive = MaterialTheme.colorScheme.onSurfaceVariant
    val pill = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(0.85f)
    // 11.5sp at normal size, at most 1.3x bigger on screen with very large phone text.
    val labelMax = (11.5f * minOf(fontScale, 1.3f) / fontScale)
    val labelMin = (8.5f / fontScale).coerceAtMost(labelMax)
    val index = tabs.indexOfFirst { it.key == selected }.coerceAtLeast(0)
    Column(
        Modifier.fillMaxWidth()
            .shadow(12.dp, RectangleShape, clip = false, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.10f))
            .background(bg),
    ) {
        Box(Modifier.fillMaxWidth().height(Dimens.Hairline).background(c.divider))
        BoxWithConstraints(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).height(TabBarHeight)) {
            val w = maxWidth / tabs.size.coerceAtLeast(1)
            val pillWidth = minOf(58.dp, w - 8.dp)
            // One label size for every tab: the largest at which the longest label still fits.
            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
            val density = androidx.compose.ui.platform.LocalDensity.current
            val base = TabLabel.copy(fontWeight = FontWeight.Bold)
            val labelSize = remember(tabs.map { it.label }, w, labelMax, labelMin) {
                val room = with(density) { (w - 6.dp).toPx() }
                var size = labelMax
                while (size > labelMin && tabs.any { measurer.measure(it.label, base.copy(fontSize = size.sp), maxLines = 1).size.width > room }) size -= 0.25f
                size
            }
            val labelStyle = TabLabel.copy(fontSize = labelSize.sp)
            val x = animateDpAsState(w * index, Motion.bouncy(), label = "tabPill")
            // Gliding pill behind the active icon (moved in its layer, so the bar is not rebuilt on every frame).
            Box(Modifier.padding(top = 9.dp).size(width = pillWidth, height = 30.dp).graphicsLayer { translationX = (x.value + (w - pillWidth) / 2).toPx() }.clip(CircleShape).background(pill))
            Row(Modifier.fillMaxSize()) {
                tabs.forEach { t ->
                    val on = t.key == selected
                    val tint by animateColorAsState(if (on) active else inactive, Motion.quick(), label = "tabTint")
                    val bump = animateFloatAsState(if (on) 1.08f else 1f, Motion.bouncy(), label = "tabBump")
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { onSelect(t.key) }
                            .semantics { this.selected = on; contentDescription = t.label + if (t.badge > 0) ", ${t.badge} new" else "" }
                            .padding(top = 9.dp, bottom = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.height(30.dp), contentAlignment = Alignment.Center) {
                            Box {
                                Icon(t.icon, null, tint = tint, modifier = Modifier.size(22.dp).graphicsLayer { scaleX = bump.value; scaleY = bump.value })
                                if (t.badge > 0) {
                                    Box(
                                        Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-3).dp).size(9.dp).clip(CircleShape)
                                            .background(bg).padding(1.5.dp).clip(CircleShape).background(Tk.Problem),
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

/**
 * The "More" screen: a profile card on top, then the rest of the menu as grouped lists
 * (the website's sidebar groups), with a search box. Website pages open inside the app.
 */
@Composable
fun MoreMenu(items: List<NavItem>, selected: String, badges: Map<String, Int>, userName: String?, userRole: String?, schoolName: String?, modifier: Modifier = Modifier, onSelect: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val c = LocalTaleemColors.current
    val list = items.filter { it.key != "profile" }
    val groups = menuGroups(list, query)
    // Only the groups on the screen are built, so the menu is there right after the tap.
    LazyColumn(
        modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item("profile") { DarkCard(onClick = { onSelect("profile") }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(54.dp).clip(CircleShape).background(c.button), contentAlignment = Alignment.Center) {
                    Text(
                        (userName ?: "?").split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "?" },
                        color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(userName ?: "My profile", color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (userRole != null) Text(userRole, color = Tk.HeroGreen, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                    if (schoolName != null) Text(schoolName, color = Tk.HeroMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Profile", color = Tk.HeroMuted, style = MaterialTheme.typography.labelSmall)
                    Icon(TkIcons.Forward, null, tint = Color.White)
                }
            }
        } }
        if (list.size > 8) item("search") { SearchField(query, { query = it }, "Search menu") }
        if (groups.isEmpty()) item("nothing") {
            Text("Nothing matches “$query”.", color = c.subtle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 24.dp))
        }
        items(groups.size, { "group:${groups[it].first}" }, { "group" }) { g ->
            val (group, rows) = groups[g]
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GroupLabel(group, Modifier.padding(start = 4.dp, top = 8.dp))
                TCard(padding = PaddingValues(0.dp), spacing = 0.dp) {
                    rows.forEachIndexed { i, item ->
                        if (i > 0) RowDivider(Modifier.padding(start = 74.dp))
                        MenuRow(item, item.key == selected, badges[item.key] ?: 0) { onSelect(item.key) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuRow(item: NavItem, selected: Boolean, badge: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dimens.Row)
            .background(if (selected) LocalTaleemColors.current.tile else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(iconFor(item.key))
        Text(item.label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (badge > 0) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(Tk.Problem).padding(horizontal = 7.dp, vertical = 2.dp)) {
                Text(if (badge > 99) "99+" else "$badge", color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
            }
        }
        Icon(TkIcons.Forward, null, tint = LocalTaleemColors.current.subtle, modifier = Modifier.size(20.dp))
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
