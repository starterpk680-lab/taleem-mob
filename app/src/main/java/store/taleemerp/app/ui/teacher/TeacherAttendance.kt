package store.taleemerp.app.ui.teacher

import store.taleemerp.core.designsystem.LocalGoBack
import store.taleemerp.core.designsystem.AbovePageBottom
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.parent.InfoCard
import store.taleemerp.app.ui.parent.LazyScreenFrame
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.ScreenFrame
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.parts
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.LargeTitle
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.MarkKind
import store.taleemerp.core.designsystem.MarkToggle
import store.taleemerp.core.designsystem.Motion
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.ScreenHeader
import store.taleemerp.core.designsystem.StickyBar
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.designsystem.titleScaled
import store.taleemerp.core.network.Register
import store.taleemerp.core.network.RegisterSheet
import store.taleemerp.core.network.RosterStudent
import store.taleemerp.core.designsystem.wholeWords

/** Which register to take (when the teacher has more than one). */
@Composable
fun RegisterPicker(res: Resource<store.taleemerp.core.network.TeacherHome>, onRefresh: () -> Unit, onPick: (Long) -> Unit) {
    ScreenFrame(res, onRefresh, header = { LargeTitle("Attendance") }, empty = { it.registers.isEmpty() || !it.can.attendance }, emptyContent = {
        NothingHere(TkIcons.Attendance, "No registers for you", "Ask the office to make you class teacher (or subject teacher) of a section.")
    }) { h ->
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
 * The register (design handoff 1b): live Present / Absent / Late counts, "Mark all
 * present", one card per student with P / A / L (and Lv for leave) toggles, and a
 * sticky save bar. On small phones or large text the toggles move under the name.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RegisterScreen(
    res: Resource<RegisterSheet>,
    marks: Map<Long, String>,
    reason: String,
    save: SaveState,
    notice: Told?,
    showBack: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onMark: (Long, String) -> Unit,
    onRestPresent: () -> Unit,
    onReason: (String) -> Unit,
    onSave: () -> Unit,
) {
    val c = LocalTaleemColors.current
    AbovePageBottom {
        Column(Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.weight(1f)) {
                // Measured once for the whole list (it used to be measured again inside every row):
                // toggles take ~44dp each; when a row is too narrow for them they go under the name.
                val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
                val rowWidth = minOf(maxWidth - 32.dp, 728.dp) - 24.dp
                LazyScreenFrame(res, onRefresh, header = {
                    NoticeStrip(notice)
                    ScreenHeader(
                        title = "Take attendance",
                        subtitle = res.data?.let { listOfNotNull(it.section?.label, store.taleemerp.core.util.Formats.dayShort(it.date)).joinToString(" · ") },
                        onBack = if (showBack) onBack else LocalGoBack.current, // the only register: back to where it was opened from
                    )
                }, empty = { it.students.isEmpty() }, emptyContent = {
                    NothingHere(TkIcons.Attendance, "No students", "There are no active students in this section.")
                }) { sheet ->
                    val editable = sheet.canMark && !sheet.periodMode
                    val statuses = if (sheet.allowLate) ATTENDANCE_STATUSES else WITHOUT_LATE
                    val stacked = rowWidth < (165.dp * scale + 50.dp * statuses.size)
                    part("status") {
                        when {
                            sheet.periodMode -> ErrorNote("This school takes attendance in each period. The day's register is filled in from the periods.")
                            !sheet.workingDay -> ErrorNote("Today is not a school working day (Settings → School day).")
                        }
                        sheet.sheet?.takeIf { it.locked }?.let {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(TkIcons.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                Text(if (sheet.canMark) "Submitted. You can still correct it with a reason." else "Submitted and locked. Ask the principal to correct it.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    // Live counts.
                    part("counts") {
                        val counts = ATTENDANCE_STATUSES.associateWith { st -> marks.values.count { it == st } }
                        TCard(padding = PaddingValues(vertical = if (scale > 1.3f) 8.dp else 12.dp, horizontal = 8.dp)) {
                            val shown = buildList {
                                add(Triple("Present", counts["present"] ?: 0, c.success))
                                add(Triple("Absent", counts["absent"] ?: 0, c.danger))
                                if (sheet.allowLate) add(Triple("Late", counts["late"] ?: 0, c.warning))
                                if ((counts["leave"] ?: 0) > 0) add(Triple("Leave", counts["leave"] ?: 0, c.blue))
                            }
                            // Always one row, whatever the text size: the list below needs the room.
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                shown.forEach { (l, n, col) -> LiveCount(n, l, col, Modifier.weight(1f)) }
                            }
                        }
                    }
                    val left = sheet.students.count { it.id !in marks }
                    part("left") { FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically) {
                        Text(if (left > 0) "$left of ${sheet.students.size} unmarked" else "All ${sheet.students.size} marked", style = MaterialTheme.typography.bodySmall.titleScaled(1.3f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (editable && left > 0) {
                            Text(
                                "Mark all present",
                                style = MaterialTheme.typography.labelMedium.titleScaled(1.3f),
                                color = c.link,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onRestPresent).padding(horizontal = 6.dp, vertical = 10.dp),
                            )
                        }
                    } }
                    parts(sheet.students, "student", { it.id }) { s -> StudentMarkRow(s, marks[s.id], statuses, editable, stacked) { onMark(s.id, it) } }
                    if (sheet.needsReason && editable) part("reason") {
                        OutlinedTextField(reason, onReason, label = { Text("Reason for the change") }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
            res.data?.takeIf { it.canMark && !it.periodMode && it.students.isNotEmpty() }?.let { sheet ->
                StickyBar {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                        PrimaryButton(if (sheet.sheet == null) "Save attendance" else "Save changes", onClick = onSave, loading = save.saving)
                    }
                }
            }
        }
    }
}

/** A count that rolls up or down when it changes. */
@Composable
private fun LiveCount(n: Int, label: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(n, transitionSpec = {
            val up = targetState > initialState
            (slideInVertically(Motion.quick()) { h -> if (up) h else -h } + fadeIn(Motion.quick()))
                .togetherWith(slideOutVertically(Motion.quick()) { h -> if (up) -h else h } + fadeOut(Motion.quick())).using(null)
        }, label = "count") { v ->
            Text(v.toString(), style = MaterialTheme.typography.headlineSmall.titleScaled(1.3f), color = color)
        }
        Text(label, style = MaterialTheme.typography.bodySmall.titleScaled(1.5f), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.wholeWords())
    }
}

private val WITHOUT_LATE = ATTENDANCE_STATUSES - "late"

private fun letter(status: String) = when (status) { "present" -> "P"; "absent" -> "A"; "late" -> "L"; else -> "Lv" }

private fun kind(status: String) = when (status) { "present" -> MarkKind.Good; "absent" -> MarkKind.Bad; "late" -> MarkKind.Warn; else -> MarkKind.Info }

@Composable
private fun StudentMarkRow(s: RosterStudent, status: String?, statuses: List<String>, editable: Boolean, stacked: Boolean, onMark: (String) -> Unit) {
    TCard(padding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
        Box(Modifier.fillMaxWidth()) {
            val toggles: @Composable () -> Unit = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    statuses.forEach { st ->
                        MarkToggle(letter(st), status == st, kind(st), { if (editable) onMark(st) }, "${s.name}: ${label(st)}")
                    }
                }
            }
            val who: @Composable (Modifier) -> Unit = { m ->
                Row(m, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Avatar(s.name, 38.dp)
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(s.rollNo?.let { "Roll ${it.toString().padStart(2, '0')}" }, s.fatherName?.let { "s/o $it" }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (stacked) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { who(Modifier.fillMaxWidth()); toggles() }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { who(Modifier.weight(1f)); toggles() }
            }
        }
    }
}
