package store.taleemerp.app.ui.parent

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.motion.AppSheet
import store.taleemerp.app.ui.motion.afterArriving
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.InitialsAvatar
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalEntrance
import store.taleemerp.core.designsystem.LocalPageBottom
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Motion
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.RisingColumn
import store.taleemerp.core.designsystem.RoundPhoto
import store.taleemerp.core.designsystem.Skeleton
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.rememberHaptics
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.Child
import store.taleemerp.core.util.Formats

/**
 * Frame of every parent screen: pull to refresh, skeleton on the very first
 * load, the saved copy otherwise, and a quiet note when showing saved data
 * because the phone is offline.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ScreenFrame(
    resource: Resource<T>,
    onRefresh: () -> Unit,
    header: (@Composable ColumnScope.() -> Unit)? = null,
    empty: (T) -> Boolean = { false },
    emptyContent: @Composable () -> Unit = {},
    content: @Composable ColumnScope.(T) -> Unit,
) {
    val data = afterArriving(resource.data)
    PullToRefreshBox(isRefreshing = resource.loading && resource.data != null, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(16.dp).padding(bottom = LocalPageBottom.current), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                header?.invoke(this)
                val error = resource.error
                when {
                    data == null && error != null -> ErrorNote(error)
                    data == null -> repeat(4) { Skeleton(Modifier.fillMaxWidth().height(if (it == 0) 120.dp else 76.dp)) }
                    else -> {
                        if (error != null) SavedNote(resource.savedAt)
                        if (empty(data)) emptyContent()
                        else if (LocalEntrance.current?.plays == true) RisingColumn(14.dp) { content(data) }
                        else content(data)
                    }
                }
            }
        }
    }
}

@Composable
fun SavedNote(savedAt: Long?) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(TkIcons.CloudOff, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Showing saved information" + (savedAt?.let { " from ${Formats.ago(it)}" } ?: "") + ". Pull down to try again.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Parents with several children pick one here; with one child there is nothing to pick. [onDark]: on a dark header. */
@Composable
fun ChildSwitcher(children: List<Child>, selected: Long?, onDark: Boolean = false, onSelect: (Long) -> Unit) {
    if (children.size < 2) return
    val child = children.firstOrNull { it.id == selected } ?: children.first()
    if (children.size <= 4) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            children.forEach { c -> ChildPill(c, c.id == child.id, onDark) { onSelect(c.id) } }
        }
        return
    }
    var open by remember { mutableStateOf(false) }
    val t = LocalTaleemColors.current
    val text = if (onDark) Color.White else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(if (onDark) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button) { open = true }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ChildAvatar(child, 40)
        Column(Modifier.weight(1f)) {
            Text(child.name, style = MaterialTheme.typography.titleMedium, color = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(child.className, child.admissionNo).joinToString(", "), style = MaterialTheme.typography.bodySmall, color = if (onDark) Tk.HeroMuted else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("Switch", style = MaterialTheme.typography.labelLarge, color = if (onDark) text else t.link)
        Icon(TkIcons.Down, null, tint = if (onDark) text else t.link)
    }
    AppSheet(Unit.takeIf { open }, onClose = { open = false }) {
        Text("Choose a child", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
            children.forEach { c ->
                ListRow(c.name, text = listOfNotNull(c.className, c.admissionNo).joinToString(", "), picture = { ChildAvatar(c, 42) }, onClick = { onSelect(c.id); open = false }) {
                    if (c.id == child.id) Icon(TkIcons.Tick, "Chosen", tint = t.link)
                }
            }
        }
    }
}

@Composable
private fun ChildPill(c: Child, selected: Boolean, onDark: Boolean, onClick: () -> Unit) {
    val t = LocalTaleemColors.current
    val haptics = rememberHaptics()
    val on = if (onDark) t.cream to Tk.Ink else t.button to t.onButton
    val off = if (onDark) Color.White.copy(alpha = 0.12f) to Color.White else MaterialTheme.colorScheme.surface to MaterialTheme.colorScheme.onSurface
    val bg by animateColorAsState((if (selected) on else off).first, Motion.quick(), label = "childBg")
    val fg by animateColorAsState((if (selected) on else off).second, Motion.quick(), label = "childFg")
    Row(
        Modifier.heightIn(min = 44.dp).clip(CircleShape).background(bg)
            .then(if (onDark || selected) Modifier else Modifier.border(1.dp, t.border, CircleShape))
            .selectable(selected, role = Role.Tab) { if (!selected) haptics.tick(); onClick() }
            .padding(start = 5.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ChildAvatar(c, 32)
        Text(firstName(c.name), color = fg, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun ChildAvatar(c: Child, size: Int) {
    if (c.photoUrl != null) {
        RoundPhoto(c.photoUrl!!, size.dp)
    } else {
        InitialsAvatar(c.name, size = size.dp)
    }
}

@Composable
fun SectionTitle(text: String, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

/** A white card as wide as the screen. */
@Composable
fun InfoCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    TCard(modifier.fillMaxWidth(), onClick = onClick, content = content)

/** Status with a dot: Present, Overdue, Paid… */
@Composable
fun Chip(text: String, tone: Tone) = Pill(
    text,
    when (tone) {
        Tone.Good -> PillTone.Good
        Tone.Warn -> PillTone.Warn
        Tone.Bad -> PillTone.Bad
        Tone.Info -> PillTone.Info
        Tone.Muted -> PillTone.Muted
    },
)

enum class Tone { Good, Warn, Bad, Info, Muted }

fun attendanceTone(status: String?): Tone = when (status) {
    "present" -> Tone.Good
    "late" -> Tone.Warn
    "leave" -> Tone.Info
    "absent" -> Tone.Bad
    else -> Tone.Muted
}

fun attendanceColor(status: String?): Color? = when (status) {
    "present" -> Tk.Good
    "late" -> Tk.MarkGold
    "leave" -> Tk.BlueText
    "absent" -> Tk.MarkRed
    else -> null
}

@Composable
fun Attachments(items: List<Attachment>, onOpen: (Attachment) -> Unit) {
    if (items.isEmpty()) return
    Column {
        items.forEach { a ->
            TextButton(onClick = { onOpen(a) }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                Icon(TkIcons.Clip, null, Modifier.size(16.dp))
                Text(" " + a.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun NothingHere(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, message: String) {
    EmptyState(icon, title, message, modifier = Modifier.padding(top = 24.dp))
}
