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
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material.icons.outlined.WorkspacePremium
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
import store.taleemerp.app.navigation.NavItem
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
) {
    val me by vm.me.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf("home") }

    val items = me?.let { RoleNav.items(it.user.userType, it.user.isOwner, it.permissions, it.school.modules) }
        ?: listOf(NavItem("home", "Home", 1, ""), NavItem("profile", "Profile", 1, ""))
    if (items.none { it.key == selected }) selected = "home"

    ShellFrame(items, selected, { selected = it }, online, me?.school?.name, me?.school?.logoUrl) { key, wide ->
        val item = items.firstOrNull { it.key == key } ?: items.first()
        val family = me?.user?.userType == "parent" || me?.user?.userType == "student"
        when {
            family && key in store.taleemerp.app.ui.parent.PARENT_KEYS -> store.taleemerp.app.ui.parent.ParentTab(parentVm, key, wide) { selected = it }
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
    content: @Composable (key: String, wide: Boolean) -> Unit,
) {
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
                                icon = { Icon(iconFor(item.key), null) },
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
                                icon = { Icon(iconFor(item.key), null) },
                                label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                        if (more.isNotEmpty()) {
                            NavigationBarItem(
                                selected = more.any { it.key == selected },
                                onClick = { moreOpen = true },
                                icon = { Icon(Icons.Outlined.MoreHoriz, null) },
                                label = { Text("More") },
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
