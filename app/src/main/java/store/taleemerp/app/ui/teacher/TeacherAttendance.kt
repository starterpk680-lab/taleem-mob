package store.taleemerp.app.ui.teacher

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.admin.Avatar
import store.taleemerp.app.ui.parent.HeroFrame
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.DotFigures
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalGoBack
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Mark
import store.taleemerp.core.designsystem.MarkKind
import store.taleemerp.core.designsystem.MarkTrack
import store.taleemerp.core.designsystem.PageWithBar
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.Ring
import store.taleemerp.core.designsystem.RowDivider
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.SmallAction
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextInput
import store.taleemerp.core.designsystem.TextScaleAtMost
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.designsystem.markTrackWidth
import store.taleemerp.core.designsystem.titleScaled
import store.taleemerp.core.network.Register
import store.taleemerp.core.network.RegisterSheet
import store.taleemerp.core.network.RosterStudent
import store.taleemerp.core.network.TeacherHome
import store.taleemerp.core.util.Formats

/** Today's registers: how many are taken on a ring, then each class. [onStaff]: for people who may see the staff's attendance too. */
@Composable
fun RegisterPicker(res: Resource<TeacherHome>, onRefresh: () -> Unit, onStaff: (() -> Unit)? = null, onPick: (Long) -> Unit) = HeroFrame(
    "Attendance", res, onRefresh,
    hero = { h -> Taken(h) },
    empty = { it.registers.isEmpty() || !it.can.attendance },
    emptyContent = { NothingHere(TkIcons.Attendance, "No registers for you", "Ask the office to make you class teacher (or subject teacher) of a section.") },
) { h ->
    val periods = h.attendanceMode == "period"
    part("classes", gap = 0.dp) {
        SectionHeader("Classes")
        if (periods) Text("Your school takes attendance in each period; the day's register fills in from the periods. Period attendance is on the website for now.", style = MaterialTheme.typography.bodyMedium)
    }
    cardRows(h.registers, "register", { it.sectionId }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { r -> RegisterRow(r, !periods) { onPick(r.sectionId) } }
    if (onStaff != null) part("staff") {
        TCard(padding = RowsPadding, spacing = 0.dp) {
            ListRow("Staff attendance", text = "Teachers and other staff", picture = { IconTile(TkIcons.People) }, onClick = onStaff) { Icon(TkIcons.Forward, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun Taken(h: TeacherHome?) = Row(Modifier.fillMaxWidth().heightIn(min = 112.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
    val all = h?.registers?.size ?: 0
    val taken = h?.registers?.count { it.sheet != null } ?: 0
    if (h != null && all == 0) return@Row
    Ring(if (all == 0) 0f else taken.toFloat() / all) {
        if (h != null) TextScaleAtMost(1.3f) { Text("${taken * 100 / all}%", style = MaterialTheme.typography.headlineSmall, color = Color.White) }
    }
    if (h != null) Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val left = all - taken
        Text(if (left == 0) "All $all taken" else "$taken of $all taken", style = MaterialTheme.typography.headlineSmall, color = Color.White)
        Text(
            when {
                !h.workingDay -> "Today is not a school day"
                left == 0 -> "Every class is done for today"
                left == 1 -> "One class is left today"
                else -> "$left classes are left today"
            },
            style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted,
        )
    }
}

@Composable
private fun RegisterRow(r: Register, canTake: Boolean, onOpen: () -> Unit) {
    val s = r.sheet
    ListRow(
        r.label, onClick = onOpen,
        text = if (s == null) "${r.strength} students, not taken yet" else "${s.present + s.late} of ${s.present + s.late + s.absent + s.leave} present",
        picture = { IconTile(TkIcons.Attendance, accent = if (s == null) Accent.Gold else Accent.Green) },
    ) { if (s != null) Pill("Done", PillTone.Good) else if (canTake) SmallAction("Take", onOpen) }
}

/* ------------------------------------------------------------ One register */

private val MARKS = listOf(
    Mark("present", "P", "Present", MarkKind.Good), Mark("absent", "A", "Absent", MarkKind.Bad),
    Mark("late", "L", "Late", MarkKind.Warn), Mark("leave", "Lv", "Leave", MarkKind.Info),
)
private val WITHOUT_LATE = MARKS.filterNot { it.key == "late" }

/** How a student's row is built: decided once for the whole list, by the room there is for a name beside what stands at the [end]. */
internal enum class RowShape { Picture, NoPicture, Stacked }

internal fun shapeFor(room: Dp, end: Dp, textScale: Float): RowShape {
    val name = room - end - 10.dp
    return when {
        name - 54.dp >= 90.dp * textScale -> RowShape.Picture
        name >= 96.dp * textScale -> RowShape.NoPicture // the name matters more than the picture
        else -> RowShape.Stacked
    }
}

/**
 * The register: live counts, "Mark all present", and every student with a track of P / A / L / Lv.
 * The save button stays at the end. On small phones or with large text the track goes under the name.
 */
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
    /** The class, while its register has not come yet. */
    label: String? = null,
) = CompositionLocalProvider(LocalGoBack provides if (showBack) onBack else LocalGoBack.current) { // the only register: back to where it was opened from
    val data = res.data
    val canSave = data != null && data.canMark && !data.periodMode && data.students.isNotEmpty()
    PageWithBar(if (!canSave) null else ({
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            PrimaryButton(if (data?.sheet == null) "Save attendance" else "Save changes", onClick = onSave, loading = save.saving)
        }
    })) {
        BoxWithConstraints {
            val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
            val room = minOf(maxWidth - Dimens.Side * 2, 728.dp) - 28.dp
            TitleFrame(
                data?.section?.label ?: label ?: "Attendance", res, onRefresh, subtitle = data?.let { Formats.dayShort(it.date) },
                header = if (notice != null) ({ NoticeStrip(notice) }) else null,
                empty = { it.students.isEmpty() },
                emptyContent = { NothingHere(TkIcons.Attendance, "No students", "There are no active students in this section.") },
            ) { sheet ->
                val editable = sheet.canMark && !sheet.periodMode
                val choices = if (sheet.allowLate) MARKS else WITHOUT_LATE
                val shape = shapeFor(room, markTrackWidth(choices.size), scale)
                // Two students with the same name are told apart by their father's.
                val twice = sheet.students.groupingBy { it.name.trim().lowercase() }.eachCount().filterValues { it > 1 }.keys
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
                part("counts") {
                    // Always one row, whatever the text size: the list below needs the room.
                    TCard(padding = PaddingValues(vertical = if (scale > 1.3f) 8.dp else 14.dp, horizontal = 4.dp)) {
                        DotFigures(choices.map { m -> Triple(m.kind.tone(), "${marks.values.count { it == m.key }}", m.name) }, live = true)
                    }
                }
                val left = sheet.students.count { it.id !in marks }
                part("left", gap = 6.dp) { FlowRow(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(if (left > 0) "$left of ${sheet.students.size} unmarked" else "All ${sheet.students.size} marked", Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodySmall.titleScaled(1.3f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (editable && left > 0) Text(
                        "Mark all present", Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onRestPresent).padding(horizontal = 6.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.labelMedium.titleScaled(1.3f), color = LocalTaleemColors.current.link,
                    )
                } }
                cardRows(sheet.students, "student", { it.id }, gap = 6.dp, padding = RowsPadding, between = 0.dp, divider = { if (shape == RowShape.NoPicture) RowDivider(Modifier.padding(start = 16.dp)) else ListDivider() }) { s ->
                    StudentMarkRow(s, marks[s.id], choices, editable, shape, withFather = shape == RowShape.Stacked || s.name.trim().lowercase() in twice) { onMark(s.id, it) }
                }
                if (sheet.needsReason && editable) part("reason") { TextInput(reason, onReason, "Reason for the change") }
            }
        }
    }
}

internal fun MarkKind.tone() = when (this) { MarkKind.Good -> PillTone.Good; MarkKind.Bad -> PillTone.Bad; MarkKind.Warn -> PillTone.Warn; MarkKind.Info -> PillTone.Info }

@Composable
private fun StudentMarkRow(s: RosterStudent, status: String?, choices: List<Mark>, editable: Boolean, shape: RowShape, withFather: Boolean, onMark: (String) -> Unit) {
    val under = remember(s, withFather) { listOfNotNull(s.rollNo?.let { "Roll $it" }, s.fatherName?.takeIf { withFather || s.rollNo == null }?.let { "s/o $it" }).joinToString(", ") }
    val who: @Composable (Modifier) -> Unit = { m ->
        Row(m, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (shape != RowShape.NoPicture) Avatar(s.photo, s.name, 42.dp)
            Column(Modifier.weight(1f)) {
                Text(s.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (under.isNotEmpty()) Text(under, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (shape == RowShape.Stacked) Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        who(Modifier.fillMaxWidth())
        MarkTrack(choices, status, s.name, onMark, enabled = editable, fill = true)
    } else Row(Modifier.fillMaxWidth().heightIn(min = Dimens.Row).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        who(Modifier.weight(1f))
        MarkTrack(choices, status, s.name, onMark, enabled = editable)
    }
}
