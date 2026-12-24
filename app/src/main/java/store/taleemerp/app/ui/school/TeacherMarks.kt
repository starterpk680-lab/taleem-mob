package store.taleemerp.app.ui.school

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.teacher.NoticeStrip
import store.taleemerp.app.ui.teacher.RollNo
import store.taleemerp.app.ui.teacher.RowShape
import store.taleemerp.app.ui.teacher.shapeFor
import store.taleemerp.app.ui.teacher.tone
import store.taleemerp.core.data.MarkEntry
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.DotFigures
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Mark
import store.taleemerp.core.designsystem.MarkKind
import store.taleemerp.core.designsystem.MarkTrack
import store.taleemerp.core.designsystem.OpenedPart
import store.taleemerp.core.designsystem.PageWithBar
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.Ring
import store.taleemerp.core.designsystem.RowDivider
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextScaleAtMost
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.designsystem.rememberHaptics
import store.taleemerp.core.designsystem.titleScaled
import store.taleemerp.core.network.MarksSheet
import store.taleemerp.core.network.MarksStudent
import store.taleemerp.core.network.PeriodSheet
import store.taleemerp.core.network.TeacherExam
import store.taleemerp.core.network.TeacherExams
import store.taleemerp.core.network.TeacherPaper
import store.taleemerp.core.util.Formats

/* ------------------------------------------------------------ Exams and papers */

/**
 * The papers of the subjects this teacher teaches: a ring with how many are done for each exam that
 * is open, and below them the exams whose results are out (their marks can be looked at, not changed).
 */
@Composable
fun TeacherMarksScreen(res: Resource<TeacherExams>, notice: Told?, onRefresh: () -> Unit, onOpen: (Long, Long) -> Unit) {
    TitleFrame(
        "Marks", res, onRefresh, header = if (notice != null) ({ NoticeStrip(notice) }) else null,
        empty = { d -> d.exams.all { it.papers.isEmpty() } },
        emptyContent = { NothingHere(TkIcons.Star, "No papers to mark", "Exam papers of the subjects you teach appear here.") },
    ) { d ->
        val (finished, open) = d.exams.filter { it.papers.isNotEmpty() }.partition { it.published }
        open.forEach { e ->
            part("exam:${e.id}", contentType = "exam") { ExamCard(e, onOpen) }
            cardRows(e.papers, "paper:${e.id}", { it.id }, contentType = "paper", padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { p -> PaperRow(p) { onOpen(e.id, p.id) } }
        }
        if (finished.isNotEmpty()) part("finished") { SectionHeader("Finished") }
        cardRows(finished, "done", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { e -> FinishedExam(e, onOpen) }
    }
}

private val TeacherPaper.done: Boolean get() = students > 0 && entered >= students

@Composable
private fun ExamCard(e: TeacherExam, onOpen: (Long, Long) -> Unit) = TCard(spacing = 14.dp) {
    val c = LocalTaleemColors.current
    val done = e.papers.count { it.done }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Ring(done.toFloat() / e.papers.size, size = 72.dp, color = c.button, track = c.track, thick = 9.dp) {
            TextScaleAtMost(1.2f) { Text("$done/${e.papers.size}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface) }
        }
        Column(Modifier.weight(1f)) {
            Text(e.name, style = MaterialTheme.typography.titleLarge)
            Text(
                if (done == e.papers.size) "All marks are in" else if (e.papers.size == 1) "Marks are not complete yet" else "Marks are in for $done of ${e.papers.size} papers",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (e.from != null) Text(range(e.from, e.to), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    // Straight to the first paper that still needs marks.
    e.papers.firstOrNull { !it.done }?.let { p -> PrimaryButton("Enter marks", { onOpen(e.id, p.id) }) }
}

@Composable
private fun PaperRow(p: TeacherPaper, onOpen: () -> Unit) = ListRow(
    listOfNotNull(p.subject, p.className).joinToString(", ").ifBlank { "Paper" }, onClick = onOpen,
    text = listOfNotNull(p.date?.let { Formats.date(it) }, "out of ${Formats.number(p.totalMarks)}").joinToString(", "),
    picture = { if (p.done) IconTile(TkIcons.Tick) else IconTile(TkIcons.Pen, accent = Accent.Gold) },
) { Pill("${p.entered} of ${p.students}", if (p.done) PillTone.Good else if (p.entered > 0) PillTone.Warn else PillTone.Muted) }

@Composable
private fun FinishedExam(e: TeacherExam, onOpen: (Long, Long) -> Unit) {
    var open by rememberSaveable(e.id) { mutableStateOf(false) }
    Column {
        ListRow(e.name, text = "Results are out", picture = { IconTile(TkIcons.Star, accent = Accent.Gold) }, onClick = { open = !open }) { Pill("Sent", PillTone.Good) }
        OpenedPart(open, gap = 0.dp) { e.papers.forEach { p -> ListDivider(); PaperRow(p) { onOpen(e.id, p.id) } } }
    }
}

/* ------------------------------------------------------------ Entering marks */

/** The marks as they stand: what the school has, with what was typed since. */
private fun standing(students: List<MarksStudent>, edits: Map<Long, MarkEntry>): List<Double> = students.mapNotNull { s ->
    val e = edits[s.id]
    if (e != null) e.marks.takeUnless { e.absent } else s.marks.takeUnless { s.isAbsent }
}

/**
 * One paper: every student with − and + and a field to type in. The keyboard's Next goes to the next
 * student. The average is that of the marks on the screen.
 */
@Composable
fun MarksEntryScreen(res: Resource<MarksSheet>, ui: MarksUi, notice: Told?, onRefresh: () -> Unit, onMark: (Long, String) -> Unit, onAbsent: (Long, Boolean) -> Unit, onSave: () -> Unit) {
    val d = res.data
    val locked = d?.exam?.published == true
    PageWithBar(if (d == null || locked || d.students.isEmpty()) null else ({
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ui.save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            val n = ui.edits.size
            PrimaryButton(if (n == 0) "No changes" else "Save $n ${if (n == 1) "mark" else "marks"}", onSave, loading = ui.save.busy, enabled = n > 0)
        }
    })) {
      BoxWithConstraints {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val shape = shapeFor(minOf(maxWidth - Dimens.Side * 2, 728.dp) - 28.dp, if (locked) 80.dp else StepperWidth, scale)
        TitleFrame(
            d?.let { listOfNotNull(it.paper.subject, it.paper.className).joinToString(", ") }?.ifBlank { null } ?: "Marks", res, onRefresh, subtitle = d?.exam?.name,
            header = if (notice != null) ({ NoticeStrip(notice) }) else null,
            empty = { it.students.isEmpty() },
            emptyContent = { NothingHere(TkIcons.Students, "No students", "There are no active students in this class.") },
        ) { sheet ->
            val total = sheet.paper.totalMarks
            // Roll numbers start again in every section, so each section is a list of its own.
            val sections = sheet.students.groupBy { it.section }.toList()
            val end = sections.last().second.last()
            part("about") {
                TCard(spacing = 4.dp) {
                    val marks = standing(sheet.students, ui.edits)
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                        Text("Class average", Modifier.padding(end = 12.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (marks.isEmpty()) "–" else "${oneDecimal(marks.average())} of ${Formats.number(total)}", style = MaterialTheme.typography.headlineSmall)
                    }
                    Text(
                        listOfNotNull("${marks.size} of ${sheet.students.size} entered", sheet.paper.passMarks?.let { "pass is ${Formats.number(it)}" }).joinToString(", "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (locked) ErrorNote("The results are out, so the marks are locked. Ask the office to unpublish them to change one.")
            }
            // The paper is part of the key, so what was typed for one paper never shows up in another.
            sections.forEach { (section, students) ->
                if (sections.size > 1) part("section:$section", contentType = "section") { SectionHeader(section?.let { "Section $it" } ?: "Without a section") }
                cardRows(students, "mark:${ui.paper}:$section", { it.id }, contentType = "mark", padding = RowsPadding, between = 0.dp, divider = { if (shape == RowShape.NoPicture) RowDivider(Modifier.padding(start = 16.dp)) else ListDivider() }) { s ->
                    MarkRow(s, ui.edits[s.id], locked, total, ui.save.busy, shape, last = s === end, { onMark(s.id, it) }) { onAbsent(s.id, it) }
                }
            }
            part("out-of") { Text("Out of ${Formats.number(total)}." + if (locked) "" else " Leave a mark empty if it is not checked yet.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center) }
        }
      }
    }
}

private fun oneDecimal(d: Double) = Formats.number(Math.round(d * 10) / 10.0)

@Composable
private fun MarkRow(s: MarksStudent, e: MarkEntry?, locked: Boolean, total: Double, saving: Boolean, shape: RowShape, last: Boolean, onMark: (String) -> Unit, onAbsent: (Boolean) -> Unit) {
    val absent = e?.absent ?: s.isAbsent
    // Saved with the row, so a typed mark is still there after scrolling away and back. A saved copy
    // is shown first: when the school then sends another mark, that one is shown.
    var text by rememberSaveable(s.marks) { mutableStateOf((if (e != null) e.marks else s.marks)?.let { Formats.number(it) }.orEmpty()) }
    val toggle: @Composable () -> Unit = { AbsentToggle(s.name, absent, !saving) { onAbsent(it); if (it) text = "" } }
    val mark: @Composable () -> Unit = {
        if (locked) Text(if (absent) "Absent" else text.ifBlank { "–" }, style = MaterialTheme.typography.titleLarge, color = if (absent) LocalTaleemColors.current.danger else MaterialTheme.colorScheme.onSurface)
        else MarkStepper(s.name, if (absent) "" else text, if (absent) "A" else "–", !absent && !saving, total, last) { v -> text = v; onMark(v) }
    }
    val who: @Composable (Modifier, Boolean) -> Unit = { m, withToggle ->
        Row(m, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // A little smaller than in other lists: the names need the room.
            if (shape != RowShape.NoPicture) RollNo(s.rollNo, 36.dp)
            Column(Modifier.weight(1f)) {
                Text(s.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (shape == RowShape.NoPicture && s.rollNo != null) Text("Roll ${s.rollNo}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (withToggle && !locked) toggle()
            }
        }
    }
    if (shape == RowShape.Stacked) Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        who(Modifier.fillMaxWidth(), false)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) { if (!locked) toggle(); mark() }
    } else Row(Modifier.fillMaxWidth().heightIn(min = Dimens.Row).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = if (locked) 8.dp else 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        who(Modifier.weight(1f), true)
        mark()
    }
}

/** A small tick under the name. 44 dp to touch. */
@Composable
private fun AbsentToggle(who: String, on: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalTaleemColors.current
    val haptics = rememberHaptics()
    Row(
        Modifier.heightIn(min = Dimens.Touch).toggleable(on, enabled = enabled, role = Role.Checkbox) { haptics.tick(); onChange(it) }.semantics { contentDescription = "$who is absent" }.padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(if (on) Tk.MarkRed else Color.Transparent).then(if (on) Modifier else Modifier.border(1.5.dp, c.dash, RoundedCornerShape(6.dp))),
            contentAlignment = Alignment.Center,
        ) { if (on) Icon(TkIcons.Tick, null, Modifier.size(14.dp), tint = Color.White) }
        Text("Absent", style = MaterialTheme.typography.bodySmall, color = if (on) c.danger else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val StepperWidth = Dimens.Touch * 2 + 56.dp

@Composable
private fun MarkStepper(who: String, value: String, nothing: String, enabled: Boolean, total: Double, last: Boolean, onChange: (String) -> Unit) {
    val now = value.toDoubleOrNull()
    val c = LocalTaleemColors.current
    val over = now != null && now > total
    val haptics = rememberHaptics()
    fun step(by: Int) { haptics.tick(); onChange(Formats.number(((now ?: 0.0) + by).coerceIn(0.0, total))) }
    val style = MaterialTheme.typography.titleLarge.titleScaled(1.4f).copy(textAlign = TextAlign.Center, color = if (over) c.danger else if (enabled) MaterialTheme.colorScheme.onSurface else c.subtle)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Step("−", "$who: one mark less", enabled && now != null && now > 0, c.tile, MaterialTheme.colorScheme.onSurfaceVariant) { step(-1) }
        BasicTextField(
            value, { v -> onChange(v.take(6)) }, enabled = enabled, singleLine = true, textStyle = style, cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = if (last) ImeAction.Done else ImeAction.Next),
            modifier = Modifier.width(StepperWidth - Dimens.Touch * 2).semantics { contentDescription = "Marks for $who" },
            decorationBox = { field ->
                Box(Modifier.heightIn(min = Dimens.Touch), contentAlignment = Alignment.Center) {
                    if (value.isEmpty()) Text(nothing, style = style, color = c.subtle)
                    field()
                }
            },
        )
        Step("+", "$who: one mark more", enabled && (now ?: 0.0) < total, c.soft, c.link) { step(1) }
    }
}

/** 36 dp to see, 44 dp to touch. */
@Composable
private fun Step(sign: String, says: String, enabled: Boolean, color: Color, ink: Color, onClick: () -> Unit) = Box(
    Modifier.size(Dimens.Touch).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = says },
    contentAlignment = Alignment.Center,
) {
    Box(Modifier.size(36.dp).clip(CircleShape).background(color.copy(alpha = color.alpha * if (enabled) 1f else 0.5f)), contentAlignment = Alignment.Center) {
        TextScaleAtMost(1f) { Text(sign, Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.titleLarge, color = ink.copy(alpha = if (enabled) 1f else 0.4f)) }
    }
}

/* ------------------------------------------------------------ Attendance of one lesson */

private val STATUSES = listOf(Mark("present", "Present", "Present", MarkKind.Good), Mark("absent", "Absent", "Absent", MarkKind.Bad), Mark("late", "Late", "Late", MarkKind.Warn), Mark("leave", "Leave", "Leave", MarkKind.Info))
private val WITHOUT_LATE = STATUSES.filterNot { it.key == "late" }

/** The register of one lesson, for schools that take attendance in every lesson. */
@Composable
fun PeriodRegisterScreen(res: Resource<PeriodSheet>, ui: PeriodUi, onRefresh: () -> Unit, onMark: (Long, String) -> Unit, onRest: () -> Unit, onSave: () -> Unit) {
    val d = res.data
    PageWithBar(if (d == null || !d.canMark || d.students.isEmpty()) null else ({
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ui.save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            PrimaryButton(if (d.sheet == null) "Save attendance" else "Save changes", onSave, loading = ui.save.busy)
        }
    })) {
        TitleFrame(
            d?.section?.label ?: "Attendance", res, onRefresh, subtitle = d?.period?.let { listOfNotNull(it.name, it.time, it.subject).joinToString(", ") },
            empty = { it.students.isEmpty() },
            emptyContent = { NothingHere(TkIcons.Attendance, "No students", "There are no active students in this section.") },
        ) { sheet ->
            val statuses = if (sheet.allowLate) STATUSES else WITHOUT_LATE
            part("counts") {
                if (!sheet.canMark) ErrorNote("Only the teacher of this lesson can take its attendance.")
                TCard(padding = PaddingValues(vertical = 14.dp, horizontal = 4.dp)) {
                    DotFigures(statuses.map { m -> Triple(m.kind.tone(), "${ui.marks.values.count { it == m.key }}", m.name) }, live = true)
                }
            }
            val left = sheet.students.count { it.id !in ui.marks }
            part("left", gap = 6.dp) {
                FlowRow(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (left > 0) "$left of ${sheet.students.size} unmarked" else sheet.sheet?.by?.let { "Taken by $it" } ?: "All ${sheet.students.size} marked",
                        Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (sheet.canMark && left > 0) Text(
                        if (left == sheet.students.size) "Mark all present" else "Everyone else present", Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onRest).padding(horizontal = 6.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.labelMedium, color = LocalTaleemColors.current.link,
                    )
                }
            }
            cardRows(sheet.students, "student", { it.id }, gap = 6.dp, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { s ->
                Column {
                    ListRow(s.name, picture = { RollNo(s.rollNo) }) { s.daily?.let { Pill("Day: $it", if (it == "absent") PillTone.Bad else PillTone.Muted) } }
                    MarkTrack(statuses, ui.marks[s.id], s.name, { onMark(s.id, it) }, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), enabled = sheet.canMark && !ui.save.busy, fill = true)
                }
            }
        }
    }
}
