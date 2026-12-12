package store.taleemerp.app.ui.teacher

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import store.taleemerp.app.ui.home.GreetingHeader
import store.taleemerp.app.ui.home.LocalUnreadNotifications
import store.taleemerp.app.ui.home.LocalUserRole
import store.taleemerp.core.designsystem.Hero
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.RowDivider
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.StatCard
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.Tk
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

enum class Slot { Done, Now, Next, Later }

/** " · PERIOD 3" for a numbered period, " · BREAK" for a named one. */
private fun periodTag(p: String?): String = when {
    p.isNullOrBlank() -> ""
    p.all { it.isDigit() } -> " · PERIOD $p"
    else -> " · ${p.uppercase()}"
}

/** Which of today's periods are done, running now, next or later, from their clock times. */
fun slotsFor(periods: List<TeacherPeriod>, now: Int): List<Slot> {
    var nextGiven = false
    return periods.map { p ->
        val a = Formats.minutesOf(p.starts)
        val b = Formats.minutesOf(p.ends)
        when {
            a != null && b != null && now in a until b -> Slot.Now
            b != null && now >= b -> Slot.Done
            a != null && now < a && !nextGiven -> { nextGiven = true; Slot.Next }
            else -> Slot.Later
        }
    }
}

/**
 * Teacher's day (design handoff 2d): greeting, a dark card for the period running
 * now (or next), today's classes with Done / Now / Next tags, registers and hand-ins.
 */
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
    nowMinutes: Int = Formats.minutesNow(),
) {
    val c = LocalTaleemColors.current
    ScreenFrame(res, onRefresh, header = {
        NoticeStrip(notice)
        GreetingHeader(
            caption = listOfNotNull(res.data?.date?.let { Formats.dayShort(it) }, LocalUserRole.current ?: "Teacher").joinToString(" · "),
            title = Formats.greeting() + (name?.let { ", ${it.substringBefore(' ')}" } ?: ""),
            avatarName = name,
            unread = LocalUnreadNotifications.current > 0,
            onBell = { onOpen("notifications") },
        )
    }) { h ->
        val slots = slotsFor(h.periods, nowMinutes)
        val nowIdx = slots.indexOf(Slot.Now)
        val nextIdx = slots.indexOf(Slot.Next)
        val focus = h.periods.getOrNull(if (nowIdx >= 0) nowIdx else nextIdx)
        val canTake = h.can.attendance && h.attendanceMode != "period" && h.workingDay
        val focusRegister = focus?.sectionId?.let { id -> h.registers.firstOrNull { it.sectionId == id } }

        Hero(Modifier.fillMaxWidth(), padding = PaddingValues(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (nowIdx >= 0) c.heroIcon else c.gold))
                Text(
                    when {
                        !h.workingDay -> "  NOT A SCHOOL DAY"
                        nowIdx >= 0 -> "  NOW" + periodTag(focus?.period)
                        focus != null -> "  NEXT UP" + periodTag(focus.period)
                        else -> "  TODAY"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = androidx.compose.ui.unit.TextUnit(0.04f, androidx.compose.ui.unit.TextUnitType.Em)),
                    color = Color(0xFFCBD5E1), modifier = Modifier.weight(1f),
                )
                focus?.let { Text(listOfNotNull(it.starts?.take(5), it.ends?.take(5)).joinToString(" – "), style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1)) }
            }
            if (focus != null) {
                Text(listOfNotNull(focus.className, focus.subject).joinToString(" — ").ifBlank { "Period" }, style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp), color = Color.White)
                val sub = listOfNotNull(focus.room?.takeIf { it.isNotBlank() }?.let { "Room $it" }, focusRegister?.strength?.takeIf { it > 0 }?.let { "$it students" }).joinToString(" · ")
                if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
            } else {
                Text(if (h.periods.isEmpty()) "No periods on your timetable today" else "No more periods today", style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp), color = Color.White)
                val taken = h.registers.count { it.sheet != null }
                if (h.registers.isNotEmpty()) Text("Registers: $taken of ${h.registers.size} taken", style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
            }
            val takeTarget = focusRegister?.takeIf { it.sheet == null } ?: h.registers.firstOrNull { it.sheet == null }
            if ((canTake && takeTarget != null) || h.can.homework) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                    if (canTake && takeTarget != null) {
                        Button(
                            onClick = { onRegister(takeTarget.sectionId) },
                            colors = ButtonDefaults.buttonColors(containerColor = c.cream, contentColor = Tk.Navy900),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                        ) { Icon(Icons.Outlined.EventAvailable, null, Modifier.size(17.dp)); Text("  Take attendance", style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                    }
                    if (h.can.homework) {
                        Button(
                            onClick = onNewHomework,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f), contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 44.dp).then(if (canTake && takeTarget != null) Modifier else Modifier.weight(1f)),
                        ) { Text("Homework", style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                    }
                }
            }
        }

        if (h.periods.isNotEmpty()) {
            SectionHeader("Today's classes", link = if (store.taleemerp.app.ui.home.canOpen("classes")) "Timetable" else null, onLink = { onOpen("classes") })
            TCard(padding = PaddingValues(0.dp), spacing = 0.dp) {
                h.periods.forEachIndexed { i, p ->
                    if (i > 0) RowDivider()
                    PeriodRow(p, slots[i])
                }
            }
        }

        if (h.can.attendance) {
            SectionHeader("Attendance today", link = if (h.registers.isNotEmpty() && store.taleemerp.app.ui.home.canOpen("attendance")) "All" else null, onLink = { onOpen("attendance") })
            when {
                h.attendanceMode == "period" -> Text("Your school takes attendance in each period. Open My classes to take it period by period.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                h.registers.isEmpty() -> Text("No classes are linked to you yet. Ask the office to make you class teacher or subject teacher.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> h.registers.forEach { r -> RegisterRow(r, h.workingDay) { onRegister(r.sectionId) } }
            }
        }

        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("To review", h.handInsWaiting.toString(), Modifier.weight(1f).fillMaxHeight(), caption = "homework hand-ins", onClick = if (store.taleemerp.app.ui.home.canOpen("homework")) ({ onOpen("homework") }) else null)
            StatCard(
                "Diary today", h.diaryToday.toString(), Modifier.weight(1f).fillMaxHeight(),
                valueColor = if (h.diaryToday == 0 && h.can.diary) c.warning else MaterialTheme.colorScheme.onSurface,
                caption = if (h.diaryToday == 0) "not written yet" else "entries sent",
                onClick = if (h.can.diary) onNewDiary else null,
            )
        }
    }
}

@Composable
private fun PeriodRow(p: TeacherPeriod, slot: Slot) {
    val c = LocalTaleemColors.current
    val accent = when (slot) {
        Slot.Now -> MaterialTheme.colorScheme.primary
        Slot.Next -> c.gold
        else -> c.border
    }
    Row(
        Modifier.fillMaxWidth().background(if (slot == Slot.Now) c.successBg.copy(alpha = 0.45f) else Color.Transparent).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(p.starts?.take(5) ?: p.period.orEmpty(), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(min = 44.dp))
        Box(Modifier.width(3.dp).height(30.dp).clip(RoundedCornerShape(2.dp)).background(accent))
        Column(Modifier.weight(1f)) {
            Text(p.className ?: p.period ?: "Period", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(p.subject, p.room?.takeIf { it.isNotBlank() }?.let { "Room $it" }).joinToString(" · "), style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        when (slot) {
            Slot.Done -> Pill(if (p.taken) "Taken" else "Done", PillTone.Muted)
            Slot.Now -> Pill("Now", PillTone.Good)
            Slot.Next -> Pill("Next", PillTone.Warn)
            Slot.Later -> {}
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
