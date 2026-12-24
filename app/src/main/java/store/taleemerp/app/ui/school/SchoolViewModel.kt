package store.taleemerp.app.ui.school

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import store.taleemerp.app.ui.admin.monthAmounts
import store.taleemerp.app.ui.admin.sixMonths
import store.taleemerp.core.data.MarkEntry
import store.taleemerp.core.data.OfflineSaver
import store.taleemerp.core.data.OutboxRequest
import store.taleemerp.core.data.Resource
import store.taleemerp.core.data.SaveOutcome
import store.taleemerp.core.data.SchoolRepository
import store.taleemerp.core.data.SubmissionDrafts
import store.taleemerp.core.designsystem.MonthAmount
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.network.AdminExamsPage
import store.taleemerp.core.network.Borrower
import store.taleemerp.core.network.CertificatesPage
import store.taleemerp.core.network.ChildLibrary
import store.taleemerp.core.network.ClassesPage
import store.taleemerp.core.network.EventsPage
import store.taleemerp.core.network.InventoryPage
import store.taleemerp.core.network.LeavePage
import store.taleemerp.core.network.LibraryBookRow
import store.taleemerp.core.network.LibraryPage
import store.taleemerp.core.network.MarksSheet
import store.taleemerp.core.network.PeriodSheet
import store.taleemerp.core.network.ReportPage
import store.taleemerp.core.network.ReportsIndex
import store.taleemerp.core.network.TeacherExams
import store.taleemerp.core.util.Formats

/** Something being saved; [key] makes retries safe and changes when the content changes. */
data class Saving(val busy: Boolean = false, val error: String? = null, val key: String = SubmissionDrafts.newKey())

@Immutable
data class MarksUi(val exam: Long, val paper: Long, val edits: Map<Long, MarkEntry> = emptyMap(), val save: Saving = Saving())

@Immutable
data class PeriodUi(val section: Long, val period: Long, val date: String, val marks: Map<Long, String> = emptyMap(), val save: Saving = Saving())

data class LeaveForm(val typeId: Long? = null, val from: String, val to: String, val halfDay: Boolean = false, val reason: String = "", val save: Saving = Saving())

@Immutable
data class IssueUi(val book: LibraryBookRow, val query: String = "", val found: List<Borrower> = emptyList(), val who: Borrower? = null, val due: String, val save: Saving = Saving())

/** One report and its table, always from the same answer. */
@Immutable
data class ReportUi(val res: Resource<ReportPage> = Resource(), val table: ReportTable? = null)

/** The sheet with marks that were typed on this phone. */
internal fun MarksSheet.with(edits: Map<Long, MarkEntry>): MarksSheet = copy(students = students.map { s -> edits[s.id]?.let { s.copy(marks = it.marks, isAbsent = it.absent) } ?: s })

class SchoolViewModel(private val repo: SchoolRepository, private val saver: OfflineSaver? = null) : ViewModel() {
    val notice = MutableStateFlow<Told?>(null)
    private val jobs = mutableMapOf<String, Job>()

    private fun <T> collect(name: String, target: MutableStateFlow<Resource<T>>, flow: Flow<Resource<T>>) {
        jobs[name]?.cancel()
        jobs[name] = viewModelScope.launch { flow.collect { target.value = it } }
    }

    private fun tell(message: String?, ok: Boolean = true) {
        val told = message?.let { Told(it, ok) }
        notice.value = told
        viewModelScope.launch { delay(5_000); if (notice.value === told) notice.value = null }
    }

    /** Sends now; with no signal keeps it on the phone and sends it later by itself. */
    private suspend fun persist(kind: String, title: String, req: OutboxRequest, key: String, send: suspend () -> Result<*>): SaveOutcome<*> =
        saver?.save(kind, title, req, key) { send() } ?: send().fold({ SaveOutcome.Sent(it) }, { SaveOutcome.Failed(it) })

    /* ------------------------------------------------------------ Marks */

    val exams = MutableStateFlow(Resource<TeacherExams>())
    val marksSheet = MutableStateFlow(Resource<MarksSheet>())
    val marks = MutableStateFlow<MarksUi?>(null)

    fun loadExams() = collect("exams", exams, repo.teacherExams())

    fun openPaper(exam: Long?, paper: Long?) {
        if (exam == null || paper == null) { marks.value = null; loadExams(); return }
        marks.value = MarksUi(exam, paper)
        collect("marks", marksSheet, repo.marksSheet(exam, paper))
    }

    /** The paper again from the school; what was typed and not saved stays. */
    fun refreshPaper() { marks.value?.let { collect("marks", marksSheet, repo.marksSheet(it.exam, it.paper)) } }

    /** Typed text → mark (blank clears). Kept as typed until saved. */
    fun setMark(student: Long, text: String) {
        val m = marks.value?.takeUnless { it.save.busy } ?: return
        val clean = text.replace(',', '.').filter { it.isDigit() || it == '.' }.take(6)
        marks.value = m.copy(edits = m.edits + (student to MarkEntry(clean.toDoubleOrNull(), false)), save = Saving())
    }

    fun setAbsent(student: Long, absent: Boolean) {
        val m = marks.value?.takeUnless { it.save.busy } ?: return
        marks.value = m.copy(edits = m.edits + (student to MarkEntry(null, absent)), save = Saving())
    }

    fun saveMarks() {
        val m = marks.value?.takeUnless { it.save.busy } ?: return
        val sheet = marksSheet.value.data ?: return
        if (m.edits.isEmpty()) return
        val over = m.edits.entries.firstOrNull { (it.value.marks ?: 0.0) > sheet.paper.totalMarks }
        if (over != null) {
            marks.value = m.copy(save = m.save.copy(error = "Marks cannot be more than ${Formats.number(sheet.paper.totalMarks)}."))
            return
        }
        val state = m.save.copy(busy = true, error = null)
        marks.value = m.copy(save = state)
        viewModelScope.launch {
            val req = repo.marksRequest(m.exam, m.paper, m.edits)
            val title = "Marks · ${listOfNotNull(sheet.paper.className, sheet.paper.subject).joinToString(" ")}"
            val o = persist("marks", title, req, state.key) { repo.saveMarks(req, state.key) }
            // The answer may come after the teacher went back or opened another paper: that one stays as it is.
            val here = marks.value?.takeIf { it.exam == m.exam && it.paper == m.paper }
            when (o) {
                is SaveOutcome.Sent -> { tell("Marks saved."); if (here != null) openPaper(m.exam, m.paper) else if (marks.value == null) loadExams() }
                SaveOutcome.Queued -> {
                    // They wait on the phone now; the screen goes on with them as if they were saved.
                    if (here != null) { marksSheet.value = marksSheet.value.let { r -> r.copy(data = r.data?.with(m.edits)) }; marks.value = here.copy(edits = emptyMap(), save = Saving()) }
                    tell(OfflineSaver.QUEUED)
                }
                is SaveOutcome.Failed -> if (here != null) marks.value = here.copy(save = state.copy(busy = false, error = o.error.message)) else tell("Marks were not saved: ${o.error.message}", ok = false)
            }
        }
    }

    /* ------------------------------------------------------------ Period attendance */

    val periodSheet = MutableStateFlow(Resource<PeriodSheet>())
    val period = MutableStateFlow<PeriodUi?>(null)

    fun openPeriod(section: Long?, periodId: Long?) {
        if (section == null || periodId == null) { period.value = null; return }
        val date = Formats.today()
        period.value = PeriodUi(section, periodId, date)
        jobs["period"]?.cancel()
        jobs["period"] = viewModelScope.launch {
            repo.periodSheet(section, periodId, date).collect { r ->
                periodSheet.value = r
                // Start from what is already saved.
                r.data?.let { d -> if (period.value?.marks.isNullOrEmpty()) period.value = period.value?.copy(marks = d.students.mapNotNull { s -> s.status?.let { s.id to it } }.toMap()) }
            }
        }
    }

    fun markPeriod(student: Long, status: String) {
        period.value = period.value?.let { it.copy(marks = it.marks + (student to status), save = Saving()) }
    }

    fun restPresent() {
        val d = periodSheet.value.data ?: return
        period.value = period.value?.let { p -> p.copy(marks = d.students.associate { it.id to (p.marks[it.id] ?: "present") }, save = Saving()) }
    }

    fun savePeriod() {
        val p = period.value?.takeUnless { it.save.busy } ?: return
        val d = periodSheet.value.data ?: return
        val left = d.students.count { it.id !in p.marks }
        if (left > 0) { period.value = p.copy(save = p.save.copy(error = "Mark every student before saving ($left left).")); return }
        val state = p.save.copy(busy = true, error = null)
        period.value = p.copy(save = state)
        viewModelScope.launch {
            val req = repo.periodRequest(p.section, p.period, p.date, p.marks)
            val title = "Period attendance · ${d.section.label} · ${d.period.name.orEmpty()}"
            val o = persist("period", title, req, state.key) { repo.save(req, state.key) }
            val here = period.value?.takeIf { it.section == p.section && it.period == p.period }
            when (o) {
                is SaveOutcome.Sent -> { if (here != null) period.value = null; tell((o.value as? store.taleemerp.core.network.SaveResult)?.message ?: "Attendance saved.") }
                SaveOutcome.Queued -> { if (here != null) period.value = null; tell(OfflineSaver.QUEUED) }
                is SaveOutcome.Failed -> if (here != null) period.value = here.copy(save = state.copy(busy = false, error = o.error.message)) else tell("Attendance was not saved: ${o.error.message}", ok = false)
            }
        }
    }

    /* ------------------------------------------------------------ Leave */

    val leave = MutableStateFlow(Resource<LeavePage>())
    val leaveForm = MutableStateFlow<LeaveForm?>(null)

    fun loadLeave() = collect("leave", leave, repo.leave())

    fun newLeave() {
        val today = Formats.today()
        leaveForm.value = LeaveForm(typeId = leave.value.data?.types?.firstOrNull { it.isActive }?.id, from = today, to = today)
    }

    fun updateLeave(change: (LeaveForm) -> LeaveForm) { leaveForm.value = leaveForm.value?.let { change(it).copy(save = Saving()) } }

    fun closeLeave() { if (leaveForm.value?.save?.busy != true) leaveForm.value = null }

    fun applyLeave() {
        val f = leaveForm.value ?: return
        val problem = when {
            f.typeId == null -> "Choose the type of leave."
            f.to < f.from -> "The last day must be on or after the first day."
            f.reason.trim().length < 3 -> "Write the reason."
            else -> null
        }
        if (problem != null) { leaveForm.value = f.copy(save = f.save.copy(error = problem)); return }
        val state = f.save.copy(busy = true, error = null)
        leaveForm.value = f.copy(save = state)
        viewModelScope.launch {
            val req = repo.leaveRequest(f.typeId!!, f.from, if (f.halfDay) f.from else f.to, f.halfDay, f.reason)
            when (val o = persist("leave", "Leave · ${Formats.date(f.from)}", req, state.key) { repo.save(req, state.key) }) {
                is SaveOutcome.Sent -> { leaveForm.value = null; tell((o.value as? store.taleemerp.core.network.SaveResult)?.message ?: "Leave application sent."); loadLeave() }
                SaveOutcome.Queued -> { leaveForm.value = null; tell(OfflineSaver.QUEUED) }
                is SaveOutcome.Failed -> leaveForm.value = leaveForm.value?.copy(save = state.copy(busy = false, error = o.error.message))
            }
        }
    }

    /** Applications whose answer is on its way: they cannot be answered twice. */
    val deciding = MutableStateFlow<Set<Long>>(emptySet())

    fun decide(id: Long, approve: Boolean, note: String? = null) = once(deciding, id) {
        repo.decideLeave(id, approve, note).onSuccess { tell(it.message); loadLeave() }.onFailure { tell(it.message, ok = false) }
    }

    fun cancelLeave(id: Long) = once(deciding, id) {
        repo.cancelLeave(id).onSuccess { tell(it.message); loadLeave() }.onFailure { tell(it.message, ok = false) }
    }

    /** Does [work] for the row [id], unless it is being done already. */
    private fun once(busy: MutableStateFlow<Set<Long>>, id: Long, work: suspend () -> Unit) {
        if (id in busy.value) return
        busy.value += id
        viewModelScope.launch { try { work() } finally { busy.value -= id } }
    }

    /* ------------------------------------------------------------ Calendar */

    val events = MutableStateFlow(Resource<EventsPage>())
    val month = MutableStateFlow(Formats.thisMonth())
    private var family = false

    fun loadEvents(forFamily: Boolean) {
        family = forFamily
        collect("events", events, if (forFamily) repo.familyEvents(month.value) else repo.staffEvents(month.value))
    }

    fun shiftMonth(delta: Int) {
        month.value = Formats.shiftMonth(month.value, delta)
        loadEvents(family)
    }

    /* ------------------------------------------------------------ Library */

    val childLibrary = MutableStateFlow(Resource<ChildLibrary>())
    val library = MutableStateFlow(Resource<LibraryPage>())
    val librarySearch = MutableStateFlow("")
    val issue = MutableStateFlow<IssueUi?>(null)
    private var searchJob: Job? = null

    fun loadChildLibrary(child: Long) = collect("childLibrary", childLibrary, repo.childLibrary(child))

    fun loadLibrary() = collect("library", library, repo.library(librarySearch.value))

    fun searchLibrary(q: String) {
        librarySearch.value = q.take(60)
        searchJob?.cancel()
        searchJob = viewModelScope.launch { delay(400); loadLibrary() }
    }

    fun startIssue(book: LibraryBookRow?) {
        issue.value = book?.let { IssueUi(it, due = Formats.addDays(Formats.today(), 14)) }
    }

    fun findBorrower(q: String) {
        val i = issue.value ?: return
        issue.value = i.copy(query = q.take(40), who = null)
        searchJob?.cancel()
        if (q.trim().length < 2) { issue.value = issue.value?.copy(found = emptyList()); return }
        searchJob = viewModelScope.launch {
            delay(350)
            repo.borrowers(q.trim()).onSuccess { list -> issue.value = issue.value?.copy(found = list) }
        }
    }

    fun chooseBorrower(b: Borrower) { issue.value = issue.value?.copy(who = b, query = b.name, found = emptyList(), save = Saving()) }

    fun saveIssue() {
        val i = issue.value ?: return
        val who = i.who ?: run { issue.value = i.copy(save = i.save.copy(error = "Choose who takes the book.")); return }
        val state = i.save.copy(busy = true, error = null)
        issue.value = i.copy(save = state)
        viewModelScope.launch {
            repo.issueBook(i.book.id, who, Formats.today(), i.due, state.key)
                .onSuccess { issue.value = null; tell(it.message); loadLibrary() }
                .onFailure { e -> issue.value = issue.value?.copy(save = state.copy(busy = false, error = e.message)) }
        }
    }

    /** Books whose return is being saved. */
    val returning = MutableStateFlow<Set<Long>>(emptySet())

    fun returnBook(issueId: Long) = once(returning, issueId) {
        repo.returnBook(issueId, Formats.today(), SubmissionDrafts.newKey()).onSuccess { tell(it.message); loadLibrary() }.onFailure { tell(it.message, ok = false) }
    }

    /* ------------------------------------------------------------ Owner views */

    val certificates = MutableStateFlow(Resource<CertificatesPage>())
    val inventory = MutableStateFlow(Resource<InventoryPage>())
    val classes = MutableStateFlow(Resource<ClassesPage>())
    val adminExams = MutableStateFlow(Resource<AdminExamsPage>())
    val reports = MutableStateFlow(Resource<ReportsIndex>())
    val report = MutableStateFlow(ReportUi())
    val reportKey = MutableStateFlow<String?>(null)

    fun loadCertificates() = collect("certificates", certificates, repo.certificates())
    fun loadInventory() = collect("inventory", inventory, repo.inventory())
    fun loadClasses() = collect("classes", classes, repo.classes())
    fun loadAdminExams() = collect("adminExams", adminExams, repo.exams())

    /** Pictures of three reports for the top of the page. Only those this person may see are asked for. */
    val feeMonths = MutableStateFlow(Resource<List<MonthAmount>>())
    val attendanceDays = MutableStateFlow(Resource<List<DayPercent>>())
    val averages = MutableStateFlow(Resource<ClassAverages>())

    fun loadReports() {
        val asked = HashSet<String>()
        jobs["reports"]?.cancel()
        jobs["reports"] = viewModelScope.launch {
            repo.reports().collect { r ->
                reports.value = r
                r.data?.groups?.forEach { g -> g.reports.forEach { if (asked.add(it.key)) loadPicture(it.key) } }
            }
        }
    }

    private fun loadPicture(key: String) {
        val today = Formats.today()
        fun <T> Flow<Resource<ReportPage>>.read(read: (ReportPage) -> T) = map { r -> Resource(r.data?.let(read), r.loading, r.error, r.savedAt, r.fromCache) }
        when (key) {
            ReportKeys.FEES -> sixMonths(today).let { (from, to) -> collect(key, feeMonths, repo.report(key, from, to).read { monthAmounts(it, today) }) }
            // Two weeks hold five school days also when there was a holiday.
            ReportKeys.ATTENDANCE -> collect(key, attendanceDays, repo.report(key, Formats.addDays(today, -13), today).read(::dayPercents))
            ReportKeys.CLASSES -> collect(key, averages, repo.report(key).read(::classAverages))
        }
    }

    /* ---------------- Results (Phase 4) */

    val results = MutableStateFlow(ResultsState())

    fun openResults(examId: Long?, classId: Long? = null) {
        // Only the last thing asked for counts: the class tapped before, or an exam that was left, must not come up late.
        jobs["results"]?.cancel()
        if (examId == null) { results.value = ResultsState(); return }
        results.value = results.value.let { if (it.examId == examId) it.copy(loading = true, error = null, classId = classId) else ResultsState(examId, loading = true, classId = classId) }
        jobs["results"] = viewModelScope.launch {
            repo.examResults(examId, classId)
                .onSuccess { p -> results.value = results.value.copy(page = p, loading = false) }
                .onFailure { e -> results.value = results.value.copy(loading = false, error = e.message) }
        }
    }

    fun askResults(action: String?) { results.value = results.value.copy(confirm = action) }

    /** "calculate", "publish" or "unpublish": the website's own action (same checks and locks). */
    fun resultsAction(action: String) {
        val s = results.value
        val id = s.examId ?: return
        if (s.busy) return
        results.value = s.copy(busy = true, confirm = null, error = null)
        viewModelScope.launch {
            val r = when (action) {
                "calculate" -> repo.calculateResults(id)
                else -> repo.publishResults(id, action == "publish")
            }
            // The person may have gone back meanwhile: the exam does not open again, the message tells how it went.
            val here = results.value.examId == id
            r.onSuccess { m ->
                tell(m.message)
                if (here) { results.value = results.value.copy(busy = false); openResults(id, results.value.page?.classId) }
                loadAdminExams()
            }.onFailure { e ->
                val why = (e as? store.taleemerp.core.network.ApiError.Validation)?.fields?.values?.firstOrNull() ?: e.message
                if (here) results.value = results.value.copy(busy = false, error = why) else tell(why, ok = false)
            }
        }
    }

    fun openReport(key: String?) {
        reportKey.value = key
        jobs["report"]?.cancel()
        if (key == null) { report.value = ReportUi(); return }
        // The table is worked out on a background thread and shown together with the data it belongs to.
        jobs["report"] = viewModelScope.launch {
            repo.report(key).map { r -> ReportUi(r, r.data?.let(::reportTable)) }.flowOn(Dispatchers.Default).collect { report.value = it }
        }
    }
}
