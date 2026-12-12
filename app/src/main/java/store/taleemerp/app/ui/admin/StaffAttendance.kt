package store.taleemerp.app.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RowDivider
import store.taleemerp.core.designsystem.ScreenHeader
import store.taleemerp.core.designsystem.StickyBar
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.network.StaffAttendancePage
import store.taleemerp.core.network.StaffDay
import store.taleemerp.core.util.Formats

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

private val SHORT = linkedMapOf("present" to "P", "absent" to "A", "late" to "L", "half_day" to "H", "leave" to "Lv")

/** Staff attendance for a day: everyone starts present, tap a letter to change. Check-in times stay on the website. */
@Composable
fun StaffAttendanceScreen(
    s: StaffDayState,
    onShift: (Long) -> Unit,
    onStatus: (Long, String) -> Unit,
    onAll: (String) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalTaleemColors.current
    val p = s.page
    val canMark = p?.canMark == true
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenHeader("Staff attendance", onBack = onBack, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        // Day picker
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onShift(-1) }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Day before") }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(s.date?.let { if (it == p?.today) "Today" else Formats.dayShort(it) } ?: "", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                if (p != null && !p.workingDay) Text("Holiday or weekend", style = MaterialTheme.typography.bodySmall, color = c.subtle)
                else if (p != null) Text(if (p.marked && !s.changed) "Saved · ${s.present} of ${s.rows.size} present" else "${s.present} of ${s.rows.size} present", style = MaterialTheme.typography.bodySmall, color = if (p.marked && !s.changed) c.success else c.subtle)
            }
            IconButton(onClick = { onShift(1) }, enabled = s.date != null && s.date != p?.today) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Next day") }
        }
        when {
            p == null && s.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            p == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                EmptyState(Icons.Outlined.Badge, "Couldn't open staff attendance", s.error ?: "Check the internet connection.", Modifier.padding(top = 40.dp), action = { PrimaryButton("Try again", onRetry, Modifier.padding(horizontal = 24.dp)) })
            }
            p.staff.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                EmptyState(Icons.Outlined.Badge, "No staff yet", "Add staff on the website (People → Staff).", Modifier.padding(top = 40.dp))
            }
            else -> Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (canMark) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onAll("present") }) { Text("All present") }
                        TextButton(onClick = { onAll("absent") }) { Text("All absent") }
                    }
                    TCard(padding = PaddingValues(0.dp), spacing = 0.dp) {
                        p.staff.forEachIndexed { i, st ->
                            if (i > 0) RowDivider(Modifier.padding(start = 16.dp))
                            val row = s.rows[st.id] ?: st
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(st.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(listOfNotNull(st.designation, row.checkIn?.let { "in $it" }, row.checkOut?.let { "out $it" }).joinToString(" · ").ifBlank { if (st.isTeacher) "Teacher" else "Staff" }, style = MaterialTheme.typography.bodySmall, color = c.subtle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SHORT.forEach { (key, short) ->
                                        val on = row.status == key
                                        val (bg, fg) = when {
                                            !on -> c.track to c.text2
                                            key == "present" -> c.success to Color.White
                                            key == "absent" -> c.danger to Color.White
                                            key == "leave" -> c.blue to Color.White
                                            else -> store.taleemerp.core.designsystem.Tk.Amber700 to Color.White
                                        }
                                        Box(
                                            Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp)).background(bg)
                                                .clickable(enabled = canMark) { onStatus(st.id, key) },
                                            contentAlignment = Alignment.Center,
                                        ) { Text(short, color = fg, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), textAlign = TextAlign.Center) }
                                    }
                                }
                            }
                        }
                    }
                    Text("P present · A absent · L late · H half day · Lv leave. Check-in times can be added on the website.", style = MaterialTheme.typography.bodySmall, color = c.subtle)
                    s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    s.message?.let { Text(it, color = c.success, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)) }
                    Spacer(Modifier.height(8.dp))
                }
                if (canMark) StickyBar {
                    PrimaryButton(if (p.marked && !s.changed) "Saved" else "Save attendance", onSave, Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 10.dp), loading = s.busy, enabled = !s.busy && (s.changed || !p.marked))
                }
            }
        }
    }
}
