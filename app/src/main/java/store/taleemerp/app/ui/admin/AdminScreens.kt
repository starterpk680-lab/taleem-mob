package store.taleemerp.app.ui.admin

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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import store.taleemerp.app.ui.parent.Attachments
import store.taleemerp.app.ui.parent.Chip
import store.taleemerp.app.ui.parent.InfoCard
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.ScreenFrame
import store.taleemerp.app.ui.parent.SectionTitle
import store.taleemerp.app.ui.parent.Tone
import store.taleemerp.app.ui.teacher.NoticeStrip
import store.taleemerp.app.ui.teacher.Picker
import store.taleemerp.app.ui.teacher.dayLabel
import store.taleemerp.core.data.NoticeDraft
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.ResponsiveGrid
import store.taleemerp.core.network.AdminDashboard
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.ClassOption
import store.taleemerp.core.network.FeesBoard
import store.taleemerp.core.network.NoticesBoard
import store.taleemerp.core.network.StaffRow
import store.taleemerp.core.network.StudentProfile
import store.taleemerp.core.network.StudentRow
import store.taleemerp.core.util.Formats

/* ------------------------------------------------------------ Dashboard */

@Composable
fun AdminHomeScreen(res: Resource<AdminDashboard>, name: String?, notice: String?, onRefresh: () -> Unit, onOpen: (String) -> Unit) {
    ScreenFrame(res, onRefresh, header = {
        NoticeStrip(notice)
        Text(Formats.greeting() + (name?.let { ", ${it.substringBefore(' ')}" } ?: ""), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
    }) { d ->
        Text(listOfNotNull(Formats.dayShort(d.date), d.session?.name?.let { "Session $it" }, d.branch?.name).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

        // Key numbers: as many per row as fit (one per row with large text).
        val tiles = buildList<Triple<String, String, String>> {
            d.stats.students?.let { add(Triple("Students", it.toString(), "students")) }
            d.attendance?.let { a -> add(Triple("Present today", a.percent?.let { Formats.percent(it) } ?: "—", "attendance")) }
            d.fees?.let { f -> add(Triple("Collected today", Formats.money(f.today), "fees")) }
            d.fees?.let { f -> add(Triple("Fees owed", Formats.money(f.outstanding), "fees")) }
            d.stats.staff?.let { add(Triple("Staff", it.toString(), "staff")) }
            d.stats.admissionsMonth?.let { add(Triple("Admissions this month", it.toString(), "students")) }
        }
        ResponsiveGrid(tiles.size, minItemWidth = 150.dp, maxPerRow = 3) { i, m ->
            val (label, value, tab) = tiles[i]
            InfoCard(m, onClick = { onOpen(tab) }) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2)
            }
        }

        d.attendance?.let { a ->
            SectionTitle("Attendance today") { if (d.can.attendance) TextButton(onClick = { onOpen("attendance") }) { Text("Open") } }
            InfoCard(onClick = if (d.can.attendance) ({ onOpen("attendance") }) else null) {
                Text("${a.taken} of ${a.sections} registers taken", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                LinearProgressIndicator(progress = { if (a.sections == 0) 0f else a.taken.toFloat() / a.sections }, modifier = Modifier.fillMaxWidth().clip(CircleShape))
                Text("${a.present} present · ${a.absent} absent" + (if (a.leave > 0) " · ${a.leave} leave" else ""), style = MaterialTheme.typography.bodySmall)
                a.staff?.let { Text("Staff: ${it.present} of ${it.total} present", style = MaterialTheme.typography.bodySmall) }
                if (a.pending.isNotEmpty()) Text("Not taken yet: " + a.pending.joinToString(", ") { it.label }, style = MaterialTheme.typography.bodySmall, color = LocalTaleemColors.current.warning)
            }
        }

        d.fees?.let { f ->
            SectionTitle("Fees") { if (d.can.fees) TextButton(onClick = { onOpen("fees") }) { Text("Open") } }
            InfoCard(onClick = if (d.can.fees) ({ onOpen("fees") }) else null) {
                Text("This month: ${Formats.money(f.month)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("${f.overdueStudents} ${if (f.overdueStudents == 1) "student has" else "students have"} fees past the due date", style = MaterialTheme.typography.bodySmall)
                f.expensesMonth?.let { Text("Expenses this month: ${Formats.money(it)}", style = MaterialTheme.typography.bodySmall) }
                if (f.pendingExpenses > 0) Text("${f.pendingExpenses} expenses waiting for approval (website)", style = MaterialTheme.typography.bodySmall, color = LocalTaleemColors.current.warning)
            }
        }

        d.handInsWaiting?.takeIf { it > 0 }?.let { Text("$it homework hand-ins are waiting for teachers to check.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/* ------------------------------------------------------------ Students */

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentsScreen(
    res: Resource<List<StudentRow>>,
    query: String,
    classFilter: Long?,
    classes: List<ClassOption>,
    total: Int,
    hasMore: Boolean,
    onQuery: (String) -> Unit,
    onClass: (Long?) -> Unit,
    onRefresh: () -> Unit,
    onMore: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    ScreenFrame(res, onRefresh, header = {
        Text("Students", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(query, onQuery, leadingIcon = { Icon(Icons.Outlined.Search, null) }, placeholder = { Text("Name, admission no or parent's phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (classes.isNotEmpty()) Picker("Class", listOf<Pair<Long?, String>>(null to "All classes") + classes.map { it.id as Long? to it.name }, classFilter, onSelect = onClass)
        if (res.data != null) Text("$total ${if (total == 1) "student" else "students"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }, empty = { it.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.Groups, "No students found", "Try another name, admission number or phone.")
    }) { rows ->
        InfoCard {
            rows.forEachIndexed { i, s ->
                if (i > 0) HorizontalDivider()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 6.dp).toggleable(false, role = Role.Button) { onOpen(s.id) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Avatar(s.photo, s.name)
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(listOfNotNull(s.className, s.rollNo?.let { "Roll $it" }, s.admissionNo).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (hasMore) OutlinedButton(onClick = onMore, modifier = Modifier.fillMaxWidth()) { Text("Show more") }
    }
}

/** Round photo, or initials when there is none (never stretched). */
@Composable
fun Avatar(url: String?, name: String) {
    Box(Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        if (url != null) AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(42.dp))
        else Text(name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentProfileSheet(res: Resource<StudentProfile>, schoolName: String?, onClose: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheet) { StudentProfileContent(res, schoolName) }
}

@Composable
fun StudentProfileContent(res: Resource<StudentProfile>, schoolName: String?) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val p = res.data
        if (p == null) {
            if (res.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            res.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(p.photo, p.name)
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(listOfNotNull(p.className, p.rollNo?.let { "Roll $it" }, p.admissionNo).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        p.attendance?.let { a -> Text("This month: ${a.present + a.late} of ${a.total} days present" + (a.percent?.let { " (${Formats.percent(it)})" } ?: ""), style = MaterialTheme.typography.bodyMedium) }
        p.fees?.let { f ->
            Text(if (f.balance > 0) "Fees owed: ${Formats.money(f.balance)}" + (if (f.overdue > 0) " · ${Formats.money(f.overdue)} overdue" else "") else "Fees: paid up", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = if (f.overdue > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        }
        p.result?.let { r -> Text("${r.exam}: ${Formats.percent(r.percentage)}" + (r.grade?.let { " · $it" } ?: "") + (r.position?.let { " · Position $it" } ?: ""), style = MaterialTheme.typography.bodyMedium) }

        SectionTitle("Contacts")
        p.guardians.forEach { g ->
            InfoCard {
                Text(g.name + (g.relation?.let { " (${it.replaceFirstChar { c -> c.uppercase() }})" } ?: ""), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                g.phone?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                ContactButtons(g.phone, "Assalam-o-Alaikum ${g.name}, this is ${schoolName ?: "the school"} about ${p.name}.")
            }
        }
        p.emergency?.let { e -> InfoCard { Text("Emergency: " + (e.name ?: ""), style = MaterialTheme.typography.titleSmall); e.phone?.let { Text(it) }; ContactButtons(e.phone) } }
        if (p.openInvoices.isNotEmpty()) {
            SectionTitle("Unpaid fees")
            InfoCard {
                p.openInvoices.forEach { i ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(i.title ?: i.invoiceNo ?: "Invoice", style = MaterialTheme.typography.bodyMedium)
                            i.dueDate?.let { Text("Due " + Formats.date(it), style = MaterialTheme.typography.labelSmall, color = if (i.overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        Text(Formats.money(i.balance), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

/* ------------------------------------------------------------ Staff */

@Composable
fun StaffScreen(res: Resource<List<StaffRow>>, onRefresh: () -> Unit) {
    var q by remember { mutableStateOf("") }
    ScreenFrame(res, onRefresh, header = {
        Text("Staff", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(q, { q = it }, leadingIcon = { Icon(Icons.Outlined.Search, null) }, placeholder = { Text("Name or designation") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }, empty = { it.isEmpty() }, emptyContent = { NothingHere(Icons.Outlined.Badge, "No staff yet", "Staff added on the website appear here.") }) { all ->
        val rows = all.filter { q.isBlank() || it.name.contains(q, true) || it.designation.orEmpty().contains(q, true) }
        rows.forEach { s ->
            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Avatar(null, s.name)
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(listOfNotNull(s.designation, s.department).joinToString(" · ").ifBlank { "Staff" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    s.today?.let { Chip(it.replace('_', ' ').replaceFirstChar { c -> c.uppercase() }, if (it == "absent") Tone.Bad else if (it == "present") Tone.Good else Tone.Warn) }
                }
                ContactButtons(s.phone)
            }
        }
    }
}

/* ------------------------------------------------------------ Fees */

@Composable
fun FeesBoardScreen(res: Resource<FeesBoard>, schoolName: String?, onRefresh: () -> Unit) {
    ScreenFrame(res, onRefresh, header = { Text("Fees", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold) }) { b ->
        b.summary?.let { f ->
            val tiles = listOf("Today" to f.today, "This month" to f.month, "Owed" to f.outstanding)
            ResponsiveGrid(tiles.size, minItemWidth = 110.dp, maxPerRow = 3) { i, m ->
                InfoCard(m) {
                    Text(tiles[i].first, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Formats.money(tiles[i].second), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2)
                }
            }
        }
        SectionTitle("Received today")
        if (b.today.isEmpty()) Text("No fees received yet today.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        else InfoCard {
            b.today.forEachIndexed { i, r ->
                if (i > 0) HorizontalDivider()
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(r.student ?: "—", style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(listOfNotNull(r.receiptNo, r.method).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Formats.money(r.amount), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
            }
        }
        SectionTitle("Fees past the due date")
        if (b.overdue.isEmpty()) Text("Nobody is overdue.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        b.overdue.forEach { o ->
            InfoCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(o.name ?: "Student", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(listOfNotNull(o.className, o.guardian, o.oldestDue?.let { "since " + Formats.date(it) }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Formats.money(o.balance), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                }
                ContactButtons(o.phone, "Assalam-o-Alaikum${o.guardian?.let { " $it" } ?: ""}, a reminder from ${schoolName ?: "the school"}: the fee of ${o.name ?: "your child"} (${Formats.money(o.balance)}) is past the due date. Please pay at the school office. Thank you.")
            }
        }
    }
}

/* ------------------------------------------------------------ Notices */

@Composable
fun AdminNoticesScreen(res: Resource<NoticesBoard>, notice: String?, onRefresh: () -> Unit, onNew: () -> Unit, onDelete: (Long) -> Unit, onOpen: (Attachment) -> Unit) {
    var confirm by remember { mutableStateOf<Long?>(null) }
    ScreenFrame(res, onRefresh, header = {
        NoticeStrip(notice)
        Text("Notices", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        if (res.data?.can?.create == true) Button(onClick = onNew, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Icon(Icons.Outlined.Campaign, null); Text("  Post a notice") }
    }, empty = { it.data.isEmpty() }, emptyContent = { NothingHere(Icons.Outlined.Campaign, "No notices", "Notices you post reach parents, students and staff in the app.") }) { b ->
        b.data.forEach { n ->
            InfoCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(n.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    when (n.state) {
                        "scheduled" -> Chip("Scheduled", Tone.Info)
                        "expired" -> Chip("Expired", Tone.Muted)
                        else -> if (n.pinned) Chip("Pinned", Tone.Good) else Unit
                    }
                }
                Text(listOfNotNull(n.audienceLabel, n.classes.takeIf { it.isNotEmpty() }?.joinToString(", "), dayLabel(n.publishOn, b.today), n.author).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(n.body, style = MaterialTheme.typography.bodyMedium, maxLines = 8, overflow = TextOverflow.Ellipsis)
                Attachments(n.attachments, onOpen)
                if (b.can.delete) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { TextButton(onClick = { confirm = n.id }) { Text("Remove", color = MaterialTheme.colorScheme.error) } }
            }
        }
    }
    confirm?.let { id ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Remove this notice?") },
            text = { Text("People will no longer see it in the app.") },
            confirmButton = { TextButton(onClick = { onDelete(id); confirm = null }) { Text("Remove", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoticeEditorSheet(ed: NoticeEditor, board: NoticesBoard?, onChange: ((NoticeDraft) -> NoticeDraft) -> Unit, onPost: () -> Unit, onClose: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheet) { NoticeEditorForm(ed, board, onChange, onPost) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoticeEditorForm(ed: NoticeEditor, board: NoticesBoard?, onChange: ((NoticeDraft) -> NoticeDraft) -> Unit, onPost: () -> Unit) {
    val d = ed.draft
    val busy = ed.save.saving
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Post a notice", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(d.title, { v -> onChange { it.copy(title = v.take(150)) } }, label = { Text("Title") }, enabled = !busy, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(d.body, { v -> onChange { it.copy(body = v.take(5000)) } }, label = { Text("Notice") }, enabled = !busy, minLines = 4, modifier = Modifier.fillMaxWidth())
        val audiences = board?.audiences.orEmpty().ifEmpty { listOf(store.taleemerp.core.network.ValueLabel("everyone", "Everyone")) }
        Picker("Who should see it", audiences.map { it.value to it.label }, d.audience, enabled = !busy) { v -> onChange { it.copy(audience = v) } }
        if (d.audience == "classes") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                board?.classes.orEmpty().forEach { c ->
                    FilterChip(selected = c.id in d.classIds, onClick = { onChange { it.copy(classIds = if (c.id in it.classIds) it.classIds - c.id else it.classIds + c.id) } }, enabled = !busy, label = { Text(c.name) })
                }
            }
        }
        Row(Modifier.fillMaxWidth().toggleable(d.pinned, enabled = !busy, role = Role.Switch) { v -> onChange { it.copy(pinned = v) } }, verticalAlignment = Alignment.CenterVertically) {
            Text("Pin at the top", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(checked = d.pinned, onCheckedChange = null)
        }
        Text("It is posted today and everyone it is for gets a notification in the app. Attachments and scheduling are on the website.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ed.save.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Button(onClick = onPost, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Post notice") }
    }
}
