package store.taleemerp.app.ui.school

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.taleemerp.app.ui.motion.OpenOver
import store.taleemerp.app.ui.parent.ChildSwitcher
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.ParentViewModel
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.teacher.NoticeStrip
import store.taleemerp.app.ui.teacher.TeacherViewModel
import store.taleemerp.app.ui.teacher.lessonsOf
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.SmallAction
import store.taleemerp.core.designsystem.Tell
import store.taleemerp.core.designsystem.Timeline
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.designsystem.rememberMinuteOfDay
import store.taleemerp.core.network.TeacherHome
import store.taleemerp.core.network.TeacherPeriod
import store.taleemerp.core.util.Formats

/** Tabs handled here (all roles; each screen shows only what the server allows). */
val SCHOOL_KEYS = setOf("marks", "leave", "calendar", "library", "certificates", "inventory", "academics", "exams", "reports")

@Composable
fun SchoolTab(vm: SchoolViewModel, key: String, family: Boolean, parentVm: ParentViewModel?) {
    val notice by vm.notice.collectAsStateWithLifecycle()
    Tell(notice)
    when (key) {
        "marks" -> {
            val ui by vm.marks.collectAsStateWithLifecycle()
            val ex by vm.exams.collectAsStateWithLifecycle()
            val sheet by vm.marksSheet.collectAsStateWithLifecycle()
            var leaving by rememberSaveable { mutableStateOf(false) }
            // Forty typed marks must not be gone with one touch on Back.
            val leave = { if (vm.marks.value.let { it == null || it.edits.isEmpty() || it.save.busy }) vm.openPaper(null, null) else leaving = true }
            OpenOver(ui, onBack = leave, Modifier.fillMaxSize(), name = "marks-entry", under = {
                LaunchedEffect(Unit) { vm.loadExams() }
                TeacherMarksScreen(ex, notice, vm::loadExams, vm::openPaper)
            }) { m ->
                MarksEntryScreen(sheet, m, notice, { if (m.edits.isEmpty()) vm.openPaper(m.exam, m.paper) else vm.refreshPaper() }, vm::setMark, vm::setAbsent, vm::saveMarks)
            }
            if (leaving) ConfirmBox("Leave without saving?", "The marks you typed are not saved yet.", "Leave", onConfirm = { leaving = false; vm.openPaper(null, null) }, onDismiss = { leaving = false })
        }
        "leave" -> {
            val res by vm.leave.collectAsStateWithLifecycle()
            val form by vm.leaveForm.collectAsStateWithLifecycle()
            val busy by vm.deciding.collectAsStateWithLifecycle()
            OpenOver(form, onBack = vm::closeLeave, Modifier.fillMaxSize(), name = "leave-form", under = {
                LaunchedEffect(Unit) { vm.loadLeave() }
                LeaveScreen(res, notice, vm::loadLeave, vm::newLeave, vm::decide, vm::cancelLeave, busy)
            }) { LeaveFormPage(it, res.data, vm::updateLeave, vm::applyLeave) }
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
            val returning by vm.returning.collectAsStateWithLifecycle()
            OpenOver(issue, onBack = { if (issue?.save?.busy != true) vm.startIssue(null) }, Modifier.fillMaxSize(), name = "issue", under = {
                LaunchedEffect(Unit) { vm.loadLibrary() }
                LibraryDeskScreen(res, q, notice, vm::searchLibrary, vm::loadLibrary, vm::startIssue, vm::returnBook, returning)
            }) { IssueForm(it, vm::findBorrower, vm::chooseBorrower, { d -> vm.issue.value = vm.issue.value?.copy(due = d) }, vm::saveIssue) }
        }
        "certificates" -> { val r by vm.certificates.collectAsStateWithLifecycle(); LaunchedEffect(Unit) { vm.loadCertificates() }; CertificatesScreen(r, vm::loadCertificates) }
        "inventory" -> { val r by vm.inventory.collectAsStateWithLifecycle(); LaunchedEffect(Unit) { vm.loadInventory() }; InventoryScreen(r, vm::loadInventory) }
        "academics" -> { val r by vm.classes.collectAsStateWithLifecycle(); LaunchedEffect(Unit) { vm.loadClasses() }; ClassesScreen(r, vm::loadClasses) }
        "exams" -> {
            val rs by vm.results.collectAsStateWithLifecycle()
            val r by vm.adminExams.collectAsStateWithLifecycle()
            OpenOver(rs.takeIf { it.examId != null }, onBack = { vm.openResults(null) }, Modifier.fillMaxSize(), name = "results", under = {
                LaunchedEffect(Unit) { vm.loadAdminExams() }
                AdminExamsScreen(r, vm::loadAdminExams, onOpen = { id -> vm.openResults(id) })
            }) { s ->
                ExamResultsScreen(s, { cid -> vm.openResults(s.examId, cid) }, vm::resultsAction, vm::askResults) { vm.openResults(s.examId, s.classId ?: s.page?.classId) }
            }
        }
        "reports" -> {
            val open by vm.reportKey.collectAsStateWithLifecycle()
            val list by vm.reports.collectAsStateWithLifecycle()
            val report by vm.report.collectAsStateWithLifecycle()
            OpenOver(open?.let { it to report }, onBack = { vm.openReport(null) }, Modifier.fillMaxSize(), name = "report", under = {
                LaunchedEffect(Unit) { vm.loadReports() }
                val fees by vm.feeMonths.collectAsStateWithLifecycle()
                val days by vm.attendanceDays.collectAsStateWithLifecycle()
                val averages by vm.averages.collectAsStateWithLifecycle()
                ReportsScreen(list, vm::loadReports, vm::openReport, fees, days, averages)
            }) { (key, r) ->
                val title = remember(list.data, key) { list.data?.groups?.firstNotNullOfOrNull { g -> g.reports.firstOrNull { it.key == key }?.title } }
                ReportScreen(r.res, { vm.openReport(key) }, r.table, title)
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
    Tell(notice)
    LaunchedEffect(Unit) { teacherVm.loadHome() }
    val sheet by vm.periodSheet.collectAsStateWithLifecycle()
    OpenOver(period, onBack = { vm.openPeriod(null, null) }, Modifier.fillMaxSize(), name = "period", under = { TodaysPeriods(teacherVm, vm, home, notice) }) { p ->
        PeriodRegisterScreen(sheet, p, { vm.openPeriod(p.section, p.period) }, vm::markPeriod, vm::restPresent, vm::savePeriod)
    }
}

@Composable
private fun TodaysPeriods(teacherVm: TeacherViewModel, vm: SchoolViewModel, home: Resource<TeacherHome>, notice: Told?) = MyClassesScreen(home, notice, teacherVm::loadHome, vm::openPeriod)

/** The teacher's lessons of today as a line. In a school that takes attendance in every lesson, a tap opens the register of that lesson. */
@Composable
fun MyClassesScreen(home: Resource<TeacherHome>, notice: Told?, onRefresh: () -> Unit, onTake: (section: Long, period: Long) -> Unit, now: Int? = null) {
    TitleFrame(
        "My classes", home, onRefresh, subtitle = home.data?.let { Formats.dayShort(it.date) },
        header = if (notice != null) ({ NoticeStrip(notice) }) else null,
        empty = { it.periods.isEmpty() },
        emptyContent = { NothingHere(TkIcons.Clock, "No lessons today", "Your timetable for today appears here.") },
    ) { h ->
        val today = h.date == Formats.today()
        val each = h.attendanceMode != "daily" && today
        part("day") {
            if (each) Text("Tap a lesson to take its attendance.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val lessons = remember(h) {
                fun open(p: TeacherPeriod): (() -> Unit)? { val s = p.sectionId; val x = p.periodId; return if (each && s != null && x != null) ({ onTake(s, x) }) else null }
                lessonsOf(h.periods, onClick = ::open) { p ->
                    val take = open(p)
                    when {
                        take == null -> null
                        p.taken -> ({ Taken() })
                        else -> ({ SmallAction("Take", take) })
                    }
                }
            }
            Timeline(lessons, now = if (today) now ?: rememberMinuteOfDay().value else -1)
        }
    }
}

/** On a row, and in white on the green card of the lesson now. */
@Composable
private fun Taken() = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
    Icon(TkIcons.Tick, null, Modifier.size(16.dp))
    Text("Taken", style = MaterialTheme.typography.labelMedium)
}
