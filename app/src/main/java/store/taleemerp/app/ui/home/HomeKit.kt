package store.taleemerp.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.teacher.NoticeStrip
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.BarButton
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.EvenRow
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.QuickTile
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.designsystem.wholeWords
import store.taleemerp.core.network.Me
import store.taleemerp.core.util.Formats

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
 * The bar at the top of a home with a dark header: photo (opens the profile), "Good morning · Thu, 24 Dec",
 * "Zain, Owner" and the bell. It stays while the page scrolls.
 */
@Composable
fun RowScope.HomeBar(name: String?, role: String?, date: String?, unread: Boolean, onProfile: () -> Unit, onBell: () -> Unit) {
    // With large text only what matters most: there is one line for each.
    val large = LocalDensity.current.fontScale > 1.25f
    Avatar(name ?: "?", 44.dp, Modifier.clip(CircleShape).clickable(onClickLabel = "Profile", role = Role.Button, onClick = onProfile), selected = true)
    Column(Modifier.weight(1f)) {
        var fits by remember(date) { mutableStateOf(true) } // the date only where all of it fits
        Text(
            listOfNotNull(Formats.greeting(), date?.takeIf { !large && fits }?.let { Formats.dayShort(it) }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted,
            maxLines = 1, overflow = TextOverflow.Ellipsis, onTextLayout = { if (it.hasVisualOverflow) fits = false },
        )
        Text(listOfNotNull(name, role.takeIf { !large || name == null }).joinToString(", "), style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Box {
        BarButton(TkIcons.Bell, if (unread) "Notifications, new" else "Notifications", onBell, dark = true)
        if (unread) Box(Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 11.dp).size(9.dp).clip(CircleShape).background(Tk.Problem))
    }
}

/** One of the buttons under a home's header. */
class HomeAction(val icon: ImageVector, val label: String, val accent: Accent = Accent.Green, val open: () -> Unit)

/** The things done most, at most four beside each other; two when the phone's text is very large, so the names stay whole. */
@Composable
fun HomeActions(actions: List<HomeAction>) {
    val perRow = if (LocalDensity.current.fontScale > 1.4f) 2 else 4
    actions.take(4).chunked(perRow).forEach { row ->
        EvenRow(spacing = 6.dp) {
            row.forEach { QuickTile(it.icon, it.label, it.open, Modifier.weight(1f), it.accent) }
            repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** The see-through card on a home's dark header: the lamp, the child, the lesson now. */
@Composable
fun HeroCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable BoxScope.() -> Unit) = Box(
    modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.13f), Color.White.copy(alpha = 0.05f))))
        .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
    content = content,
)

/** The light button on a dark header ("Take attendance"). */
@Composable
fun CreamButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) = Button(
    onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = LocalTaleemColors.current.cream, contentColor = Tk.Ink), modifier = modifier.heightIn(min = 44.dp),
) { Text(text, Modifier.wholeWords(), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center) }

/* ------------------------------------------------------------ The school's plan */

/** What stands at the top of the owner's home: the school's plan ends soon, or nothing can be changed any more. */
val LocalSchoolNote = androidx.compose.runtime.compositionLocalOf<String?> { null }

/**
 * The same people as on the website: the owner and whoever may see the bills. Teachers, parents and
 * students never read here how the school stands with its plan. [blocked]: what the server says when
 * the school is closed for now.
 */
fun schoolNote(me: Me?, blocked: String?): String? {
    if (me == null || me.user.userType != "staff" || !(me.user.isOwner || "billing.view" in me.permissions)) return null
    val s = me.subscription
    return when {
        blocked != null -> blocked
        s.status == "grace" -> "Your subscription has ended. You can view information but not change it. Renew on the website to go on."
        s.expiring -> when (val days = s.daysLeft ?: 0) {
            0 -> "Your plan ends today."
            1 -> "Your plan ends tomorrow."
            else -> "Your plan ends in $days days."
        } + " Renew on the website to keep every feature."
        else -> null
    }
}

/** The first part of a home, when there is something to say. */
@Composable
fun homeHeader(notice: Told? = null): (@Composable ColumnScope.() -> Unit)? {
    val note = LocalSchoolNote.current
    if (note == null && notice == null) return null
    return {
        NoticeStrip(notice)
        if (note != null) TCard(Modifier.padding(bottom = Dimens.Gap), padding = RowsPadding) { ListRow("Your school's plan", text = note, picture = { IconTile(TkIcons.Info, accent = Accent.Gold) }) }
    }
}
