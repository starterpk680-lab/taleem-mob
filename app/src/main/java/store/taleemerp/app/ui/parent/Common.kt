package store.taleemerp.app.ui.parent

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.InitialsAvatar
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Skeleton
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.TCard
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.sp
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
    PullToRefreshBox(isRefreshing = resource.loading && resource.data != null, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                header?.invoke(this)
                val data = resource.data
                val error = resource.error
                when {
                    data == null && error != null -> ErrorNote(error)
                    data == null -> repeat(4) { Skeleton(Modifier.fillMaxWidth().height(if (it == 0) 120.dp else 76.dp)) }
                    else -> {
                        if (error != null) SavedNote(resource.savedAt)
                        if (empty(data)) emptyContent() else content(data)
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
            Icon(Icons.Outlined.CloudOff, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Showing saved information" + (savedAt?.let { " from ${Formats.ago(it)}" } ?: "") + ". Pull down to try again.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Parents with several children pick one here; hidden when there is only one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChildSwitcher(children: List<Child>, selected: Long?, onSelect: (Long) -> Unit) {
    val child = children.firstOrNull { it.id == selected } ?: children.firstOrNull() ?: return
    var open by remember { mutableStateOf(false) }
    if (children.size in 2..4) {
        // Child switcher pills (handoff 2e): tap to switch; every card below updates.
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            children.forEach { c -> ChildPill(c, c.id == child.id) { onSelect(c.id) } }
        }
        return
    }
    Card(
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(enabled = children.size > 1) { open = true },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ChildAvatar(child, 44)
            Column(Modifier.weight(1f)) {
                Text(child.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(child.className, child.admissionNo).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (children.size > 1) {
                Text("Switch", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Icon(Icons.Outlined.ExpandMore, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }) {
            Text("Choose a child", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            Column(Modifier.padding(bottom = 24.dp)) {
                children.forEach { c ->
                    ListItem(
                        headlineContent = { Text(c.name, fontWeight = if (c.id == child.id) FontWeight.SemiBold else null) },
                        supportingContent = { Text(listOfNotNull(c.className, c.admissionNo).joinToString(" · ")) },
                        leadingContent = { ChildAvatar(c, 40) },
                        modifier = Modifier.clickable { onSelect(c.id); open = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChildPill(c: Child, selected: Boolean, onClick: () -> Unit) {
    val t = LocalTaleemColors.current
    val bg by androidx.compose.animation.animateColorAsState(if (selected) t.selected else MaterialTheme.colorScheme.surface, label = "childBg")
    val fg by androidx.compose.animation.animateColorAsState(if (selected) t.onSelected else MaterialTheme.colorScheme.onSurface, label = "childFg")
    Row(
        Modifier.heightIn(min = 44.dp).clip(CircleShape).background(bg)
            .border(1.dp, if (selected) t.selected else t.borderInput, CircleShape)
            .clickable(role = androidx.compose.ui.semantics.Role.Tab, onClick = onClick)
            .padding(start = 5.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (c.photoUrl != null) ChildAvatar(c, 32) else Avatar(c.name, 32.dp, selected = selected)
        Text(c.name.substringBefore(' '), color = fg, style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.5.sp))
    }
}

@Composable
fun ChildAvatar(c: Child, size: Int) {
    if (c.photoUrl != null) {
        AsyncImage(model = c.photoUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size.dp).clip(CircleShape))
    } else {
        InitialsAvatar(c.name, size = size.dp)
    }
}

@Composable
fun SectionTitle(text: String, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

/** P-Card from the design handoff: white, 1px border, radius 16, no shadow. */
@Composable
fun InfoCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) =
    TCard(modifier.fillMaxWidth(), onClick = onClick, content = content)

/** Small coloured label (pill): Present, Overdue, Paid… */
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

fun attendanceColor(status: String?, c: store.taleemerp.core.designsystem.TaleemColors, error: Color, info: Color): Color? = when (status) {
    "present" -> c.success
    "late" -> c.warning
    "leave" -> info
    "absent" -> error
    else -> null
}

@Composable
fun Attachments(items: List<Attachment>, onOpen: (Attachment) -> Unit) {
    if (items.isEmpty()) return
    Column {
        items.forEach { a ->
            TextButton(onClick = { onOpen(a) }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                Icon(Icons.Outlined.AttachFile, null, Modifier.size(16.dp))
                Text(" " + a.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun NothingHere(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, message: String) {
    EmptyState(icon, title, message, modifier = Modifier.padding(top = 24.dp))
}
