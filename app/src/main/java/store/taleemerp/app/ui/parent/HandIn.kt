package store.taleemerp.app.ui.parent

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import store.taleemerp.core.data.DraftFile
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.network.HomeworkItem
import store.taleemerp.core.network.Submission
import store.taleemerp.core.util.HandInRules
import java.io.File

/* ------------------------------------------------------------ On the homework card */

/** The family's hand-in on a homework card: status, what was sent, teacher's note, and the button. */
@Composable
fun SubmissionBlock(h: HomeworkItem, hasDraft: Boolean, onHandIn: () -> Unit, onOpen: (store.taleemerp.core.network.Attachment) -> Unit, waiting: Boolean = false) {
    if (!h.takesHandIn) return
    val s = h.submission
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        s?.feedback?.takeIf { it.isNotBlank() }?.let { FeedbackNote(it, returned = s.status == "returned") }
        if (waiting) {
            Text("Waiting for internet — it will be sent by itself", style = MaterialTheme.typography.labelSmall, color = LocalTaleemColors.current.warning)
            return@Column
        }
        if (hasDraft && h.canHandIn) Text("Not sent yet — saved on this phone", style = MaterialTheme.typography.labelSmall, color = LocalTaleemColors.current.warning)
        if (h.canHandIn) {
            val label = when {
                s?.status == "returned" -> "Send corrected work"
                hasDraft -> "Finish and send"
                s != null -> "Send again"
                else -> "Hand in"
            }
            if (s == null || s.status == "returned" || hasDraft) Button(onClick = onHandIn) { Icon(Icons.Outlined.CloudUpload, null, Modifier.size(18.dp)); Text("  $label") }
            else OutlinedButton(onClick = onHandIn) { Text(label) }
        }
    }
}

fun submissionTone(status: String) = when (status) {
    "completed" -> Tone.Good
    "returned" -> Tone.Warn
    else -> Tone.Info
}

@Composable
private fun FeedbackNote(text: String, returned: Boolean) {
    val c = LocalTaleemColors.current
    Surface(shape = RoundedCornerShape(10.dp), color = if (returned) c.warning.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth()) {
        Text("Teacher: $text", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
    }
}

/* ------------------------------------------------------------ The sheet */

/**
 * Connects the hand-in sheet to the camera, photo picker and file picker.
 * The open homework and the camera's target file survive Android stopping the
 * app while the camera is open; the draft itself is saved on disk.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HandInHost(vm: ParentViewModel) {
    val ui by vm.handIn.collectAsStateWithLifecycle()
    val homework by vm.homework.collectAsStateWithLifecycle()
    var openFor by rememberSaveable { mutableStateOf<Long?>(null) }
    var cameraPath by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(ui?.homework?.id) { ui?.let { openFor = it.homework.id } }
    // Reopen after Android restarted the app (e.g. while the camera was open).
    LaunchedEffect(openFor, homework.data) {
        val id = openFor ?: return@LaunchedEffect
        if (vm.handIn.value == null) homework.data?.let { p -> (p.upcoming + p.past).firstOrNull { it.id == id } }?.let(vm::startHandIn)
    }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = cameraPath
        cameraPath = null
        if (path != null) { if (ok) vm.addCameraPhoto(File(path)) else store.taleemerp.app.Discard.file(File(path)) }
    }
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(5)) { uris -> vm.addPhotos(uris) }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> uri?.let(vm::addPdf) }

    val current = ui ?: return
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = { if (!current.sending) { openFor = null; vm.closeHandIn() } }, sheetState = sheet) {
        HandInSheet(
            ui = current,
            onBody = vm::setBody,
            onCamera = { vm.cameraTarget()?.let { (file, uri) -> cameraPath = file.absolutePath; camera.launch(uri) } },
            onPhotos = { photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onPdf = { pdf.launch(arrayOf("application/pdf")) },
            onRemove = vm::removeFile,
            onSend = vm::send,
            onClose = { openFor = null; vm.closeHandIn() },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HandInSheet(
    ui: HandInUi,
    onBody: (String) -> Unit,
    onCamera: () -> Unit,
    onPhotos: () -> Unit,
    onPdf: () -> Unit,
    onRemove: (DraftFile) -> Unit,
    onSend: () -> Unit,
    onClose: () -> Unit,
) {
    val h = ui.homework
    val type = h.submissionType
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ui.sent?.let { SentDone(it, onClose); return@Column }
        if (ui.queued) { QueuedDone(onClose); return@Column }
        Text(if (h.submission?.status == "returned") "Send corrected work" else "Hand in homework", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text("${h.title} · ${HandInRules.hint(type)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        h.submission?.takeIf { it.status == "returned" }?.feedback?.let { FeedbackNote(it, returned = true) }

        if (HandInRules.allowsText(type)) {
            OutlinedTextField(
                value = ui.draft.body,
                onValueChange = onBody,
                label = { Text("Answer") },
                enabled = !ui.sending,
                minLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (HandInRules.allowsPhotos(type)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val enabled = !ui.sending && !ui.busy
                OutlinedButton(onClick = onCamera, enabled = enabled) { Icon(Icons.Outlined.CameraAlt, null, Modifier.size(18.dp)); Text("  Camera") }
                OutlinedButton(onClick = onPhotos, enabled = enabled) { Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(18.dp)); Text("  Photos") }
                if (HandInRules.allowsPdf(type)) OutlinedButton(onClick = onPdf, enabled = enabled) { Icon(Icons.Outlined.PictureAsPdf, null, Modifier.size(18.dp)); Text("  PDF") }
            }
            Text("Up to 5. Photos are made smaller before sending to save data.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
        ui.draft.files.forEach { f -> DraftFileRow(f, enabled = !ui.sending) { onRemove(f) } }

        ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (ui.sending) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(progress = { ui.progress }, modifier = Modifier.fillMaxWidth().clip(CircleShape))
                Text(if (ui.progress >= 0.99f) "Almost done…" else "Sending… ${(ui.progress * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
            }
        }
        Button(onClick = onSend, enabled = !ui.sending && !ui.busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Icon(Icons.Outlined.CloudUpload, null, Modifier.size(18.dp))
            Text(if (ui.error != null && !ui.sending) "  Send again" else "  Send to teacher")
        }
        Text("Your work is saved on this phone until it reaches the school.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DraftFileRow(f: DraftFile, enabled: Boolean, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            if (f.isImage) AsyncImage(model = File(f.path), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(52.dp))
            else Icon(Icons.Outlined.PictureAsPdf, null, tint = MaterialTheme.colorScheme.error)
        }
        Column(Modifier.weight(1f)) {
            Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
            Text(sizeLabel(f.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onRemove, enabled = enabled, modifier = Modifier.semantics { contentDescription = "Remove ${f.name}" }) { Icon(Icons.Outlined.Close, null) }
    }
}

@Composable
private fun SentDone(s: Submission, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Outlined.CheckCircle, null, tint = LocalTaleemColors.current.success, modifier = Modifier.size(56.dp))
        Text(if (s.version > 1) "Corrected work sent" else "Homework handed in", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text("The teacher will check it. You will be told when it is checked.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Done") }
    }
}

@Composable
private fun QueuedDone(onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Outlined.CloudUpload, null, tint = LocalTaleemColors.current.warning, modifier = Modifier.size(56.dp))
        Text("Saved on this phone", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text("There is no internet right now. The homework will be sent by itself as soon as there is signal, even if you close the app.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onClose, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("OK") }
    }
}

fun sizeLabel(bytes: Long): String = if (bytes < 1024 * 1024) "${(bytes / 1024).coerceAtLeast(1)} KB" else String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0)
