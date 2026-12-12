package store.taleemerp.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Notifications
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.DotBadge
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.SchoolLogo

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

/**
 * Home header (handoff 1a): school logo, "TaleemERP" with the school below,
 * campus pill and the bell with its unread dot.
 */
@Composable
fun BrandHeader(schoolName: String?, campus: String?, unread: Boolean, onBell: (() -> Unit)?, modifier: Modifier = Modifier, logoUrl: String? = null) {
    val c = LocalTaleemColors.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SchoolLogo(schoolName ?: "TaleemERP", logoUrl, size = 38.dp)
        Column(Modifier.weight(1f)) {
            Text(
                buildAnnotatedString {
                    append("Taleem")
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) { append("ERP") }
                },
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
            )
            if (schoolName != null) Text(schoolName, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (campus != null) {
            Row(
                Modifier.widthIn(max = 150.dp).clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.surface).border(1.dp, c.borderInput, RoundedCornerShape(9.dp)).padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Outlined.Apartment, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                Text(campus, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (onBell != null) Bell(unread, onBell)
    }
}

/** Greeting header (handoff 2d–2f): avatar, "Thu, 11 Dec · Teacher", "Good morning, Sana". */
@Composable
fun GreetingHeader(caption: String, title: String, avatarName: String?, unread: Boolean, onBell: (() -> Unit)?, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (avatarName != null) Avatar(avatarName, 42.dp)
        Column(Modifier.weight(1f)) {
            Text(caption, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        DotBadge(unread) { Icon(Icons.Outlined.Notifications, null, Modifier.size(21.dp), tint = LocalTaleemColors.current.text2) }
    }
}

/** "✦ Good evening, Zain · Owner" line at the top of the hero. */
@Composable
fun HeroGreeting(greeting: String, name: String?, role: String?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.heightIn(min = 20.dp)) {
        Icon(Icons.Outlined.AutoAwesome, null, tint = LocalTaleemColors.current.gold, modifier = Modifier.size(14.dp))
        Text(
            buildAnnotatedString {
                append("$greeting, ")
                if (name != null) withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Bold)) { append(name) }
                if (role != null) append("  ·  $role")
            },
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = Color(0xFFCBD5E1),
        )
    }
}
