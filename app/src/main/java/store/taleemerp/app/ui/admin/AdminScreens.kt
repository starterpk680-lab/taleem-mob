package store.taleemerp.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.parent.Attachments
import store.taleemerp.app.ui.parent.Chip
import store.taleemerp.app.ui.parent.InfoCard
import store.taleemerp.app.ui.parent.LazyScreenFrame
import store.taleemerp.app.ui.parent.LoadMoreNearEnd
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.Paging
import store.taleemerp.app.ui.parent.ScreenFrame
import store.taleemerp.app.ui.parent.SectionTitle
import store.taleemerp.app.ui.parent.SoftButtonShape
import store.taleemerp.app.ui.parent.Tone
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.parts
import store.taleemerp.app.ui.parent.showMore
import store.taleemerp.app.ui.teacher.NoticeStrip
import store.taleemerp.app.ui.teacher.Picker
import store.taleemerp.app.ui.teacher.dayLabel
import store.taleemerp.core.data.NoticeDraft
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.ResponsiveGrid
import store.taleemerp.core.designsystem.DarkSummary
import store.taleemerp.core.designsystem.EvenRow
import store.taleemerp.core.designsystem.GoldProgress
import store.taleemerp.core.designsystem.Hero
import store.taleemerp.core.designsystem.HeroHeadline
import store.taleemerp.core.designsystem.HeroInset
import store.taleemerp.core.designsystem.QuickTile
import store.taleemerp.core.designsystem.RowDivider
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.StatCard
import store.taleemerp.core.designsystem.ChipRow
import store.taleemerp.core.designsystem.LargeTitle
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.SearchField
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.app.ui.home.BrandHeader
import store.taleemerp.app.ui.home.HeroGreeting
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp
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

/**
 * Owner / admin dashboard (design handoff 1a): brand header, dark hero with today's
 * register progress, quick actions, then the overview numbers. Every figure is real.
 */
@Composable
fun AdminHomeScreen(
    res: Resource<AdminDashboard>,
    name: String?,
    notice: String?,
    onRefresh: () -> Unit,
    onOpen: (String) -> Unit,
    schoolName: String? = null,
    unread: Boolean = store.taleemerp.app.ui.home.LocalUnreadNotifications.current > 0,
    role: String? = store.taleemerp.app.ui.home.LocalUserRole.current,
) {
    val c = LocalTaleemColors.current
    ScreenFrame(res, onRefresh, header = {
        NoticeStrip(notice)
        BrandHeader(schoolName, res.data?.branch?.name, unread, { onOpen("notifications") })
    }) { d ->
        Hero(Modifier.fillMaxWidth()) {
            HeroGreeting(Formats.greeting(), name?.substringBefore(' '), role)
            HeroHeadline("Every finished task is ", "time given back", ".")
            d.attendance?.let { a ->
                HeroInset(onClick = if (d.can.attendance && store.taleemerp.app.ui.home.canOpen("attendance")) ({ onOpen("attendance") }) else null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Registers ${a.taken} of ${a.sections} taken", style = MaterialTheme.typography.labelMedium, color = Color.White, modifier = Modifier.weight(1f))
                        if (a.sections > 0) Text("${a.taken * 100 / a.sections}%", style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
                    }
                    GoldProgress(if (a.sections == 0) 0f else a.taken.toFloat() / a.sections)
                    val next = a.pending.firstOrNull()?.label
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.CheckCircle, null, tint = c.heroIcon, modifier = Modifier.size(16.dp))
                        Text(
                            if (next != null) "Next: take attendance for $next" + (if (a.pending.size > 1) " (+${a.pending.size - 1} more)" else "") else "All registers are taken today",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = Color.White, modifier = Modifier.weight(1f), maxLines = 2,
                        )
                        if (d.can.attendance && store.taleemerp.app.ui.home.canOpen("attendance")) Icon(Icons.Outlined.ChevronRight, null, tint = Color(0xFFCBD5E1), modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Quick actions: only what this person may open.
        val actions = buildList {
            if (d.can.attendance && store.taleemerp.app.ui.home.canOpen("attendance")) add(Triple(Icons.Outlined.EventAvailable, "Attendance", "attendance"))
            if (d.can.fees && store.taleemerp.app.ui.home.canOpen("fees")) add(Triple(Icons.Outlined.Payments, "Fees", "fees"))
            if (d.can.students) add(Triple(Icons.Outlined.Groups, "Students", "students"))
            if (d.can.notices) add(Triple(Icons.Outlined.Campaign, "Notices", "notices"))
            if (size < 4 && d.can.staff) add(Triple(Icons.Outlined.Badge, "Staff", "staff"))
        }
        if (actions.isNotEmpty()) {
            EvenRow {
                actions.take(4).forEach { (icon, label, tab) -> QuickTile(icon, label, { onOpen(tab) }, Modifier.weight(1f)) }
                repeat(4 - actions.take(4).size) { Spacer(Modifier.weight(1f)) }
            }
        }

        SectionHeader("Overview")
        Text(listOfNotNull(Formats.dayShort(d.date), d.session?.name?.let { "Session $it" }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 0.dp))

        data class Stat(val label: String, val value: String, val tab: String, val icon: ImageVector, val tint: Color, val bg: Color, val valueColor: Color? = null)
        val stats = buildList {
            d.stats.students?.let { add(Stat("Active students", it.toString(), "students", Icons.Outlined.School, c.success, c.successBg)) }
            d.attendance?.let { a -> add(Stat("Present today", a.percent?.let { Formats.percent(it) } ?: "—", "attendance", Icons.Outlined.EventAvailable, c.blue, c.blueBg)) }
            d.fees?.let { f -> add(Stat("Collected today", Formats.money(f.today), "fees", Icons.Outlined.Payments, c.success, c.successBg)) }
            d.fees?.let { f -> add(Stat("Fees owed", Formats.money(f.outstanding), "fees", Icons.AutoMirrored.Outlined.ReceiptLong, c.warning, c.warningBg, c.warning.takeIf { f.outstanding > 0 })) }
            d.stats.staff?.let { add(Stat("Active staff", it.toString(), "staff", Icons.Outlined.Badge, c.purple, c.purpleBg)) }
            d.stats.admissionsMonth?.let { add(Stat("Admissions this month", it.toString(), "students", Icons.Outlined.PersonAdd, c.success, c.successBg)) }
        }
        ResponsiveGrid(stats.size, minItemWidth = 150.dp, maxPerRow = 3, spacing = 10.dp) { i, m ->
            val st = stats[i]
            StatCard(st.label, st.value, m, icon = st.icon, tint = st.tint, tintBg = st.bg, valueColor = st.valueColor ?: MaterialTheme.colorScheme.onSurface, onClick = { onOpen(st.tab) })
        }

        d.attendance?.let { a ->
            SectionHeader("Attendance today", link = if (d.can.attendance && store.taleemerp.app.ui.home.canOpen("attendance")) "Open" else null, onLink = { onOpen("attendance") })
            InfoCard(onClick = if (d.can.attendance && store.taleemerp.app.ui.home.canOpen("attendance")) ({ onOpen("attendance") }) else null) {
                Row(Modifier.fillMaxWidth()) {
                    Figure(a.present.toString(), "Present", c.success, Modifier.weight(1f))
                    Figure(a.absent.toString(), "Absent", c.danger, Modifier.weight(1f))
                    Figure(a.leave.toString(), "Leave", c.warning, Modifier.weight(1f))
                }
                a.staff?.let { RowDivider(); Text("Staff: ${it.present} of ${it.total} present", style = MaterialTheme.typography.bodySmall) }
                if (a.pending.isNotEmpty()) Text("Not taken yet: " + a.pending.joinToString(", ") { it.label }, style = MaterialTheme.typography.bodySmall, color = c.warning)
            }
        }

        d.fees?.let { f ->
            SectionHeader("Fees", link = if (d.can.fees && store.taleemerp.app.ui.home.canOpen("fees")) "Open" else null, onLink = { onOpen("fees") })
            DarkSummary("Collected this month", Formats.money(f.month)) {
                if (f.overdueStudents > 0) Text("— ${f.overdueStudents} overdue", style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = c.gold)
            }
            if (f.expensesMonth != null || f.pendingExpenses > 0) {
                InfoCard(onClick = if (d.can.fees && store.taleemerp.app.ui.home.canOpen("fees")) ({ onOpen("fees") }) else null) {
                    f.expensesMonth?.let { Text("Expenses this month: ${Formats.money(it)}", style = MaterialTheme.typography.bodyMedium) }
                    if (f.pendingExpenses > 0) Text("${f.pendingExpenses} expenses waiting for approval (website)", style = MaterialTheme.typography.bodySmall, color = c.warning)
                }
            }
        }

        d.handInsWaiting?.takeIf { it > 0 }?.let { Text("$it homework hand-ins are waiting for teachers to check.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Big coloured number with a label under it (Present / Absent / Late). */
@Composable
fun Figure(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold), color = color)
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    onAdmit: (() -> Unit)? = null,
    paging: Paging = Paging(hasMore),
) {
    val list = rememberLazyListState()
    LoadMoreNearEnd(list, paging, onMore = onMore)
    LazyScreenFrame(res, onRefresh, state = list, header = {
        LargeTitle("Students", if (res.data != null) "$total ${if (total == 1) "student" else "students"}" else null, action = onAdmit?.let { admit -> {
            androidx.compose.material3.Button(onClick = admit, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp), modifier = Modifier.heightIn(min = 44.dp)) {
                Icon(Icons.Outlined.PersonAdd, null, Modifier.size(18.dp)); Text("  Admit")
            }
        } })
        SearchField(query, onQuery, "Search name, admission no or parent's phone")
        if (classes.isNotEmpty()) {
            val options = remember(classes) { listOf<Long?>(null) + classes.map { it.id } }
            ChipRow(options, classFilter, { id -> if (id == null) "All" + (if (classFilter == null && res.data != null) " · $total" else "") else classes.firstOrNull { it.id == id }?.name ?: "" }, onClass)
        }
    }, empty = { it.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.Groups, "No students found", "Try another name, admission number or phone.")
    }) { rows ->
        parts(rows, "student", { it.id }) { s -> StudentCard(s) { onOpen(s.id) } }
        showMore(paging, shape = SoftButtonShape, minHeight = 48.dp, onMore = onMore)
    }
}

@Composable
private fun StudentCard(s: StudentRow, onClick: () -> Unit) {
    TCard(onClick = onClick, padding = androidx.compose.foundation.layout.PaddingValues(0.dp), spacing = 0.dp) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(s.photo, s.name)
            Column(Modifier.weight(1f)) {
                Text(s.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val line = remember(s) { listOfNotNull(s.className, s.rollNo?.let { "Roll ${it.toString().padStart(2, '0')}" }).joinToString(" · ").ifBlank { s.admissionNo ?: "" } }
                Text(line, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            s.admissionNo?.let { Pill(it, PillTone.Muted) }
        }
        s.fatherName?.let { f ->
            RowDivider(Modifier.padding(horizontal = 14.dp))
            Text(f, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = LocalTaleemColors.current.text2, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
        }
    }
}

/** Round photo, or initials when there is none (never stretched). */
@Composable
fun Avatar(url: String?, name: String) {
    if (url != null) store.taleemerp.core.designsystem.RoundPhoto(url, 42.dp)
    else store.taleemerp.core.designsystem.Avatar(name, 42.dp)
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
    val shown = remember(res.data, q) { res.data.orEmpty().filter { q.isBlank() || it.name.contains(q, true) || it.designation.orEmpty().contains(q, true) } }
    LazyScreenFrame(res, onRefresh, header = {
        Text("Staff", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(q, { q = it }, leadingIcon = { Icon(Icons.Outlined.Search, null) }, placeholder = { Text("Name or designation") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    }, empty = { it.isEmpty() }, emptyContent = { NothingHere(Icons.Outlined.Badge, "No staff yet", "Staff added on the website appear here.") }) {
        parts(shown, "staff", { it.id }) { s ->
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
fun FeesBoardScreen(
    res: Resource<FeesBoard>,
    schoolName: String?,
    onRefresh: () -> Unit,
    actions: List<Pair<String, String>> = emptyList(),
    onAction: (String) -> Unit = {},
    onCollectFor: ((Long) -> Unit)? = null,
) {
    LazyScreenFrame(res, onRefresh, header = { Text("Fees", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold) }) { b ->
        if (actions.isNotEmpty()) part("actions") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                actions.forEachIndexed { i, (key, label) ->
                    if (i == 0) androidx.compose.material3.Button(onClick = { onAction(key) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp)) { Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge) }
                    else androidx.compose.material3.OutlinedButton(onClick = { onAction(key) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp)) { Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge) }
                }
            }
        }
        b.summary?.let { f -> part("summary") {
            val tiles = listOf("Today" to f.today, "This month" to f.month, "Owed" to f.outstanding)
            ResponsiveGrid(tiles.size, minItemWidth = 110.dp, maxPerRow = 3) { i, m ->
                InfoCard(m) {
                    Text(tiles[i].first, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Formats.money(tiles[i].second), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2)
                }
            }
        } }
        part("today-title") {
            SectionTitle("Received today")
            if (b.today.isEmpty()) Text("No fees received yet today.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        cardRows(b.today, "today", { it.receiptNo }) { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(r.student ?: "—", style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(r.receiptNo, r.method).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(remember(r.amount) { Formats.money(r.amount) }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }
        }
        part("overdue-title") {
            SectionTitle("Fees past the due date")
            if (b.overdue.isEmpty()) Text("Nobody is overdue.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        parts(b.overdue, "overdue", { it.studentId }) { o ->
            InfoCard {
                val owed = remember(o.balance) { Formats.money(o.balance) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(o.name ?: "Student", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(listOfNotNull(o.className, o.guardian, o.oldestDue?.let { "since " + Formats.date(it) }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(owed, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                }
                if (onCollectFor != null) androidx.compose.material3.TextButton(onClick = { onCollectFor(o.studentId) }) { Text("Collect fee") }
                ContactButtons(o.phone, "Assalam-o-Alaikum${o.guardian?.let { " $it" } ?: ""}, a reminder from ${schoolName ?: "the school"}: the fee of ${o.name ?: "your child"} ($owed) is past the due date. Please pay at the school office. Thank you.")
            }
        }
    }
}

/* ------------------------------------------------------------ Notices */

@Composable
fun AdminNoticesScreen(res: Resource<NoticesBoard>, notice: String?, onRefresh: () -> Unit, onNew: () -> Unit, onDelete: (Long) -> Unit, onOpen: (Attachment) -> Unit) {
    var confirm by remember { mutableStateOf<Long?>(null) }
    LazyScreenFrame(res, onRefresh, header = {
        NoticeStrip(notice)
        Text("Notices", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        if (res.data?.can?.create == true) Button(onClick = onNew, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Icon(Icons.Outlined.Campaign, null); Text("  Post a notice") }
    }, empty = { it.data.isEmpty() }, emptyContent = { NothingHere(Icons.Outlined.Campaign, "No notices", "Notices you post reach parents, students and staff in the app.") }) { b ->
        parts(b.data, "notice", { it.id }) { n ->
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
