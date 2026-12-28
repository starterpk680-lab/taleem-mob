package store.taleemerp.app.ui.home

import store.taleemerp.core.designsystem.Avatar
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import store.taleemerp.app.navigation.NavItem
import store.taleemerp.app.navigation.QuickAction
import store.taleemerp.app.ui.motion.AppSheet
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.DarkCard
import store.taleemerp.core.designsystem.GroupLabel
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.LargeTitlePage
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.ResponsiveGrid
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SearchField
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.pressable
import store.taleemerp.core.designsystem.wholeWords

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

private val GROUPS = listOf("My child", "My school day", "School", "Overview", "Academics", "Students", "Fees & accounts", "Attendance", "Examinations", "Communication", "School life", "HR & payroll", "People", "Institution", "More", "Account")

/** Groups in menu order (the website's sidebar order); "Account" always last. */
fun menuGroups(items: List<NavItem>, query: String = ""): List<Pair<String, List<NavItem>>> {
    val q = query.trim()
    val shown = if (q.isEmpty()) items else items.filter { it.label.contains(q, ignoreCase = true) || it.group.contains(q, ignoreCase = true) }
    return shown.groupBy { it.group.ifBlank { groupFor(it.key) } }.toList().sortedBy { (group, _) -> GROUPS.indexOf(group).takeIf { it >= 0 } ?: GROUPS.indexOf("More") }
}

/** The filled part of a tool's icon, so neighbours can be told apart at a glance. */
private fun accentFor(key: String): Accent = when (key) {
    "attendance", "expenses", "receipts", "exams", "marks", "timetable", "classes", "calendar", "staff", "staff-attendance", "notices", "invoices", "password-requests" -> Accent.Gold
    "homework", "diary", "library", "notifications" -> Accent.Red
    else -> when {
        key.startsWith("web:academics/periods") || key.startsWith("web:academics/timetable") || key.startsWith("web:accounts") || key.startsWith("web:question") || key.startsWith("web:attendance") -> Accent.Gold
        key.startsWith("web:diary") || key.startsWith("web:homework") -> Accent.Red
        else -> Accent.Green
    }
}

/**
 * "All tools": the person's profile on top, then their whole menu as groups of tiles (the website's
 * sidebar groups), with a search box. Website pages open inside the app.
 */
@Composable
fun AllTools(items: List<NavItem>, badges: Map<String, Int>, userName: String?, userRole: String?, schoolName: String?, modifier: Modifier = Modifier, onSelect: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val c = LocalTaleemColors.current
    val list = items.filter { it.key != "profile" }
    val groups = remember(list, query) { menuGroups(list, query) }
    // Four in a row on most phones, two with the largest text.
    val narrowest = if (LocalDensity.current.fontScale > 1.3f) 66.dp else 72.dp
    // Only the groups on the screen are built, so the menu is there right after the tap.
    LargeTitlePage("All tools", modifier) {
        item("profile", "profile") { Box(Modifier.padding(top = 10.dp)) { ProfileCard(userName, userRole, schoolName) { onSelect("profile") } } }
        if (list.size > 8) item("search", "search") { SearchField(query, { query = it }, "Search menu", Modifier.padding(top = 14.dp)) }
        if (groups.isEmpty()) item("nothing") {
            Text("Nothing matches “$query”.", color = c.subtle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 24.dp))
        }
        items(groups.size, { "group:${groups[it].first}" }, { "group" }) { g ->
            val (group, tools) = groups[g]
            Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GroupLabel(group, Modifier.padding(start = 4.dp))
                TCard(padding = PaddingValues(horizontal = 6.dp, vertical = 12.dp)) {
                    ResponsiveGrid(tools.size, minItemWidth = narrowest, maxPerRow = 6, spacing = 4.dp, sameWidth = true) { i, m ->
                        Tool(tools[i], badges[tools[i].key] ?: 0, m) { onSelect(tools[i].key) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(userName: String?, userRole: String?, schoolName: String?, onClick: () -> Unit) {
    // With very large text the arrow alone says it: the name needs the room.
    val large = LocalDensity.current.fontScale > 1.4f
    DarkCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Avatar(userName ?: "?", 54.dp, selected = true)
            Column(Modifier.weight(1f)) {
                Text(userName ?: "My profile", color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (userRole != null) Text(userRole, Modifier.wholeWords(), color = Tk.HeroGreen, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                if (schoolName != null) Text(schoolName, color = Tk.HeroMuted, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Column(horizontalAlignment = Alignment.End) {
                if (!large) Text("Profile", color = Tk.HeroMuted, style = MaterialTheme.typography.labelSmall)
                Icon(TkIcons.Forward, null, tint = Color.White)
            }
        }
    }
}

@Composable
private fun Tool(item: NavItem, badge: Int, modifier: Modifier, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Column(
        modifier.pressable(press).clickable(press, null, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { if (badge > 0) contentDescription = "$badge new" }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box {
            IconTile(iconFor(item.key), size = 52.dp, accent = accentFor(item.key))
            if (badge > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-5).dp).clip(CircleShape).background(Tk.Problem).padding(horizontal = 6.dp, vertical = 1.dp)) {
                Text(if (badge > 99) "99+" else "$badge", color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
            }
        }
        Text(
            item.label, Modifier.wholeWords(), color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
    }
}

/* ------------------------------------------------------------ The green + */

/** What the green + offers: up to four things to do, and the way to everything else. */
@Composable
fun QuickActionsSheet(actions: List<QuickAction>?, onClose: () -> Unit, onTools: () -> Unit, onSelect: (String) -> Unit) =
    AppSheet(actions, onClose) { QuickActions(it, onTools, onSelect) }

@Composable
fun QuickActions(actions: List<QuickAction>, onTools: () -> Unit, onSelect: (String) -> Unit) {
    val large = LocalDensity.current.fontScale > 1.4f
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("What do you want to do?", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleLarge)
        if (large) {
            // Rows instead of tiles, so that all of it fits on the screen.
            TCard(padding = RowsPadding, spacing = 0.dp) {
                actions.forEachIndexed { i, a ->
                    if (i > 0) ListDivider()
                    ListRow(a.label, picture = { IconTile(iconFor(a.key), accent = accentFor(a.key)) }, onClick = { onSelect(a.key) })
                }
            }
        } else ResponsiveGrid(actions.size, minItemWidth = 130.dp, maxPerRow = 2, spacing = 12.dp) { i, m ->
            val a = actions[i]
            TCard(m, onClick = { onSelect(a.key) }, padding = PaddingValues(16.dp)) {
                IconTile(iconFor(a.key), accent = accentFor(a.key))
                Text(a.label, Modifier.wholeWords().padding(top = 6.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        TCard(padding = RowsPadding, spacing = 0.dp) {
            val arrow: @Composable () -> Unit = { Icon(TkIcons.Forward, null, Modifier.size(20.dp), tint = LocalTaleemColors.current.subtle) }
            ListRow("All tools", text = "Everything you can use", picture = { IconTile(TkIcons.Grid) }, onClick = onTools, end = arrow.takeIf { !large })
        }
    }
}
