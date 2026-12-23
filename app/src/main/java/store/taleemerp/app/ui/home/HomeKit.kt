package store.taleemerp.app.ui.home

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalDensity
import store.taleemerp.core.util.Formats
import store.taleemerp.core.designsystem.BarButton
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.DotBadge
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons

/** Unread notifications, provided by the app frame so every home header can show the bell dot. */
val LocalUnreadNotifications = androidx.compose.runtime.compositionLocalOf { 0 }

/** "Owner", "Admin", "Teacher", "Parent" or "Student" for the signed-in person. */
val LocalUserRole = androidx.compose.runtime.compositionLocalOf<String?> { null }

/** The screens this person can open (their menu). Buttons that jump to a screen they don't have are hidden. Null = not known (previews). */
val LocalOpenable = androidx.compose.runtime.compositionLocalOf<Set<String>?> { null }

/** True when [key] is in this person's menu (or the menu is not known, as in previews). */
@androidx.compose.runtime.Composable
fun canOpen(key: String): Boolean = LocalOpenable.current?.contains(key) ?: true

/** The signed-in person's name (for greetings). */
val LocalUserName = androidx.compose.runtime.compositionLocalOf<String?> { null }

/** Greeting header: avatar (opens the profile), "Thu, 11 Dec · Teacher", "Good morning, Sana". */
@Composable
fun GreetingHeader(caption: String, title: String, avatarName: String?, unread: Boolean, onBell: (() -> Unit)?, modifier: Modifier = Modifier, onAvatar: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (avatarName != null) Avatar(avatarName, 44.dp, if (onAvatar != null) Modifier.clip(CircleShape).clickable(onClickLabel = "Profile", role = Role.Button, onClick = onAvatar) else Modifier)
        Column(Modifier.weight(1f)) {
            Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onBell != null) Bell(unread, onBell)
    }
}

@Composable
private fun Bell(unread: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp).clip(CircleShape).clickable(onClick = onClick).semantics { contentDescription = if (unread) "Notifications, new" else "Notifications" },
        contentAlignment = Alignment.Center,
    ) {
        DotBadge(unread) { Icon(TkIcons.Bell, null, Modifier.size(21.dp), tint = LocalTaleemColors.current.text2) }
    }
}

/**
 * The bar at the top of a home with a dark header: photo (opens the profile), "Good morning · Thu, 24 Dec",
 * "Zain, Owner" and the bell. It stays while the page scrolls.
 */
@Composable
fun RowScope.HomeBar(name: String?, role: String?, date: String?, unread: Boolean, onProfile: () -> Unit, onBell: () -> Unit) {
    // With large text only what matters most: there is one line for each.
    val large = LocalDensity.current.fontScale > 1.25f
    Avatar(name ?: "?", 44.dp, Modifier.clip(CircleShape).clickable(onClickLabel = "Profile", role = Role.Button, onClick = onProfile), selected = true)
    Column(Modifier.weight(1f)) {
        Text(listOfNotNull(Formats.greeting(), date?.takeIf { !large }?.let { Formats.dayShort(it) }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(listOfNotNull(name, role.takeIf { !large || name == null }).joinToString(", "), style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Box {
        BarButton(TkIcons.Bell, if (unread) "Notifications, new" else "Notifications", onBell, dark = true)
        if (unread) Box(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 11.dp).size(9.dp).clip(CircleShape).background(Tk.Problem))
    }
}
