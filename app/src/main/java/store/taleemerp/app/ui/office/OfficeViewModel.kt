package store.taleemerp.app.ui.office

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.net.URLEncoder
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import store.taleemerp.app.ui.parent.plusNew
import store.taleemerp.app.ui.school.Saving
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.data.PortalRepository
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.util.Formats

@Immutable
data class SubjectForm(val id: Long? = null, val name: String = "", val code: String = "", val type: String = "theory", val optional: Boolean = false, val errors: Map<String, String> = emptyMap(), val save: Saving = Saving())

@Immutable
data class InvoicesState(
    val search: String = "", val status: Int = 0, val classId: Long? = null,
    val page: InvoicesPage? = null, val rows: List<InvoiceRow> = emptyList(), val loading: Boolean = false, val error: String? = null,
) {
    companion object { val STATUSES = listOf("open", "overdue", "paid") }
}

@Immutable
data class GenerateState(
    val page: GeneratePage? = null, val loading: Boolean = false, val error: String? = null,
    val period: String = "", val classId: Long? = null, val dueDate: String = "", val errors: Map<String, String> = emptyMap(), val save: Saving = Saving(),
    val run: FeeRun? = null, val message: String? = null,
)

@Immutable
data class SmsState(
    val page: ComposePage? = null, val loading: Boolean = false, val error: String? = null,
    val to: String = "parents", val classes: Set<Long> = emptySet(), val body: String = "",
    val preview: SmsPreview? = null, val save: Saving = Saving(),
)

@Immutable
data class PasswordsState(val list: List<PasswordRequest>? = null, val loading: Boolean = false, val error: String? = null, val busy: Set<Long> = emptySet(), val made: Credentials? = null)

/**
 * Office pages that used to open on the website: subjects, timetable, invoices, generate fees, SMS and
 * password requests. The website's own pages answer and check everything; here it is only shown and asked.
 */
class OfficeViewModel(private val portal: PortalRepository, private val writer: ApiWriter) : ViewModel() {
    val notice = MutableStateFlow<Told?>(null)
    private val jobs = mutableMapOf<String, Job>()

    private fun <T> collect(name: String, target: MutableStateFlow<Resource<T>>, flow: Flow<Resource<T>>) {
        jobs[name]?.cancel()
        jobs[name] = viewModelScope.launch { flow.collect { target.value = it } }
    }

    private fun tell(message: String?, ok: Boolean = true) { message?.let { notice.value = Told(it, ok) } }

    private fun fields(e: Throwable): Map<String, String> = (e as? ApiError.Validation)?.fields.orEmpty()

    /* ------------------------------------------------------------ Subjects */

    val subjects = MutableStateFlow(Resource<SubjectsPage>())
    val subject = MutableStateFlow<SubjectForm?>(null)

    fun loadSubjects() = collect("subjects", subjects, portal.load("$API/subjects", SubjectsPage.serializer()))

    fun openSubject(s: Subject?) { subject.value = if (s == null) SubjectForm() else SubjectForm(s.id, s.name, s.code, s.type, s.isOptional) }
    fun closeSubject() { if (subject.value?.save?.busy != true) subject.value = null }
    fun editSubject(change: (SubjectForm) -> SubjectForm) { subject.value?.takeUnless { it.save.busy }?.let { subject.value = change(it).copy(save = Saving()) } }

    fun saveSubject() {
        val f = subject.value?.takeUnless { it.save.busy } ?: return
        val local = buildMap {
            if (f.name.isBlank()) put("name", "Write the subject's name.")
            if (f.code.isBlank()) put("code", "Write a short code, e.g. ENG.")
        }
        if (local.isNotEmpty()) { subject.value = f.copy(errors = local); return }
        val body = buildJsonObject { put("name", f.name.trim()); put("code", f.code.trim()); put("type", f.type); put("is_optional", f.optional) }
        sendSubject(f, if (f.id == null) "POST" else "PUT", body)
    }

    fun deleteSubject() { subject.value?.takeUnless { it.save.busy || it.id == null }?.let { sendSubject(it, "DELETE", null) } }

    private fun sendSubject(f: SubjectForm, method: String, body: JsonObject?) {
        subject.value = f.copy(errors = emptyMap(), save = f.save.copy(busy = true, error = null))
        viewModelScope.launch {
            writer.json(method, "$API/subjects" + (f.id?.let { "/$it" } ?: ""), body, Done.serializer(), f.save.key)
                .onSuccess { subject.value = null; tell(it.message ?: "Saved."); loadSubjects() }
                .onFailure { e ->
                    val at = fields(e).filterKeys { it == "name" || it == "code" }
                    subject.value = subject.value?.copy(errors = at, save = f.save.copy(busy = false, error = if (at.isEmpty()) e.message else null))
                }
        }
    }

    /* ------------------------------------------------------------ Timetable */

    val timetable = MutableStateFlow(Resource<TimetablePage>())
    private var chosen = ""

    /** Of a class ([section]) or a teacher; without either, the one that was open. */
    fun loadTimetable(section: Long? = null, teacher: Long? = null) {
        if (section != null) chosen = "?section=$section" else if (teacher != null) chosen = "?teacher=$teacher"
        val old = timetable.value.data
        jobs["timetable"]?.cancel()
        jobs["timetable"] = viewModelScope.launch {
            // The list of classes stays on the screen while the next timetable comes.
            portal.load("$API/timetable$chosen", TimetablePage.serializer()).collect { r -> timetable.value = if (r.data == null && r.loading) r.copy(data = old) else r }
        }
    }

    /* ------------------------------------------------------------ Invoices (money: always asked fresh) */

    val invoices = MutableStateFlow(InvoicesState())
    val invoice = MutableStateFlow<InvoiceRow?>(null)
    val invoicePage = MutableStateFlow(Resource<InvoicePage>())

    fun filterInvoices(search: String? = null, status: Int? = null, classId: Long? = invoices.value.classId) {
        val s = invoices.value
        invoices.value = s.copy(search = search ?: s.search, status = status ?: s.status, classId = classId)
        loadInvoices(wait = if (search != null) 350 else 0)
    }

    fun loadInvoices(more: Boolean = false, wait: Long = 0) {
        val s = invoices.value
        if (more && (s.loading || s.page == null)) return
        jobs["invoices"]?.cancel()
        jobs["invoices"] = viewModelScope.launch {
            delay(wait)
            invoices.value = invoices.value.copy(loading = true, error = null)
            val page = if (more) (s.page?.items?.currentPage ?: 0) + 1 else 1
            val q = listOfNotNull(
                "status=" + InvoicesState.STATUSES[s.status], s.search.trim().takeIf { it.isNotEmpty() }?.let { "search=" + URLEncoder.encode(it, "UTF-8") },
                s.classId?.let { "class=$it" }, "page=$page",
            ).joinToString("&")
            writer.json("GET", "$API/fees/invoices?$q", null, InvoicesPage.serializer())
                .onSuccess { p -> invoices.value = invoices.value.copy(page = p, rows = if (more) invoices.value.rows.plusNew(p.items.data) { it.id } else p.items.data, loading = false) }
                .onFailure { e -> invoices.value = invoices.value.copy(loading = false, error = e.message) }
        }
    }

    fun openInvoice(row: InvoiceRow?) {
        jobs["invoice"]?.cancel()
        invoice.value = row
        invoicePage.value = Resource(loading = true)
        if (row == null) return
        jobs["invoice"] = viewModelScope.launch {
            writer.json("GET", "$API/fees/invoices/${row.id}", null, InvoicePage.serializer())
                .onSuccess { invoicePage.value = Resource(it) }.onFailure { invoicePage.value = Resource(error = it.message) }
        }
    }

    /* ------------------------------------------------------------ Generate fees */

    val generate = MutableStateFlow(GenerateState())

    fun openGenerate() {
        if (generate.value.save.busy || generate.value.run?.finished == false) return
        generate.value = generate.value.copy(loading = true, error = null, run = null, message = null)
        jobs["generate"]?.cancel()
        jobs["generate"] = viewModelScope.launch {
            writer.json("GET", "$API/fees/generate", null, GeneratePage.serializer())
                .onSuccess { p -> generate.value.let { g -> generate.value = g.copy(page = p, loading = false, period = g.period.ifBlank { p.defaults.period }, dueDate = g.dueDate.ifBlank { p.defaults.dueDate }) } }
                .onFailure { e -> generate.value = generate.value.copy(loading = false, error = e.message) }
        }
    }

    fun editGenerate(change: (GenerateState) -> GenerateState) {
        val g = generate.value
        if (!g.save.busy) generate.value = change(g).copy(errors = emptyMap(), save = Saving(), run = null, message = null)
    }

    /** Another month; the due date goes with it, but is never in the past. */
    fun shiftGenerate(by: Int) = editGenerate { g ->
        val next = Formats.shiftMonth(g.period, by)
        g.copy(period = next, dueDate = maxOf(next + "-" + (g.dueDate.takeLast(2).toIntOrNull() ?: 10).coerceAtMost(28).toString().padStart(2, '0'), Formats.today()))
    }

    fun makeFees() {
        val g = generate.value
        if (g.save.busy || g.page == null) return
        generate.value = g.copy(errors = emptyMap(), save = g.save.copy(busy = true, error = null), run = null, message = null)
        jobs["run"]?.cancel()
        jobs["run"] = viewModelScope.launch {
            val body = buildJsonObject {
                put("kind", "monthly"); put("period", g.period)
                put("scope", if (g.classId == null) "all" else "class"); g.classId?.let { put("class_id", it) }
                put("issue_date", Formats.today()); put("due_date", g.dueDate)
            }
            writer.json("POST", "$API/fees/generate", body, GenerateAnswer.serializer(), g.save.key)
                .onSuccess { a -> generate.value = generate.value.copy(save = Saving(), run = a.run, message = a.message); follow(a.run) }
                .onFailure { e -> generate.value = generate.value.copy(errors = fields(e), save = g.save.copy(busy = false, error = e.message)) }
        }
    }

    /** A big school's fees are made one after the other by the website: how far it is. */
    private suspend fun follow(first: FeeRun) {
        var run = first
        var failures = 0
        while (!run.finished && failures < 20) {
            delay(2_500)
            writer.json("GET", "$API/fees/generate/runs/${run.id}", null, FeeRun.serializer()).onSuccess { run = it; failures = 0 }.onFailure { failures++ }
            if (generate.value.run?.id != run.id) return
            generate.value = generate.value.copy(run = run)
        }
    }

    /* ------------------------------------------------------------ SMS to many */

    val sms = MutableStateFlow(SmsState())

    fun openSms() {
        val s = sms.value
        sms.value = s.copy(loading = s.page == null, error = null)
        jobs["sms"]?.cancel()
        jobs["sms"] = viewModelScope.launch {
            writer.json("GET", "$API/messages/compose", null, ComposePage.serializer())
                .onSuccess { sms.value = sms.value.copy(page = it, loading = false) }.onFailure { sms.value = sms.value.copy(loading = false, error = it.message) }
        }
    }

    /** Other words or other people are another message: it is counted again before it can be sent. */
    fun editSms(change: (SmsState) -> SmsState) { val s = sms.value; if (!s.save.busy) sms.value = change(s).copy(preview = null, save = Saving()) }

    private fun message(s: SmsState) = buildJsonObject {
        put("audience", buildJsonObject {
            put("type", s.to)
            if (s.to != "staff") put("class_ids", JsonArray(s.classes.map { JsonPrimitive(it) }))
            put("one_per_phone", true)
        })
        put("body", s.body.trim())
        put("channel", "sms")
    }

    /** Counts first: how many people, how many SMS, and what the first one will read. */
    fun checkSms() = ask("preview") { s -> writer.json("POST", "$API/messages/preview", message(s), SmsPreview.serializer()).map { p -> { sms.value = sms.value.copy(preview = p, save = s.save.copy(busy = false)) } } }

    fun sendSms() = ask("send") { s ->
        writer.json("POST", "$API/messages/send", message(s), Done.serializer(), s.save.key).map { d -> { sms.value = SmsState(page = s.page, to = s.to); tell(d.message ?: "SMS queued.") } }
    }

    private fun ask(name: String, call: suspend (SmsState) -> Result<() -> Unit>) {
        val s = sms.value
        if (s.save.busy) return
        if (s.body.isBlank()) { sms.value = s.copy(save = s.save.copy(error = "Write the message.")); return }
        sms.value = s.copy(save = s.save.copy(busy = true, error = null))
        jobs["sms-$name"] = viewModelScope.launch { call(s).onSuccess { it() }.onFailure { e -> sms.value = sms.value.copy(save = s.save.copy(busy = false, error = e.message)) } }
    }

    fun closeSmsPreview() { val s = sms.value; if (!s.save.busy) sms.value = s.copy(preview = null) }

    /* ------------------------------------------------------------ Password requests (never kept on the phone) */

    val passwords = MutableStateFlow(PasswordsState())

    fun loadPasswords() {
        passwords.value = passwords.value.copy(loading = true, error = null)
        jobs["passwords"]?.cancel()
        jobs["passwords"] = viewModelScope.launch {
            writer.json("GET", "$API/password-requests", null, PasswordRequestsPage.serializer())
                .onSuccess { passwords.value = passwords.value.copy(list = it.requests, loading = false) }.onFailure { passwords.value = passwords.value.copy(loading = false, error = it.message) }
        }
    }

    /** No Idempotency-Key and so no second try by itself: the school would have to keep the password to repeat its answer. */
    fun newPassword(id: Long) = answer(id) {
        writer.json("POST", "$API/password-requests/$id", null, CredentialsAnswer.serializer()).map { a -> { passwords.value = passwords.value.copy(made = a.credentials) } }
    }

    fun dismissRequest(id: Long) = answer(id) { writer.json("DELETE", "$API/password-requests/$id", null, Done.serializer()).map { d -> { tell(d.message ?: "Removed from the list.") } } }

    private fun answer(id: Long, ask: suspend () -> Result<() -> Unit>) {
        if (id in passwords.value.busy) return
        passwords.value = passwords.value.copy(busy = passwords.value.busy + id)
        viewModelScope.launch {
            val r = ask()
            passwords.value = passwords.value.copy(busy = passwords.value.busy - id)
            r.onSuccess { it(); passwords.value = passwords.value.copy(list = passwords.value.list?.filterNot { p -> p.id == id }) }.onFailure { tell(it.message, ok = false) }
            loadPasswords()
        }
    }

    fun forgetPassword() { passwords.value = passwords.value.copy(made = null) }

    override fun onCleared() { forgetPassword() }

    private companion object { const val API = "api/v1/admin" }
}
