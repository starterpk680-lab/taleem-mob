package store.taleemerp.app.ui.teacher

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import store.taleemerp.app.Discard
import store.taleemerp.app.ui.parent.sizeLabel
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.designsystem.LocalTaleemColors
import java.io.File

/** A labelled drop-down. Long names wrap inside the menu instead of being cut. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> Picker(label: String, options: List<Pair<T, String>>, selected: T, enabled: Boolean = true, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { if (enabled) open = it }) {
        OutlinedTextField(
            value = options.firstOrNull { it.first == selected }?.second.orEmpty(),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = { onSelect(value); open = false })
            }
        }
    }
}

/** Green "saved" strip at the top of a screen. */
@Composable
fun NoticeStrip(message: String?) {
    if (message.isNullOrBlank()) return
    val c = LocalTaleemColors.current
    Surface(shape = RoundedCornerShape(12.dp), color = c.success.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CheckCircle, null, tint = c.success)
            Text(message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Thumbnail / PDF icon, name, size and a remove button. */
@Composable
fun UploadRow(f: ApiWriter.Upload, enabled: Boolean, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            if (f.mime.startsWith("image/")) AsyncImage(model = f.file, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp))
            else Icon(Icons.Outlined.PictureAsPdf, null, tint = MaterialTheme.colorScheme.error)
        }
        Column(Modifier.weight(1f)) {
            Text(f.name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            Text(remember(f.file) { sizeLabel(f.file.length()) }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onRemove, enabled = enabled, modifier = Modifier.semantics { contentDescription = "Remove ${f.name}" }) { Icon(Icons.Outlined.Close, null) }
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
        OutlinedButton(onClick = { cameraTarget()?.let { (f, u) -> cameraPath = f.absolutePath; camera.launch(u) } }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.CameraAlt, null, Modifier.size(18.dp)); Text("  Camera")
        }
        OutlinedButton(onClick = { photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(18.dp)); Text("  Photos")
        }
        if (onPdf != null) OutlinedButton(onClick = { pdf.launch(arrayOf("application/pdf")) }, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.PictureAsPdf, null, Modifier.size(18.dp)); Text("  PDF")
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
