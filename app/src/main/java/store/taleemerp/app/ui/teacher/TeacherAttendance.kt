package store.taleemerp.app.ui.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.parent.InfoCard
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.ScreenFrame
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.network.Register
import store.taleemerp.core.network.RegisterSheet
import store.taleemerp.core.network.RosterStudent

/** Which register to take (when the teacher has more than one). */
@Composable
fun RegisterPicker(res: Resource<store.taleemerp.core.network.TeacherHome>, onRefresh: () -> Unit, onPick: (Long) -> Unit) {
    ScreenFrame(res, onRefresh, empty = { it.registers.isEmpty() || !it.can.attendance }, emptyContent = {
        NothingHere(Icons.Outlined.EventAvailable, "No registers for you", "Ask the office to make you class teacher (or subject teacher) of a section.")
    }) { h ->
        Text("Attendance", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        if (h.attendanceMode == "period") Text("Your school takes attendance in each period; the day's register fills in from the periods. Period attendance is on the website for now.", style = MaterialTheme.typography.bodyMedium)
        h.registers.forEach { r -> RegisterCard(r) { onPick(r.sectionId) } }
    }
}

@Composable
private fun RegisterCard(r: Register, onClick: () -> Unit) {
    InfoCard(onClick = onClick) {
        Text(r.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(r.sheet?.let { s -> "Taken today: ${s.present + s.late} present, ${s.absent} absent" } ?: "${r.strength} students · not taken today", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun short(status: String) = when (status) { "present" -> "P"; "absent" -> "A"; "late" -> "L"; else -> "Lv" }

private fun label(status: String) = when (status) { "present" -> "Present"; "absent" -> "Absent"; "late" -> "Late"; else -> "Leave" }

/**
 * The register: one row per student with Present / Absent / Late / Leave.
 * Buttons wrap to a second line on small phones or large text, so nothing is
 * squeezed; the save bar stays at the bottom with live counts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegisterScreen(
    res: Resource<RegisterSheet>,
    marks: Map<Long, String>,
    reason: String,
    save: SaveState,
    notice: String?,
    showBack: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onMark: (Long, String) -> Unit,
    onRestPresent: () -> Unit,
    onReason: (String) -> Unit,
    onSave: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            ScreenFrame(res, onRefresh, header = {
                NoticeStrip(notice)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (showBack) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                    Column(Modifier.weight(1f)) {
                        Text(res.data?.section?.label ?: "Attendance", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        res.data?.let { Text(dayLabel(it.date, it.date) + " · " + store.taleemerp.core.util.Formats.dayShort(it.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }, empty = { it.students.isEmpty() }, emptyContent = {
                NothingHere(Icons.Outlined.EventAvailable, "No students", "There are no active students in this section.")
            }) { sheet ->
                when {
                    sheet.periodMode -> ErrorNote("This school takes attendance in each period. The day's register is filled in from the periods.")
                    !sheet.workingDay -> ErrorNote("Today is not a school working day (Settings → School day).")
                }
                sheet.sheet?.takeIf { it.locked }?.let {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        Text(if (sheet.canMark) "Submitted. You can still correct it with a reason." else "Submitted and locked. Ask the principal to correct it.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                val editable = sheet.canMark && !sheet.periodMode
                if (editable && sheet.students.any { it.id !in marks }) {
                    OutlinedButton(onClick = onRestPresent, modifier = Modifier.heightIn(min = 48.dp)) { Text("Mark the rest present") }
                }
                val statuses = if (sheet.allowLate) ATTENDANCE_STATUSES else ATTENDANCE_STATUSES - "late"
                InfoCard {
                    sheet.students.forEachIndexed { i, s ->
                        if (i > 0) HorizontalDivider()
                        StudentMarkRow(s, marks[s.id], statuses, editable) { onMark(s.id, it) }
                    }
                }
                if (sheet.needsReason && editable) {
                    OutlinedTextField(reason, onReason, label = { Text("Reason for the change") }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        res.data?.takeIf { it.canMark && !it.periodMode && it.students.isNotEmpty() }?.let { sheet ->
            SaveBar(sheet, marks, save, onSave)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentMarkRow(s: RosterStudent, status: String?, statuses: List<String>, editable: Boolean, onMark: (String) -> Unit) {
    val c = LocalTaleemColors.current
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(s.rollNo?.toString() ?: "—", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(min = 28.dp))
            Column(Modifier.weight(1f)) {
                Text(s.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                s.fatherName?.let { Text("s/o $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        // Equal-width buttons: all four in one row on normal phones, two per row on small phones / large text.
        store.taleemerp.core.designsystem.ResponsiveGrid(statuses.size, minItemWidth = 76.dp, maxPerRow = 4, spacing = 6.dp) { i, m ->
            val st = statuses[i]
            val color = when (st) { "present" -> c.success; "absent" -> MaterialTheme.colorScheme.error; "late" -> c.warning; else -> MaterialTheme.colorScheme.tertiary }
            val on = status == st
            Surface(
                onClick = { if (editable) onMark(st) },
                enabled = editable,
                shape = MaterialTheme.shapes.small,
                color = if (on) color else color.copy(alpha = 0.08f),
                contentColor = if (on) MaterialTheme.colorScheme.surface else color,
                border = if (on) null else androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.35f)),
                modifier = m.heightIn(min = 44.dp).semantics { contentDescription = "${s.name}: ${label(st)}"; role = Role.RadioButton; selected = on },
            ) {
                Box(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                    Text(label(st), style = MaterialTheme.typography.labelLarge, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SaveBar(sheet: RegisterSheet, marks: Map<Long, String>, save: SaveState, onSave: () -> Unit) {
    Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val counts = ATTENDANCE_STATUSES.associateWith { st -> marks.values.count { it == st } }
            val left = sheet.students.size - marks.size
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${counts["present"]} present", style = MaterialTheme.typography.labelLarge)
                Text("${counts["absent"]} absent", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                if (sheet.allowLate) Text("${counts["late"]} late", style = MaterialTheme.typography.labelLarge)
                Text("${counts["leave"]} leave", style = MaterialTheme.typography.labelLarge)
                if (left > 0) Text("$left left", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (save.saving) LinearProgressIndicator(Modifier.fillMaxWidth())
            Button(onClick = onSave, enabled = !save.saving, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(if (sheet.sheet == null) "Save attendance" else "Save changes")
            }
        }
    }
}
