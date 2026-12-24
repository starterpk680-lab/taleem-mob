package store.taleemerp.app.ui.teacher

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File
import store.taleemerp.app.Discard
import store.taleemerp.app.ui.parent.sizeLabel
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.FieldLabel
import store.taleemerp.core.designsystem.InputShape
import store.taleemerp.core.designsystem.LocalMessages
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.MessageCapsule
import store.taleemerp.core.designsystem.Selector
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TextScaleAtMost
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.network.ClassOption

/** Choose one from a list: looks like a [TextInput], opens a menu. Long names wrap inside the menu instead of being cut. */
@Composable
fun <T> Picker(label: String, options: List<Pair<T, String>>, selected: T, enabled: Boolean = true, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val c = LocalTaleemColors.current
    val chosen = options.firstOrNull { it.first == selected }?.second
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        Box {
            Row(
                Modifier.fillMaxWidth().heightIn(min = Dimens.Button).clip(InputShape).background(MaterialTheme.colorScheme.surface).border(1.5.dp, c.border, InputShape)
                    .clickable(enabled = enabled && options.isNotEmpty(), role = Role.DropdownList) { open = true }
                    .semantics { contentDescription = "$label, ${chosen ?: "nothing chosen"}" }.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(chosen ?: "Choose", Modifier.weight(1f).clearAndSetSemantics { }, style = MaterialTheme.typography.bodyLarge, color = if (chosen == null) c.subtle else MaterialTheme.colorScheme.onSurface)
                Icon(TkIcons.Down, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            DropdownMenu(open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 360.dp)) {
                options.forEach { (value, text) ->
                    DropdownMenuItem(text = { Text(text) }, onClick = { onSelect(value); open = false }, trailingIcon = if (value == selected) ({ Icon(TkIcons.Tick, null, Modifier.size(18.dp), tint = c.link) }) else null)
                }
            }
        }
    }
}

/** One section of the class, or all of them. Not asked for when the class has only one. */
@Composable
internal fun SectionChoice(cls: ClassOption?, selected: Long?, enabled: Boolean, onSelect: (Long?) -> Unit) {
    if (cls == null || cls.sections.size < 2) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel("Section")
        Selector(listOf("All") + cls.sections.map { it.name }, cls.sections.indexOfFirst { it.id == selected } + 1, { i -> if (enabled) onSelect(cls.sections.getOrNull(i - 1)?.id) }, wrap = true)
    }
}

/** A student's roll number where other lists have a picture: teachers work down their register by it. */
@Composable
fun RollNo(n: Int?, size: Dp = 42.dp) = Box(Modifier.size(size).clip(CircleShape).background(LocalTaleemColors.current.tile), contentAlignment = Alignment.Center) {
    TextScaleAtMost(1.2f) { Text(n?.toString() ?: "–", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
}

/**
 * "Saved", "Sent" or what went wrong. In the app the message capsule tells it (`Tell` in the tabs);
 * where there is no capsule (a screen drawn on its own) it is a line on the page.
 */
@Composable
fun NoticeStrip(notice: Told?) {
    if (LocalMessages.current != null || notice == null || notice.text.isBlank()) return
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { MessageCapsule(notice) }
}

/** Thumbnail / PDF icon, name, size and a remove button. */
@Composable
fun UploadRow(f: ApiWriter.Upload, enabled: Boolean, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            if (f.mime.startsWith("image/")) AsyncImage(model = f.file, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp))
            else Icon(TkIcons.Document, null, tint = MaterialTheme.colorScheme.error)
        }
        Column(Modifier.weight(1f)) {
            Text(f.name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            Text(remember(f.file) { sizeLabel(f.file.length()) }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onRemove, enabled = enabled, modifier = Modifier.semantics { contentDescription = "Remove ${f.name}" }) { Icon(TkIcons.Close, null) }
    }
}

/**
 * Camera / Photos / PDF buttons. The camera writes into the app's own folder
 * (no camera permission); the target survives Android restarting the app.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttachButtons(
    enabled: Boolean,
    cameraTarget: () -> Pair<File, Uri>?,
    onCamera: (File) -> Unit,
    onPhotos: (List<Uri>) -> Unit,
    onPdf: ((Uri) -> Unit)? = null,
) {
    var cameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = cameraPath
        cameraPath = null
        if (path != null) { if (ok) onCamera(File(path)) else Discard.file(File(path)) }
    }
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(3)) { onPhotos(it) }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { onPdf?.invoke(it) } }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SoftButton(onClick = { cameraTarget()?.let { (f, u) -> cameraPath = f.absolutePath; camera.launch(u) } }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(TkIcons.Camera, null, Modifier.size(18.dp)); Text("  Camera")
        }
        SoftButton(onClick = { photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(TkIcons.Photo, null, Modifier.size(18.dp)); Text("  Photos")
        }
        if (onPdf != null) SoftButton(onClick = { pdf.launch(arrayOf("application/pdf")) }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(TkIcons.Document, null, Modifier.size(18.dp)); Text("  PDF")
        }
    }
}

/** "Thu, 10 Dec" with "Today" / "Tomorrow" where it applies. */
fun dayLabel(ymd: String, today: String): String = when (ymd) {
    today -> "Today"
    store.taleemerp.core.util.Formats.addDays(today, 1) -> "Tomorrow"
    store.taleemerp.core.util.Formats.addDays(today, -1) -> "Yesterday"
    else -> store.taleemerp.core.util.Formats.dayShort(ymd)
}
