package store.taleemerp.app.ui.admin

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import store.taleemerp.app.AttachmentOpener
import store.taleemerp.app.TeacherFiles
import store.taleemerp.app.ui.parent.plusNew
import store.taleemerp.core.data.AdminRepository
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.designsystem.KEY_DELETE
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.CollectPage
import store.taleemerp.core.network.CollectedReceipt
import store.taleemerp.core.network.ExpenseRow
import store.taleemerp.core.network.ExpensesPage
import store.taleemerp.core.network.FeeSearchStudent
import store.taleemerp.core.network.OpenFeeInvoice
import store.taleemerp.core.network.PaymentRow
import store.taleemerp.core.network.PaymentsPage
import store.taleemerp.core.util.Formats

private fun newMoneyKey(p: String) = p + "-" + java.util.UUID.randomUUID().toString().replace("-", "").take(24)

/** Methods where the website asks for a transaction ID / cheque number. */
val METHODS_WITH_REFERENCE = setOf("bank", "jazzcash", "easypaisa", "cheque", "online")

/** "Bank transfer / deposit" is too long to choose from. */
internal fun shortMethod(key: String, label: String) = if (key == "bank") "Bank" else label

/** Turns typed money ("2,500", "2500.5") into a number; blank is 0. */
fun money(text: String): Double = text.replace(",", "").trim().toDoubleOrNull() ?: 0.0

internal fun amountText(v: Double): String = if (v % 1.0 == 0.0) v.toLong().toString() else "%.2f".format(java.util.Locale.ENGLISH, v)

/** Whole paisa: adding amounts with decimals must not leave 0.0000001 behind. */
private fun paisa(v: Double): Long = Math.round(v * 100)

/**
 * Spreads the [total] that was typed over the open [invoices], the oldest first, as the office does
 * by hand. Discounts that were typed count as paid. Returns the lines and what is left over: more
 * than is due.
 */
fun spread(total: Double, invoices: List<OpenFeeInvoice>, lines: Map<Long, LineInput>): Pair<Map<Long, LineInput>, Double> {
    var left = paisa(total)
    val out = lines.toMutableMap()
    invoices.sortedWith(compareBy({ it.dueDate ?: "9999" }, { it.id })).forEach { inv ->
        val was = lines[inv.id] ?: LineInput("")
        val part = minOf(left, (paisa(inv.balance) - paisa(money(was.discount))).coerceAtLeast(0))
        left -= part
        out[inv.id] = was.copy(amount = if (part > 0) amountText(part / 100.0) else "")
    }
    return out to left / 100.0
}

/** What the typed amount becomes when [key] is pressed. [typed] is null while the amount still comes from the dues: then the first digit starts a new one. */
fun pressed(key: String, typed: String?, total: Double): String {
    val now = typed ?: if (key == KEY_DELETE && total > 0) amountText(total) else ""
    val next = when (key) {
        KEY_DELETE -> now.dropLast(1).trimEnd('.')
        "000" -> if (money(now) > 0) now + key else now
        else -> if (now == "0") key else now + key
    }
    return if (next.substringBefore('.').length > 7) now else next
}

/* ================================================================== State */

@Immutable
data class LineInput(val amount: String, val discount: String = "")

@Immutable
data class CollectState(
    val query: String = "",
    val results: List<FeeSearchStudent> = emptyList(),
    val searching: Boolean = false,
    val home: CollectPage? = null,
    val studentId: Long? = null,
    val page: CollectPage? = null,
    val loading: Boolean = false,
    val loadError: String? = null,
    val lines: Map<Long, LineInput> = emptyMap(),
    val method: String = "cash",
    val reference: String = "",
    val paidOn: String = Formats.today(),
    val note: String = "",
    val discountReason: String = "",
    val showDiscount: Boolean = false,
    val busy: Boolean = false,
    val errors: Map<String, String> = emptyMap(),
    val error: String? = null,
    val done: CollectedReceipt? = null,
    val doneStudentId: Long? = null,
    val key: String = newMoneyKey("collect"),
    /** Opened for one student from another screen: there is no search under it to go back to. */
    val direct: Boolean = false,
    /** The amount as it is typed on the number keys; null while it comes from the dues or the invoices. */
    val typed: String? = null,
    /** What was typed beyond everything that is due. */
    val over: Double = 0.0,
    /** Children of the family this payment is not for. */
    val without: Set<Long> = emptySet(),
    /** A payment that was sent without an answer: it may have arrived. */
    val unsure: List<Any?>? = null,
    val doneMethod: String? = null,
    val doneReference: String? = null,
) {
    val total: Double get() = lines.values.sumOf { money(it.amount) } + over
    val discount: Double get() = lines.values.sumOf { money(it.discount) }
    /** All open invoices of the family, and those of the children this payment is for. */
    val invoices: List<OpenFeeInvoice> get() = page?.family.orEmpty().flatMap { it.invoices }
    val chosen: List<OpenFeeInvoice> get() = page?.family.orEmpty().filter { it.id !in without }.flatMap { it.invoices }
    val due: Double get() = chosen.sumOf { it.balance }

    /** What is sent; two payments with the same content may share a key, others never. */
    internal fun content(): List<Any?> = listOf(studentId, lines.mapValues { money(it.value.amount) to money(it.value.discount) }.filterValues { it.first > 0 || it.second > 0 }, method, reference.trim(), paidOn, note.trim(), discountReason.trim())
}

@Immutable
data class ReceiptsState(
    val search: String = "",
    val range: Int = 0, // 0 today, 1 this month
    val page: PaymentsPage? = null,
    val rows: List<PaymentRow> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val reversing: PaymentRow? = null,
    val reverseError: String? = null,
    val busy: Boolean = false,
)

@Immutable
data class ExpenseDraft(
    val categoryId: Long? = null,
    val amount: String = "",
    val spentOn: String = Formats.today(),
    val method: String = "cash",
    val payee: String = "",
    val description: String = "",
    val bill: ApiWriter.Upload? = null,
    val errors: Map<String, String> = emptyMap(),
    val error: String? = null,
    val busy: Boolean = false,
    val key: String = newMoneyKey("expense"),
)

@Immutable
data class ExpensesState(
    val range: Int = 0, // 0 this month, 1 last month
    val page: ExpensesPage? = null,
    val rows: List<ExpenseRow> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val adding: ExpenseDraft? = null,
    val rejecting: ExpenseRow? = null,
    val message: String? = null,
)

/** What the fee screens can ask for (FeesController does it; screenshots use a stand-in). */
interface FeeActions {
    fun search(q: String) {}
    fun pick(studentId: Long) {}
    fun changeStudent() {}
    fun edit(change: (CollectState) -> CollectState) {}
    fun line(id: Long, amount: String? = null, discount: String? = null) {}
    /** A key of the number keys: types the whole amount, which pays the oldest invoices first. */
    fun key(key: String) {}
    /** Leaves a child of the family out of this payment, or takes it in again. */
    fun child(id: Long) {}
    fun receive() {}
    fun collectAnother() {}
    fun openReceipt(group: String, url: String?) {}
    fun shareReceipt(group: String, url: String?, text: String? = null) {}
    fun remind(studentId: Long, open: (String) -> Unit) {}
    fun loadReceipts(more: Boolean = false) {}
    fun receiptFilter(search: String? = null, range: Int? = null) {}
    fun askReverse(row: PaymentRow?) {}
    fun reverse(reason: String) {}
    fun loadExpenses(more: Boolean = false, range: Int? = null) {}
    fun startExpense() {}
    fun cancelExpense() {}
    fun editExpense(change: (ExpenseDraft) -> ExpenseDraft) {}
    fun billFromGallery(uri: android.net.Uri) {}
    fun billFromCamera(file: java.io.File) {}
    fun billCameraTarget(): Pair<java.io.File, android.net.Uri>? = null
    fun saveExpense() {}
    fun askReject(row: ExpenseRow?) {}
    fun decide(row: ExpenseRow, approve: Boolean, reason: String? = null) {}
}

/**
 * Fees and expenses from the app. Everything is saved by the website's own fee code (receipt
 * numbers, discount permission, "more than due", approvals); money screens always ask the school
 * fresh, never from an old copy.
 */
class FeesController(
    private val scope: CoroutineScope,
    private val repo: AdminRepository,
    private val opener: AttachmentOpener?,
    private val files: TeacherFiles?,
) : FeeActions {
    val collect = MutableStateFlow(CollectState())
    val receipts = MutableStateFlow(ReceiptsState())
    val expenses = MutableStateFlow(ExpensesState())
    /** What to tell in the message capsule. */
    val told = MutableStateFlow<Told?>(null)
    private fun failed(message: String?) = message?.let { Told(it, ok = false) }
    private var searchJob: Job? = null

    /* ---------------------------------------------------------- Collect */

    /** The Collect fee screen is open. When it is not, the answer to a payment is told as a message. */
    var collectShown = false

    fun openCollect(studentId: Long? = null) {
        if (collect.value.busy) return // the payment that is being sent comes first
        if (collect.value.done != null) collect.value = CollectState()
        if (studentId != null) load(studentId, direct = true)
        else if (collect.value.studentId == null) scope.launch {
            repo.collectPage(null).onSuccess { p -> collect.value = collect.value.copy(home = p) }
        }
    }

    override fun search(q: String) {
        collect.value = collect.value.copy(query = q)
        searchJob?.cancel()
        if (q.trim().length < 2) { collect.value = collect.value.copy(results = emptyList(), searching = false); return }
        searchJob = scope.launch {
            delay(300)
            collect.value = collect.value.copy(searching = true)
            repo.feeSearch(q.trim())
                .onSuccess { r -> collect.value = collect.value.copy(results = r.students, searching = false) }
                .onFailure { e -> collect.value = collect.value.copy(searching = false, error = e.message) }
        }
    }

    override fun pick(studentId: Long) = load(studentId, direct = collect.value.direct && collect.value.studentId == studentId)

    /**
     * A student's dues, always fresh from the school. It is a new payment, so it gets a new key: the
     * school answers a key it knows with the receipt it gave before, whatever is in the request.
     */
    private fun load(studentId: Long, direct: Boolean, error: String? = null) {
        val s = collect.value
        if (s.busy) return
        collect.value = CollectState(query = s.query, results = s.results, home = s.home, studentId = studentId, loading = true, direct = direct, method = s.method.takeIf { s.studentId == studentId } ?: "cash", error = error)
        scope.launch {
            val answer = repo.collectPage(studentId)
            if (collect.value.studentId != studentId) return@launch // another student was chosen meanwhile
            answer
                .onSuccess { p ->
                    // Every open invoice starts filled with what is due; change or clear any of them.
                    val lines = p.family.flatMap { it.invoices }.associate { it.id to LineInput(amountText(it.balance)) }
                    collect.value = collect.value.copy(page = p, loading = false, lines = lines, paidOn = p.today ?: collect.value.paidOn)
                }
                .onFailure { e -> collect.value = collect.value.copy(loading = false, loadError = e.message) }
        }
    }

    override fun changeStudent() { if (!collect.value.busy) collect.value = CollectState(home = collect.value.home, query = collect.value.query, results = collect.value.results) }

    override fun edit(change: (CollectState) -> CollectState) { if (!collect.value.busy) collect.value = change(collect.value).copy(error = null) }

    override fun line(id: Long, amount: String?, discount: String?) = edit { s ->
        val clean = { t: String -> t.filter { it.isDigit() || it == '.' }.take(9) }
        val cur = s.lines[id] ?: LineInput("")
        val new = cur.copy(amount = amount?.let(clean) ?: cur.amount, discount = discount?.let(clean) ?: cur.discount)
        val child = s.page?.family.orEmpty().firstOrNull { c -> c.invoices.any { it.id == id } }?.id
        // The person now says invoice by invoice what is paid: that counts, not the amount typed before.
        s.copy(lines = s.lines + (id to new), errors = s.errors - "lines.$id", typed = null, over = 0.0, without = if (child != null && money(new.amount) > 0) s.without - child else s.without)
    }

    override fun key(key: String) = edit { s ->
        val typed = pressed(key, s.typed, s.total)
        val (lines, over) = spread(money(typed), s.chosen, s.lines)
        s.copy(lines = lines, over = over, typed = typed, errors = s.errors.filterKeys { !it.startsWith("lines") })
    }

    override fun child(id: Long) = edit { s ->
        val child = s.page?.family.orEmpty().firstOrNull { it.id == id } ?: return@edit s
        val out = id !in s.without
        if (out && s.page!!.family.none { it.id != id && it.id !in s.without && it.invoices.isNotEmpty() }) return@edit s // somebody must be left
        val lines = s.lines + child.invoices.associate { it.id to (if (out) LineInput("") else LineInput(amountText(it.balance))) }
        s.copy(lines = lines, without = if (out) s.without + id else s.without - id, typed = null, over = 0.0, errors = s.errors.filterKeys { !it.startsWith("lines") })
    }

    override fun receive() {
        val s = collect.value
        if (s.busy || s.done != null) return
        val lines = s.lines.mapValues { (_, l) -> money(l.amount) to money(l.discount) }.filter { (_, v) -> v.first > 0 || v.second > 0 }
        val local = buildMap {
            if (lines.isEmpty()) put("lines", "Enter the amount received for at least one invoice.")
            if (s.over > 0) put("lines", "This is ${Formats.money(s.over)} more than is due.")
            s.invoices.forEach { inv -> lines[inv.id]?.let { (a, d) -> if (paisa(a) + paisa(d) > paisa(inv.balance)) put("lines.${inv.id}", "Only ${Formats.money(inv.balance)} is due.") } }
            if (s.method in METHODS_WITH_REFERENCE && s.reference.isBlank()) put("reference", "Enter the transaction ID / cheque number.")
            if (s.discount > 0 && s.discountReason.isBlank()) put("discount_reason", "Give a reason for the discount.")
        }
        if (local.isNotEmpty()) { collect.value = s.copy(errors = local, error = local["lines"] ?: local.values.singleOrNull() ?: "Please check the marked fields."); return }
        val content = s.content()
        collect.value = s.copy(busy = true, errors = emptyMap(), error = null)
        scope.launch {
            // The payment before this one got no answer and this one is different. Under the same key the
            // school would only repeat its old answer; under a new one the money might count twice. So
            // first look whether that one has arrived.
            val changed = s.unsure != null && s.unsure != content
            if (changed) {
                val now = repo.collectPage(s.studentId).getOrElse { e -> collect.value = collect.value.copy(busy = false, error = e.message); return@launch }
                if (now.family.flatMap { it.invoices }.associate { it.id to paisa(it.balance) } != s.invoices.associate { it.id to paisa(it.balance) }) {
                    collect.value = collect.value.copy(busy = false)
                    load(s.studentId!!, s.direct, "What is due has changed, so your last payment has probably arrived. Look in Receipts first. This is what is due now.")
                    return@launch
                }
            }
            val key = if (changed) newMoneyKey("collect") else s.key
            collect.value = collect.value.copy(key = key)
            repo.collect(lines, s.paidOn, s.method, s.reference, s.note, s.discountReason.takeIf { s.discount > 0 }, key)
                .onSuccess { r ->
                    if (collectShown || r.receipt == null) collect.value = collect.value.copy(busy = false, unsure = null, done = r.receipt, doneStudentId = s.studentId, doneMethod = s.page?.methods?.get(s.method) ?: s.method, doneReference = s.reference.trim().ifBlank { null }, key = newMoneyKey("collect"))
                    else {
                        collect.value = CollectState()
                        told.value = Told(Formats.money(r.receipt!!.amount) + " received" + (r.receipt?.student?.let { " from $it" } ?: "") + ". Receipt ${r.receipt!!.group}.")
                    }
                }
                .onFailure { e ->
                    val v = e as? ApiError.Validation
                    val unsure = e is ApiError.Offline || e is ApiError.Timeout || e is ApiError.Server || e is ApiError.Unknown
                    val text = when {
                        unsure -> "${e.message} We can't tell whether the payment arrived. Send it again as it is: the school counts it only once."
                        v != null -> v.fields["lines"] ?: if (v.fields.isEmpty()) v.message else "Please check the marked fields."
                        else -> e.message
                    }
                    collect.value = collect.value.copy(busy = false, errors = v?.fields.orEmpty(), error = text, unsure = if (unsure) content else null)
                    if (!collectShown) told.value = failed("The payment of ${Formats.money(s.total)} is not confirmed. Open Collect fee.")
                }
        }
    }

    override fun collectAnother() { collect.value = CollectState(); scope.launch { repo.collectPage(null).onSuccess { p -> collect.value = collect.value.copy(home = p) } } }

    /* ---------------------------------------------------------- Receipt PDF */

    private fun receiptFile(group: String, url: String) = Attachment("Receipt $group.pdf", url, "application/pdf")

    override fun openReceipt(group: String, url: String?) {
        val o = opener ?: return
        if (url == null) return
        scope.launch { o.open(receiptFile(group, url), fresh = true).onFailure { told.value = failed(it.message) } }
    }

    override fun shareReceipt(group: String, url: String?, text: String?) {
        val o = opener ?: return
        if (url == null) return
        scope.launch { o.share(receiptFile(group, url), text).onFailure { told.value = failed(it.message) } }
    }

    /** WhatsApp message to the parent with what is still due (the school's own message template). */
    override fun remind(studentId: Long, open: (String) -> Unit) { scope.launch {
        repo.feeReminder(studentId).onSuccess { r -> r.whatsapp?.let(open) ?: run { told.value = failed("No parent mobile number saved for this student.") } }
            .onFailure { told.value = failed(it.message) }
    } }

    /* ---------------------------------------------------------- Receipts list */

    private fun range(r: Int): Pair<String, String> = Formats.today().let { t -> (if (r == 0) t else t.take(7) + "-01") to t }

    private var receiptsJob: Job? = null
    override fun loadReceipts(more: Boolean) {
        val s = receipts.value
        if (s.loading) return
        receiptsJob?.cancel() // an answer for the old search must not land in the new list
        val next = if (more) (s.page?.items?.currentPage ?: 0) + 1 else 1
        receipts.value = s.copy(loading = true, error = null)
        receiptsJob = scope.launch {
            val (from, to) = range(s.range)
            repo.payments(s.search, from, to, next)
                .onSuccess { p -> receipts.value = receipts.value.copy(page = p, rows = if (more) receipts.value.rows.plusNew(p.items.data) { it.id } else p.items.data, loading = false) }
                .onFailure { e -> receipts.value = receipts.value.copy(loading = false, error = e.message) }
        }
    }

    private var receiptSearch: Job? = null
    override fun receiptFilter(search: String?, range: Int?) {
        receipts.value = receipts.value.copy(search = search ?: receipts.value.search, range = range ?: receipts.value.range)
        receiptSearch?.cancel()
        receiptSearch = scope.launch { if (search != null) delay(350); receipts.value = receipts.value.copy(loading = false); loadReceipts() }
    }

    override fun askReverse(row: PaymentRow?) { receipts.value = receipts.value.copy(reversing = row, reverseError = null) }

    override fun reverse(reason: String) {
        val row = receipts.value.reversing ?: return
        if (reason.trim().length < 5) { receipts.value = receipts.value.copy(reverseError = "Write a short reason (at least 5 letters)."); return }
        receipts.value = receipts.value.copy(busy = true)
        scope.launch {
            repo.reverseReceipt(row.receiptGroup, reason, newMoneyKey("reverse"))
                .onSuccess { r -> receipts.value = receipts.value.copy(busy = false, reversing = null); told.value = r.message?.let { Told(it) }; loadReceipts() }
                .onFailure { e -> receipts.value = receipts.value.copy(busy = false, reverseError = (e as? ApiError.Validation)?.fields?.values?.firstOrNull() ?: e.message) }
        }
    }

    /* ---------------------------------------------------------- Expenses */

    private fun expenseRange(r: Int): Pair<String, String> = Formats.today().let { t ->
        if (r == 0) t.take(7) + "-01" to t
        else Formats.shiftMonth(t.take(7), -1).let { m -> "$m-01" to Formats.monthEnd(m) }
    }

    private var expensesJob: Job? = null
    override fun loadExpenses(more: Boolean, range: Int?) {
        if (more && expenses.value.loading) return
        expensesJob?.cancel()
        if (range != null) expenses.value = expenses.value.copy(range = range, rows = emptyList(), page = null)
        val s = expenses.value
        val next = if (more) (s.page?.items?.currentPage ?: 0) + 1 else 1
        expenses.value = s.copy(loading = true, error = null)
        expensesJob = scope.launch {
            val (from, to) = expenseRange(s.range)
            repo.expenses(from, to, next)
                .onSuccess { p -> expenses.value = expenses.value.copy(page = p, rows = if (more) expenses.value.rows.plusNew(p.items.data) { it.id } else p.items.data, loading = false) }
                .onFailure { e -> expenses.value = expenses.value.copy(loading = false, error = e.message) }
        }
    }

    override fun startExpense() {
        val cats = expenses.value.page?.categories.orEmpty().filter { it.isActive }
        expenses.value = expenses.value.copy(adding = ExpenseDraft(categoryId = cats.singleOrNull()?.id))
    }

    override fun cancelExpense() { expenses.value.adding?.bill?.let { files?.forget(listOf(it)) }; expenses.value = expenses.value.copy(adding = null) }

    override fun editExpense(change: (ExpenseDraft) -> ExpenseDraft) { expenses.value.adding?.let { expenses.value = expenses.value.copy(adding = change(it).copy(error = null)) } }

    override fun billFromGallery(uri: android.net.Uri) = attachBill { files!!.photo(uri) }
    override fun billFromCamera(file: java.io.File) = attachBill { files!!.cameraPhoto(file) }
    override fun billCameraTarget() = files?.newCameraTarget()

    private fun attachBill(make: suspend () -> ApiWriter.Upload) {
        if (files == null) return
        scope.launch {
            runCatching { make() }
                .onSuccess { up -> expenses.value.adding?.bill?.let { files.forget(listOf(it)) }; editExpense { it.copy(bill = up) } }
                .onFailure { e -> told.value = failed(e.message ?: "This picture could not be used.") }
        }
    }

    override fun saveExpense() {
        val d = expenses.value.adding ?: return
        if (d.busy) return
        val local = buildMap {
            if (d.categoryId == null) put("category_id", "Choose what it was for.")
            if (money(d.amount) < 1) put("amount", "Enter the amount.")
        }
        if (local.isNotEmpty()) { editExpense { it.copy(errors = local) }; return }
        editExpense { it.copy(busy = true, errors = emptyMap()) }
        val fields = mapOf(
            "category_id" to d.categoryId.toString(), "amount" to amountText(money(d.amount)), "spent_on" to d.spentOn, "method" to d.method,
            "payee" to d.payee.trim().ifBlank { null }, "description" to d.description.trim().ifBlank { null },
        )
        scope.launch {
            repo.addExpense(fields, d.bill, d.key)
                .onSuccess { r ->
                    d.bill?.let { files?.forget(listOf(it)) }
                    expenses.value = expenses.value.copy(adding = null)
                    told.value = r.message?.let { Told(it) }
                    loadExpenses()
                }
                .onFailure { e ->
                    val v = e as? ApiError.Validation
                    val unsure = e is ApiError.Offline || e is ApiError.Timeout || e is ApiError.Server
                    editExpense { it.copy(busy = false, errors = v?.fields.orEmpty()) }
                    expenses.value = expenses.value.copy(adding = expenses.value.adding?.copy(error = when {
                        v != null -> "Please check the marked fields."
                        unsure -> "${e.message} Save it again as it is: it is counted only once. To change something, go back and look in the list first."
                        else -> e.message
                    }))
                }
        }
    }

    override fun askReject(row: ExpenseRow?) { expenses.value = expenses.value.copy(rejecting = row) }

    override fun decide(row: ExpenseRow, approve: Boolean, reason: String?) {
        if (!approve && reason.isNullOrBlank()) return
        scope.launch {
            repo.decideExpense(row.id, approve, reason, newMoneyKey("decide"))
                .onSuccess { r -> expenses.value = expenses.value.copy(rejecting = null); told.value = r.message?.let { Told(it) }; loadExpenses() }
                .onFailure { e -> told.value = failed((e as? ApiError.Validation)?.fields?.values?.firstOrNull() ?: e.message) }
        }
    }
}
