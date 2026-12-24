package store.taleemerp.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.DotFigures
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.LargeTitlePage
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Mark
import store.taleemerp.core.designsystem.MarkKind
import store.taleemerp.core.designsystem.MarkTrack
import store.taleemerp.core.designsystem.PageWithBar
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SkeletonList
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.network.StaffAttendancePage
import store.taleemerp.core.network.StaffDay
import store.taleemerp.core.util.Formats

@Immutable
data class StaffDayState(
    val date: String? = null,
    val page: StaffAttendancePage? = null,
    val rows: Map<Long, StaffDay> = emptyMap(),
    val loading: Boolean = false,
    val busy: Boolean = false,
    val changed: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val key: String = newKey(),
) {
    val present: Int get() = rows.values.count { it.status in setOf("present", "late", "half_day") }
    companion object { fun newKey() = "staffday-" + java.util.UUID.randomUUID().toString().replace("-", "").take(24) }
}

/** Every mark the school knows for staff. Half day counts as here, so it has the colour of "late". */
private val STAFF_MARKS = listOf(
    Mark("present", "P", "Present", MarkKind.Good), Mark("absent", "A", "Absent", MarkKind.Bad), Mark("late", "L", "Late", MarkKind.Warn),
    Mark("half_day", "H", "Half\u00A0day", MarkKind.Warn), Mark("leave", "Lv", "Leave", MarkKind.Info),
)

/** Staff attendance for a day: everyone starts present, tap a letter to change. Check-in times stay on the website. */
@Composable
fun StaffAttendanceScreen(
    s: StaffDayState,
    onShift: (Long) -> Unit,
    onStatus: (Long, String) -> Unit,
    onAll: (String) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
) {
    val p = s.page
    val canMark = p?.canMark == true
    val saved = p?.marked == true && !s.changed
    PageWithBar(if (!canMark || p?.staff.isNullOrEmpty()) null else ({
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            PrimaryButton(if (saved) "Saved" else "Save attendance", onSave, loading = s.busy, enabled = !s.busy && !saved)
        }
    })) {
        LargeTitlePage("Staff attendance") {
            part("day") { Day(s, onShift) }
            when {
                p == null && s.loading -> part("loading", rises = false) { SkeletonList(summary = false, sidePadding = 0.dp) }
                p == null -> part("error") { EmptyState(TkIcons.People, "Couldn't open staff attendance", s.error ?: "Check the internet connection.", Modifier.padding(top = 16.dp), action = { PrimaryButton("Try again", onRetry, Modifier.padding(horizontal = 24.dp)) }) }
                p.staff.isEmpty() -> part("none") { EmptyState(TkIcons.People, "No staff yet", "Add staff on the website (People → Staff).", Modifier.padding(top = 16.dp)) }
                else -> {
                    part("counts") { Counts(s) }
                    if (canMark) part("all", gap = 4.dp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { onAll("present") }) { Text("All present") }
                            TextButton(onClick = { onAll("absent") }) { Text("All absent") }
                        }
                    }
                    cardRows(p.staff, "staff", { it.id }, gap = if (canMark) 4.dp else Dimens.Gap, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { st -> StaffDayRow(st, s.rows[st.id] ?: st, canMark) { onStatus(st.id, it) } }
                    part("help") {
                        Text("P present, A absent, L late, H half day, Lv leave. Check-in times can be added on the website.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = LocalTaleemColors.current.subtle)
                    }
                }
            }
        }
    }
}

@Composable
private fun Day(s: StaffDayState, onShift: (Long) -> Unit) = TCard(padding = PaddingValues(4.dp)) {
    val c = LocalTaleemColors.current
    val p = s.page
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onShift(-1) }) { Icon(TkIcons.Back, "Day before") }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(s.date?.let { if (it == p?.today) "Today" else Formats.dayShort(it) } ?: "", style = MaterialTheme.typography.titleMedium)
            if (p != null) {
                val saved = p.marked && !s.changed
                Text(
                    if (!p.workingDay) "Holiday or weekend" else (if (saved) "Saved, " else "") + "${s.present} of ${s.rows.size} present",
                    style = MaterialTheme.typography.bodySmall, color = if (p.workingDay && saved) c.success else c.subtle, textAlign = TextAlign.Center,
                )
            }
        }
        IconButton(onClick = { onShift(1) }, enabled = s.date != null && s.date != p?.today) { Icon(TkIcons.Forward, "Next day") }
    }
}

/** Present and absent always, the others when there are any. */
@Composable
private fun Counts(s: StaffDayState) = TCard(padding = PaddingValues(vertical = 14.dp, horizontal = 4.dp)) {
    val n = STAFF_MARKS.associate { m -> m.key to s.rows.values.count { it.status == m.key } }
    DotFigures(STAFF_MARKS.filter { it.key == "present" || it.key == "absent" || n.getValue(it.key) > 0 }.map { m ->
        Triple(when (m.kind) { MarkKind.Good -> PillTone.Good; MarkKind.Bad -> PillTone.Bad; MarkKind.Warn -> PillTone.Warn; MarkKind.Info -> PillTone.Info }, "${n[m.key]}", m.name)
    }, live = true)
}

@Composable
private fun StaffDayRow(st: StaffDay, row: StaffDay, canMark: Boolean, onStatus: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(st.name, 42.dp)
            Column(Modifier.weight(1f)) {
                Text(st.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(listOfNotNull(st.designation ?: if (st.isTeacher) "Teacher" else "Staff", row.checkIn?.let { "in $it" }, row.checkOut?.let { "out $it" }).joinToString(", "), style = MaterialTheme.typography.bodySmall, color = LocalTaleemColors.current.subtle)
            }
        }
        MarkTrack(STAFF_MARKS, row.status, st.name, onStatus, enabled = canMark, fill = true)
    }
}
