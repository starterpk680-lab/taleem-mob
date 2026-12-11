package store.taleemerp.app.ui.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.parent.Chip
import store.taleemerp.app.ui.parent.InfoCard
import store.taleemerp.app.ui.parent.ScreenFrame
import store.taleemerp.app.ui.parent.SectionTitle
import store.taleemerp.app.ui.parent.Tone
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.ResponsiveGrid
import store.taleemerp.core.network.Register
import store.taleemerp.core.network.TeacherHome
import store.taleemerp.core.network.TeacherPeriod
import store.taleemerp.core.util.Formats

/** Teacher's day: registers to take, hand-ins to check, today's periods and quick actions. */
@Composable
fun TeacherHomeScreen(
    res: Resource<TeacherHome>,
    name: String?,
    notice: String?,
    onRefresh: () -> Unit,
    onRegister: (Long) -> Unit,
    onOpen: (String) -> Unit,
    onNewDiary: () -> Unit,
    onNewHomework: () -> Unit,
) {
    ScreenFrame(res, onRefresh, header = {
        NoticeStrip(notice)
        Text(Formats.greeting() + (name?.let { ", ${it.substringBefore(' ')}" } ?: ""), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
    }) { h ->
        Text(Formats.dayShort(h.date) + if (!h.workingDay) " · Not a school day" else "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        // Quick actions: two per row, one per row on small phones / large text.
        val actions = buildList<Triple<String, androidx.compose.ui.graphics.vector.ImageVector, () -> Unit>> {
            if (h.can.diary) add(Triple("Write diary", Icons.Outlined.EditNote, onNewDiary))
            if (h.can.homework) add(Triple("Set homework", Icons.AutoMirrored.Outlined.Assignment, onNewHomework))
        }
        if (actions.isNotEmpty()) {
            ResponsiveGrid(actions.size, minItemWidth = 150.dp, maxPerRow = 2) { i, m ->
                val (label, icon, go) = actions[i]
                Button(onClick = go, modifier = m.heightIn(min = 52.dp)) { Icon(icon, null, Modifier.size(20.dp)); Text("  $label") }
            }
        }

        if (h.handInsWaiting > 0) {
            InfoCard(onClick = { onOpen("homework") }) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Inbox, null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text(if (h.handInsWaiting == 1) "1 hand-in to check" else "${h.handInsWaiting} hand-ins to check", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Homework parents sent from the app", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (h.can.attendance) {
            SectionTitle("Attendance today")
            when {
                h.attendanceMode == "period" -> Text("Your school takes attendance in each period. Use the website for period attendance for now.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                h.registers.isEmpty() -> Text("No classes are linked to you yet. Ask the office to make you class teacher or subject teacher.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> h.registers.forEach { r -> RegisterRow(r, h.workingDay) { onRegister(r.sectionId) } }
            }
        }

        if (h.periods.isNotEmpty()) {
            SectionTitle("Your periods today")
            InfoCard { h.periods.forEach { PeriodLine(it) } }
        }
    }
}

@Composable
private fun RegisterRow(r: Register, workingDay: Boolean, onClick: () -> Unit) {
    InfoCard(onClick = onClick) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.EventAvailable, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(r.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                val s = r.sheet
                Text(
                    if (s == null) "${r.strength} students" else "${s.present + s.late} present · ${s.absent} absent" + (if (s.leave > 0) " · ${s.leave} leave" else ""),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            when {
                r.sheet != null -> Chip(if (r.sheet!!.locked) "Submitted" else "Taken", Tone.Good)
                workingDay -> OutlinedButton(onClick = onClick, modifier = Modifier.heightIn(min = 40.dp)) { Text("Take") }
                else -> Chip("Holiday", Tone.Muted)
            }
        }
    }
}

@Composable
private fun PeriodLine(p: TeacherPeriod) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Text(listOfNotNull(p.starts, p.ends).joinToString("–").ifBlank { p.period.orEmpty() }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(min = 88.dp))
        Column(Modifier.weight(1f)) {
            Text(listOfNotNull(p.className, p.subject).joinToString(" · ").ifBlank { "Period" }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            p.room?.takeIf { it.isNotBlank() }?.let { Text("Room $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
