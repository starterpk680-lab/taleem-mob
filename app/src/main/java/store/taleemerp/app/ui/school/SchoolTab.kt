package store.taleemerp.app.ui.school

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.taleemerp.app.ui.parent.Chip
import store.taleemerp.app.ui.parent.ChildSwitcher
import store.taleemerp.app.ui.parent.InfoCard
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.ParentViewModel
import store.taleemerp.app.ui.parent.ScreenFrame
import store.taleemerp.app.ui.parent.Tone
import store.taleemerp.app.ui.teacher.TeacherViewModel
import store.taleemerp.core.data.Resource

/** Tabs handled here (all roles; each screen shows only what the server allows). */
val SCHOOL_KEYS = setOf("marks", "leave", "calendar", "library", "certificates", "inventory", "academics", "exams", "reports")

@Composable
fun SchoolTab(vm: SchoolViewModel, key: String, family: Boolean, parentVm: ParentViewModel?) {
    val notice by vm.notice.collectAsStateWithLifecycle()
    when (key) {
        "marks" -> {
            val ui by vm.marks.collectAsStateWithLifecycle()
            val m = ui
            if (m == null) {
                val ex by vm.exams.collectAsStateWithLifecycle()
                LaunchedEffect(Unit) { vm.loadExams() }
                TeacherMarksScreen(ex, notice, vm::loadExams, vm::openPaper)
            } else {
                val sheet by vm.marksSheet.collectAsStateWithLifecycle()
                BackHandler { vm.openPaper(null, null) }
                MarksEntryScreen(sheet, m, notice, { vm.openPaper(null, null) }, { vm.openPaper(m.exam, m.paper) }, vm::setMark, vm::setAbsent, vm::saveMarks)
            }
        }
        "leave" -> {
            val res by vm.leave.collectAsStateWithLifecycle()
            val form by vm.leaveForm.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.loadLeave() }
            LeaveScreen(res, notice, vm::loadLeave, vm::newLeave, vm::decide, vm::cancelLeave)
            form?.let { LeaveFormSheet(it, res.data, vm::updateLeave, vm::applyLeave, vm::closeLeave) }
        }
        "calendar" -> {
            val res by vm.events.collectAsStateWithLifecycle()
            val month by vm.month.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.loadEvents(family) }
            CalendarScreen(res, month, { vm.loadEvents(family) }, vm::shiftMonth)
        }
        "library" -> if (family && parentVm != null) {
            val children by parentVm.children.collectAsStateWithLifecycle()
            val child by parentVm.childId.collectAsStateWithLifecycle()
            val res by vm.childLibrary.collectAsStateWithLifecycle()
            LaunchedEffect(child) { child?.let(vm::loadChildLibrary) }
            ChildLibraryScreen(res, { ChildSwitcher(children, child) { parentVm.selectChild(it) } }) { child?.let(vm::loadChildLibrary) }
        } else {
            val res by vm.library.collectAsStateWithLifecycle()
            val q by vm.librarySearch.collectAsStateWithLifecycle()
            val issue by vm.issue.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.loadLibrary() }
            LibraryDeskScreen(res, q, notice, vm::searchLibrary, vm::loadLibrary, vm::startIssue, vm::returnBook)
            issue?.let { IssueSheet(it, vm::findBorrower, vm::chooseBorrower, { d -> vm.issue.value = vm.issue.value?.copy(due = d) }, vm::saveIssue) { vm.startIssue(null) } }
        }
        "certificates" -> { val r by vm.certificates.collectAsStateWithLifecycle(); LaunchedEffect(Unit) { vm.loadCertificates() }; CertificatesScreen(r, vm::loadCertificates) }
        "inventory" -> { val r by vm.inventory.collectAsStateWithLifecycle(); LaunchedEffect(Unit) { vm.loadInventory() }; InventoryScreen(r, vm::loadInventory) }
        "academics" -> { val r by vm.classes.collectAsStateWithLifecycle(); LaunchedEffect(Unit) { vm.loadClasses() }; ClassesScreen(r, vm::loadClasses) }
        "exams" -> {
            val rs by vm.results.collectAsStateWithLifecycle()
            if (rs.examId != null) {
                androidx.activity.compose.BackHandler { vm.openResults(null) }
                ExamResultsScreen(rs, { cid -> vm.openResults(rs.examId, cid) }, vm::resultsAction, vm::askResults, { vm.openResults(rs.examId, rs.page?.classId) }, { vm.openResults(null) })
            } else {
                val r by vm.adminExams.collectAsStateWithLifecycle()
                LaunchedEffect(Unit) { vm.loadAdminExams() }
                AdminExamsScreen(r, vm::loadAdminExams, onOpen = { id -> vm.openResults(id) })
            }
        }
        "reports" -> {
            val open by vm.reportKey.collectAsStateWithLifecycle()
            if (open == null) {
                val r by vm.reports.collectAsStateWithLifecycle()
                LaunchedEffect(Unit) { vm.loadReports() }
                ReportsScreen(r, vm::loadReports, vm::openReport)
            } else {
                val r by vm.report.collectAsStateWithLifecycle()
                BackHandler { vm.openReport(null) }
                ReportScreen(r, { vm.openReport(null) }) { vm.openReport(open) }
            }
        }
    }
}

/** Teacher's "My classes": today's periods; in period mode, tap one to take its attendance. */
@Composable
fun TeacherClassesTab(teacherVm: TeacherViewModel, vm: SchoolViewModel) {
    val home by teacherVm.home.collectAsStateWithLifecycle()
    val period by vm.period.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { teacherVm.loadHome() }
    val p = period
    if (p != null) {
        val sheet by vm.periodSheet.collectAsStateWithLifecycle()
        BackHandler { vm.openPeriod(null, null) }
        PeriodRegisterScreen(sheet, p, { vm.openPeriod(null, null) }, { vm.openPeriod(p.section, p.period) }, vm::markPeriod, vm::restPresent, vm::savePeriod)
        return
    }
    val periodMode = home.data?.attendanceMode?.let { it != "daily" } == true
    ScreenFrame(Resource(home.data?.periods, home.loading, home.error, home.savedAt, home.fromCache), teacherVm::loadHome, header = { store.taleemerp.app.ui.teacher.NoticeStrip(notice) }, empty = { it.isEmpty() }, emptyContent = {
        NothingHere(Icons.Outlined.Schedule, "No periods today", "Your timetable periods for today appear here.")
    }) { periods ->
        Text("Today's periods", style = MaterialTheme.typography.headlineSmall)
        if (periodMode) Text("Tap a period to take its attendance.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        periods.forEach { t ->
            val tap = if (periodMode && t.sectionId != null && t.periodId != null) ({ vm.openPeriod(t.sectionId, t.periodId) }) else null
            InfoCard(onClick = tap) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(listOfNotNull(t.starts, t.ends).joinToString("–").ifBlank { t.period.orEmpty() }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(min = 88.dp))
                    Column(Modifier.weight(1f)) {
                        Text(listOfNotNull(t.className, t.subject).joinToString(" · ").ifBlank { "Period" }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        t.room?.takeIf { it.isNotBlank() }?.let { Text("Room $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    if (periodMode) Chip(if (t.taken) "Taken" else "Take", if (t.taken) Tone.Good else Tone.Warn)
                }
            }
        }
    }
}
