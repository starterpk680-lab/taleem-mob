package store.taleemerp.app.ui.home

import store.taleemerp.core.designsystem.LargeTitle
import store.taleemerp.core.designsystem.LocalPageBottom
import store.taleemerp.core.update.showsCard
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import store.taleemerp.app.navigation.NavItem
import store.taleemerp.app.navigation.RoleNav
import store.taleemerp.app.push.OpenRequest
import store.taleemerp.app.ui.motion.LocalOpenedScreens
import store.taleemerp.app.ui.motion.OpenOver
import store.taleemerp.app.ui.motion.rememberOpenedScreens
import store.taleemerp.app.ui.notifications.NotificationsScreen
import store.taleemerp.app.ui.notifications.NotificationsViewModel
import store.taleemerp.app.ui.notifications.PushPrompt
import store.taleemerp.app.ui.profile.ProfileScreen
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.PrimaryButton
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
    val actions = remember(me, items) { me?.let { RoleNav.quickActions(it.user.userType, it.user.isOwner, it.permissions, items) } ?: emptyList() }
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
        actions = actions,
        edgeToEdge = { key -> me?.let { drawsItsOwnTop(key, RoleNav.layout(it.user.userType, it.user.isOwner, it.permissions)) } == true },
        topShown = waiting.isNotEmpty() || upd.showsCard,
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
            ScreenHost.Parent -> store.taleemerp.app.ui.parent.ParentTab(parentVm, key, choose)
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

/** Screens with a large title or a dark header: they draw behind the phone's clock themselves. All others start below it. */
fun drawsItsOwnTop(key: String, layout: store.taleemerp.app.navigation.Layout): Boolean = when (hostFor(key, layout)) {
    ScreenHost.Admin -> key in setOf("home", "students", "attendance", "staff-attendance", "fees", "collect", "receipts", "expenses")
    ScreenHost.Parent, ScreenHost.Teacher, ScreenHost.TeacherClasses -> true
    ScreenHost.School -> key == "marks"
    else -> false
}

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

/** Shown only if a menu item has no app screen: it opens on the website, signed in. */
@Composable
fun OnWebsite(item: NavItem, onOpen: () -> Unit) {
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = LocalPageBottom.current), contentAlignment = Alignment.TopCenter) {
        LargeTitle(item.label)
        EmptyState(
            icon = iconFor(item.key),
            title = item.label,
            message = "Tap below to open ${item.label}.",
            modifier = Modifier.padding(top = 96.dp),
            action = {
                Spacer(Modifier.height(4.dp))
                PrimaryButton("Open ${item.label}", onClick = onOpen, modifier = Modifier.padding(horizontal = 24.dp))
            },
        )
    }
}
