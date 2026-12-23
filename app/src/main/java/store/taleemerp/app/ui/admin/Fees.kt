package store.taleemerp.app.ui.admin

import androidx.compose.runtime.Immutable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Wallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import store.taleemerp.app.AttachmentOpener
import store.taleemerp.app.TeacherFiles
import store.taleemerp.app.ui.parent.FullWidthSpacing
import store.taleemerp.app.ui.parent.LoadMoreNearEnd
import store.taleemerp.app.ui.parent.Paging
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.plusNew
import store.taleemerp.app.ui.parent.showMore
import store.taleemerp.app.ui.school.DateButton
import store.taleemerp.core.data.AdminRepository
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.designsystem.ChipRow
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.GroupLabel
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RowDivider
import store.taleemerp.core.designsystem.ScreenHeader
import store.taleemerp.core.designsystem.SearchField
import store.taleemerp.core.designsystem.StickyBar
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextInput
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.Attachment
import store.taleemerp.core.network.CollectPage
import store.taleemerp.core.network.CollectedReceipt
import store.taleemerp.core.network.ExpenseRow
import store.taleemerp.core.network.ExpensesPage
import store.taleemerp.core.network.FeeSearchStudent
import store.taleemerp.core.network.PaymentRow
import store.taleemerp.core.network.PaymentsPage
import store.taleemerp.core.network.WebPage
import store.taleemerp.core.util.Formats
import java.time.LocalDate
import java.time.ZoneId

private fun today(): LocalDate = LocalDate.now(ZoneId.of("Asia/Karachi"))
private fun newMoneyKey(p: String) = p + "-" + java.util.UUID.randomUUID().toString().replace("-", "").take(24)

/** Methods where the website asks for a transaction ID / cheque number. */
val METHODS_WITH_REFERENCE = setOf("bank", "jazzcash", "easypaisa", "cheque", "online")

/** Turns typed money ("2,500", "2500.5") into a number; blank is 0. */
fun money(text: String): Double = text.replace(",", "").trim().toDoubleOrNull() ?: 0.0

private fun amountText(v: Double) = if (v % 1.0 == 0.0) v.toLong().toString() else "%.2f".format(v)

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
    val paidOn: String = today().toString(),
    val note: String = "",
    val discountReason: String = "",
    val showDiscount: Boolean = false,
    val busy: Boolean = false,
    val errors: Map<String, String> = emptyMap(),
    val error: String? = null,
    val done: CollectedReceipt? = null,
    val doneStudentId: Long? = null,
    val key: String = newMoneyKey("collect"),
) {
    val total: Double get() = lines.values.sumOf { money(it.amount) }
    val discount: Double get() = lines.values.sumOf { money(it.discount) }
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
    val spentOn: String = today().toString(),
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
    val toast = MutableStateFlow<String?>(null)
    private var searchJob: Job? = null

    /* ---------------------------------------------------------- Collect */

    fun openCollect(studentId: Long? = null) {
        if (collect.value.done != null) collect.value = CollectState()
        if (studentId != null) pick(studentId)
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

    override fun pick(studentId: Long) {
        collect.value = collect.value.copy(studentId = studentId, loading = true, loadError = null, page = null, lines = emptyMap(), errors = emptyMap(), error = null)
        scope.launch {
            repo.collectPage(studentId)
                .onSuccess { p ->
                    // Every open invoice starts filled with what is due; change or clear any of them.
                    val lines = p.family.flatMap { it.invoices }.associate { it.id to LineInput(amountText(it.balance)) }
                    collect.value = collect.value.copy(page = p, loading = false, lines = lines, paidOn = p.today ?: collect.value.paidOn)
                }
                .onFailure { e -> collect.value = collect.value.copy(loading = false, loadError = e.message) }
        }
    }

    override fun changeStudent() { collect.value = CollectState(home = collect.value.home, query = collect.value.query, results = collect.value.results) }

    override fun edit(change: (CollectState) -> CollectState) { collect.value = change(collect.value).copy(error = null) }

    override fun line(id: Long, amount: String?, discount: String?) {
        val clean = { t: String -> t.filter { it.isDigit() || it == '.' }.take(9) }
        val cur = collect.value.lines[id] ?: LineInput("")
        collect.value = collect.value.copy(lines = collect.value.lines + (id to cur.copy(amount = amount?.let(clean) ?: cur.amount, discount = discount?.let(clean) ?: cur.discount)), errors = collect.value.errors - "lines.$id")
    }

    override fun receive() {
        val s = collect.value
        if (s.busy) return
        val lines = s.lines.mapValues { (_, l) -> money(l.amount) to money(l.discount) }.filter { (_, v) -> v.first > 0 || v.second > 0 }
        val local = buildMap {
            if (lines.isEmpty()) put("lines", "Enter the amount received for at least one invoice.")
            if (s.method in METHODS_WITH_REFERENCE && s.reference.isBlank()) put("reference", "Enter the transaction ID / cheque number.")
            if (s.discount > 0 && s.discountReason.isBlank()) put("discount_reason", "Give a reason for the discount.")
        }
        if (local.isNotEmpty()) { collect.value = s.copy(errors = local, error = local["lines"]); return }
        collect.value = s.copy(busy = true, errors = emptyMap(), error = null)
        scope.launch {
            repo.collect(lines, s.paidOn, s.method, s.reference, s.note, s.discountReason.takeIf { s.discount > 0 }, s.key)
                .onSuccess { r -> collect.value = collect.value.copy(busy = false, done = r.receipt, doneStudentId = s.studentId, key = newMoneyKey("collect")) }
                .onFailure { e ->
                    val v = e as? ApiError.Validation
                    collect.value = collect.value.copy(busy = false, errors = v?.fields.orEmpty(), error = v?.fields?.get("lines") ?: if (v != null) "Please check the marked fields." else e.message)
                }
        }
    }

    override fun collectAnother() { collect.value = CollectState(home = null).also { openCollectHome() } }
    private fun openCollectHome() = scope.launch { repo.collectPage(null).onSuccess { p -> collect.value = collect.value.copy(home = p) } }

    /* ---------------------------------------------------------- Receipt PDF */

    private fun receiptFile(group: String, url: String) = Attachment("Receipt $group.pdf", url, "application/pdf")

    override fun openReceipt(group: String, url: String?) {
        val o = opener ?: return
        if (url == null) return
        scope.launch { o.open(receiptFile(group, url), fresh = true).onFailure { toast.value = it.message } }
    }

    override fun shareReceipt(group: String, url: String?, text: String?) {
        val o = opener ?: return
        if (url == null) return
        scope.launch { o.share(receiptFile(group, url), text).onFailure { toast.value = it.message } }
    }

    /** WhatsApp message to the parent with what is still due (the school's own message template). */
    override fun remind(studentId: Long, open: (String) -> Unit) { scope.launch {
        repo.feeReminder(studentId).onSuccess { r -> r.whatsapp?.let(open) ?: run { toast.value = "No parent mobile number saved for this student." } }
            .onFailure { toast.value = it.message }
    } }

    /* ---------------------------------------------------------- Receipts list */

    private fun range(r: Int): Pair<String, String> = today().let { t -> if (r == 0) t.toString() to t.toString() else t.withDayOfMonth(1).toString() to t.toString() }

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
                .onSuccess { r -> receipts.value = receipts.value.copy(busy = false, reversing = null); toast.value = r.message; loadReceipts() }
                .onFailure { e -> receipts.value = receipts.value.copy(busy = false, reverseError = (e as? ApiError.Validation)?.fields?.values?.firstOrNull() ?: e.message) }
        }
    }

    /* ---------------------------------------------------------- Expenses */

    private fun expenseRange(r: Int): Pair<String, String> = today().let { t ->
        if (r == 0) t.withDayOfMonth(1).toString() to t.toString()
        else t.minusMonths(1).withDayOfMonth(1).let { s -> s.toString() to s.withDayOfMonth(s.lengthOfMonth()).toString() }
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
                .onFailure { e -> toast.value = e.message ?: "This picture could not be used." }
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
                    toast.value = r.message
                    loadExpenses()
                }
                .onFailure { e ->
                    val v = e as? ApiError.Validation
                    editExpense { it.copy(busy = false, errors = v?.fields.orEmpty(), error = if (v != null) "Please check the marked fields." else e.message) }
                }
        }
    }

    override fun askReject(row: ExpenseRow?) { expenses.value = expenses.value.copy(rejecting = row) }

    override fun decide(row: ExpenseRow, approve: Boolean, reason: String?) {
        if (!approve && reason.isNullOrBlank()) return
        scope.launch {
            repo.decideExpense(row.id, approve, reason, newMoneyKey("decide"))
                .onSuccess { r -> expenses.value = expenses.value.copy(rejecting = null); toast.value = r.message; loadExpenses() }
                .onFailure { e -> toast.value = (e as? ApiError.Validation)?.fields?.values?.firstOrNull() ?: e.message }
        }
    }
}

/* ================================================================== Collect fee */

@Composable
fun CollectFeeScreen(
    s: CollectState,
    c: FeeActions,
    onOpenUrl: (String) -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenHeader("Collect fee", s.page?.guardian?.name?.let { "Family of $it" }, onBack = onBack, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        when {
            s.done != null -> Received(s.done, s.doneStudentId, c, onOpenUrl, onBack)
            s.studentId == null -> FindStudent(s, c)
            s.page == null && s.loading -> store.taleemerp.core.designsystem.SkeletonForm(sections = 2)
            s.page == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                EmptyState(Icons.Outlined.Payments, "Couldn't open this student's fees", s.loadError ?: "Check the internet connection.", Modifier.padding(top = 40.dp),
                    action = { PrimaryButton("Try again", { s.studentId?.let(c::pick) }, Modifier.padding(horizontal = 24.dp)) })
            }
            else -> CollectForm(s, s.page, c)
        }
    }
}

private val RANGES = listOf(0, 1)

private fun pagingOf(p: WebPage<*>?, loading: Boolean, error: String?) = Paging(more = p != null && p.currentPage < p.lastPage, loading = loading, failed = error != null)

/** The scrolling part of the money screens (under their own title bar): only the rows on screen are built. */
@Composable
private fun MoneyList(state: LazyListState = rememberLazyListState(), content: LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(horizontal = 16.dp), content = content)
}

/** A white card of rows with a line between them that starts after the left edge. */
private fun <T> LazyListScope.moneyRows(list: List<T>, name: String, id: (T) -> Any?, row: @Composable ColumnScope.(T) -> Unit) =
    cardRows(list, name, id, FullWidthSpacing, padding = PaddingValues(0.dp), between = 0.dp, divider = { RowDivider(Modifier.padding(start = 16.dp)) }, row = row)

@Composable
private fun FindStudent(s: CollectState, c: FeeActions) {
    val col = LocalTaleemColors.current
    val recent = s.home?.recent.orEmpty()
    MoneyList {
        part("search", FullWidthSpacing, gap = 0.dp) {
            SearchField(s.query, c::search, "Name, admission no., father or parent mobile")
            if (s.searching && s.results.isEmpty()) store.taleemerp.core.designsystem.SkeletonList(rows = 4, summary = false, sidePadding = 0.dp)
            if (s.query.trim().length >= 2 && !s.searching && s.results.isEmpty()) Text("No student found for “${s.query.trim()}”.", style = MaterialTheme.typography.bodyMedium, color = col.subtle)
        }
        moneyRows(s.results, "student", { it.id }) { st ->
            Row(Modifier.fillMaxWidth().clickable { c.pick(st.id) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(st.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                    Text(listOfNotNull(st.className, st.admissionNo, st.fatherName?.let { "s/o $it" }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = col.subtle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (st.balance > 0) Text(Formats.money(st.balance), color = col.danger, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold))
                else Text("Paid up", color = col.success, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
            }
        }
        if (s.query.isBlank() && recent.isNotEmpty()) {
            part("recent-title", FullWidthSpacing) { GroupLabel("You received today", Modifier.padding(start = 4.dp, top = 8.dp)) }
            moneyRows(recent, "recent", { it.receiptNo }) { r ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.student ?: "—", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                        Text(listOfNotNull(r.receiptNo, r.at?.let { Formats.ago(Formats.isoMillis(it)) }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = col.subtle)
                    }
                    Text(Formats.money(r.amount), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, textDecoration = if (r.status == "reversed") TextDecoration.LineThrough else null))
                }
            }
        }
        part("end", FullWidthSpacing) { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun CollectForm(s: CollectState, p: CollectPage, c: FeeActions) {
    val col = LocalTaleemColors.current
    val e = s.errors
    val number = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = c::changeStudent, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("← Another student") }
            p.family.forEach { child ->
                GroupLabel(listOfNotNull(child.name, child.className).joinToString(" · "), Modifier.padding(start = 4.dp, top = 4.dp))
                TCard(padding = PaddingValues(14.dp), spacing = 12.dp) {
                    if (child.invoices.isEmpty()) Text("Nothing due. All fees are paid.", style = MaterialTheme.typography.bodyMedium, color = col.success)
                    child.invoices.forEachIndexed { i, inv ->
                        if (i > 0) RowDivider()
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(inv.title ?: inv.invoiceNo ?: "Invoice", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                Text(
                                    "Due " + Formats.money(inv.balance) + (inv.dueDate?.let { " · by " + Formats.date(it) } ?: ""),
                                    style = MaterialTheme.typography.bodySmall, color = if (inv.overdue) col.danger else col.subtle,
                                )
                            }
                            TextInput(s.lines[inv.id]?.amount.orEmpty(), { v -> c.line(inv.id, amount = v) }, "", Modifier.weight(0.9f), prefix = "Rs", error = e["lines.${inv.id}"], keyboardOptions = number)
                        }
                        if (s.showDiscount) {
                            TextInput(s.lines[inv.id]?.discount.orEmpty(), { v -> c.line(inv.id, discount = v) }, "Discount on this invoice", prefix = "Rs", keyboardOptions = number)
                        }
                    }
                }
            }
            if (p.can.discount && !s.showDiscount && s.lines.isNotEmpty()) {
                TextButton(onClick = { c.edit { it.copy(showDiscount = true) } }) { Text("Give a discount") }
            }
            if (s.showDiscount) TextInput(s.discountReason, { v -> c.edit { it.copy(discountReason = v.take(150)) } }, "Reason for the discount *", error = e["discount_reason"])

            GroupLabel("Payment", Modifier.padding(start = 4.dp, top = 8.dp))
            TCard(padding = PaddingValues(14.dp), spacing = 10.dp) {
                val methods = p.methods.ifEmpty { mapOf("cash" to "Cash") }
                WrapChips(methods.keys.toList(), s.method, { methods[it] ?: it }) { m -> c.edit { it.copy(method = m, errors = it.errors - "reference") } }
                if (s.method in METHODS_WITH_REFERENCE) TextInput(s.reference, { v -> c.edit { it.copy(reference = v.take(80)) } }, if (s.method == "cheque") "Cheque number *" else "Transaction ID *", error = e["reference"])
                DateButton("Received on", s.paidOn) { v -> c.edit { it.copy(paidOn = v) } }
                e["paid_on"]?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                TextInput(s.note, { v -> c.edit { it.copy(note = v.take(255)) } }, "Note (optional)")
            }
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(8.dp))
        }
        StickyBar {
            Column(Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 10.dp)) {
                if (s.discount > 0) Text("Discount " + Formats.money(s.discount), style = MaterialTheme.typography.bodySmall, color = col.subtle)
                PrimaryButton(if (s.total > 0) "Receive " + Formats.money(s.total) else "Receive payment", c::receive, Modifier.fillMaxWidth(), loading = s.busy, enabled = !s.busy && (s.total > 0 || s.discount > 0))
            }
        }
    }
}

@Composable
private fun Received(r: CollectedReceipt, studentId: Long?, c: FeeActions, onOpenUrl: (String) -> Unit, onBack: () -> Unit) {
    val col = LocalTaleemColors.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Spacer(Modifier.height(16.dp))
        Box(Modifier.size(84.dp).clip(CircleShape).background(col.successBg), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.CheckCircle, null, tint = col.success, modifier = Modifier.size(46.dp))
        }
        Text(Formats.money(r.amount), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold))
        Text("received" + (r.student?.let { " for $it" } ?: ""), style = MaterialTheme.typography.bodyLarge, color = col.text2)
        TCard(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp), spacing = 8.dp) {
            MoneyLine("Receipt", r.group)
            if (r.discount > 0) MoneyLine("Discount", Formats.money(r.discount))
            MoneyLine("Still due", if (r.balance > 0) Formats.money(r.balance) else "Nothing")
        }
        PrimaryButton("Share receipt", { c.shareReceipt(r.group, r.pdfUrl, "Fee receipt ${r.group}") }, Modifier.fillMaxWidth())
        OutlinedButton(onClick = { c.openReceipt(r.group, r.pdfUrl) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(13.dp)) {
            Icon(Icons.AutoMirrored.Outlined.ReceiptLong, null, Modifier.size(18.dp)); Text("  Open / print receipt")
        }
        if (r.balance > 0 && studentId != null) {
            OutlinedButton(onClick = { c.remind(studentId, onOpenUrl) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(13.dp)) {
                Icon(Icons.Outlined.Share, null, Modifier.size(18.dp)); Text("  Remind parent on WhatsApp")
            }
        }
        TextButton(onClick = c::collectAnother) { Text("Collect another fee") }
        TextButton(onClick = onBack) { Text("Done") }
    }
}

/** Choices that wrap onto more lines (all visible, nothing hidden off the edge). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun WrapChips(keys: List<String>, selected: String, label: (String) -> String, onSelect: (String) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        keys.forEach { k ->
            androidx.compose.material3.FilterChip(
                selected = k == selected, onClick = { onSelect(k) }, label = { Text(label(k)) },
                shape = RoundedCornerShape(50),
                colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                    selectedContainerColor = store.taleemerp.core.designsystem.Tk.Navy900, selectedLabelColor = Color.White,
                ),
                modifier = Modifier.heightIn(min = 40.dp),
            )
        }
    }
}

@Composable
private fun MoneyLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = LocalTaleemColors.current.subtle, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
    }
}

/* ================================================================== Receipts */

@Composable
fun ReceiptsScreen(s: ReceiptsState, c: FeeActions, onBack: () -> Unit) {
    val col = LocalTaleemColors.current
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenHeader("Receipts", onBack = onBack, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        val list = rememberLazyListState()
        val paging = pagingOf(s.page?.items, s.loading, s.error)
        LoadMoreNearEnd(list, paging) { c.loadReceipts(more = true) }
        MoneyList(list) {
            part("filters", FullWidthSpacing, gap = 0.dp) {
                SearchField(s.search, { c.receiptFilter(search = it) }, "Receipt no., student or admission no.")
                ChipRow(RANGES, s.range, { if (it == 0) "Today" else "This month" }, { c.receiptFilter(range = it) })
            }
            s.page?.let { p -> part("total", FullWidthSpacing) {
                TCard(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp), spacing = 4.dp, color = store.taleemerp.core.designsystem.Tk.Navy900, borderColor = store.taleemerp.core.designsystem.Tk.Navy900) {
                    Text(if (s.range == 0) "Received today" else "Received this month", color = Color(0xFFAEB9CA), style = MaterialTheme.typography.bodySmall)
                    Text(Formats.money(p.totals.amount), color = Color.White, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                    Text("${p.totals.count} ${if (p.totals.count == 1) "receipt" else "receipts"}" + (if (p.totals.discount > 0) " · discount ${Formats.money(p.totals.discount)}" else ""), color = Color(0xFFAEB9CA), style = MaterialTheme.typography.bodySmall)
                }
            } }
            part("state", FullWidthSpacing) {
                if (s.loading && s.rows.isEmpty()) store.taleemerp.core.designsystem.SkeletonList(sidePadding = 0.dp)
                s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (!s.loading && s.page != null && s.rows.isEmpty()) EmptyState(Icons.AutoMirrored.Outlined.ReceiptLong, "No receipts", if (s.search.isBlank()) "Nothing received in this period yet." else "Nothing matches “${s.search}”.")
            }
            moneyRows(s.rows, "receipt", { it.id }) { r -> ReceiptRow(r, s.page?.can?.reverse == true, c) }
            showMore(paging, FullWidthSpacing) { c.loadReceipts(more = true) }
            part("end", FullWidthSpacing) { Spacer(Modifier.height(16.dp)) }
        }
    }
    s.reversing?.let { row -> ReasonDialog("Reverse receipt ${row.receiptGroup}?", "The money is taken off and the invoices open again. This can't be undone.", "Reverse", s.reverseError, s.busy, { c.reverse(it) }, { c.askReverse(null) }) }
}

@Composable
private fun ReceiptRow(r: PaymentRow, canReverse: Boolean, c: FeeActions) {
    val col = LocalTaleemColors.current
    var menu by rememberSaveable { mutableStateOf(false) } // stays open when the row is scrolled away and back
    val reversed = r.status == "reversed"
    val amount = remember(r.amount) { Formats.money(r.amount) }
    val line = remember(r) { listOfNotNull(r.receiptNo, r.method, r.paidOn?.let { Formats.date(it) }).joinToString(" · ") }
    Column(Modifier.fillMaxWidth().clickable { menu = !menu }.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(r.student?.name ?: "—", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                Text(line, style = MaterialTheme.typography.bodySmall, color = col.subtle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (reversed) Text("Reversed" + (r.reverseReason?.let { ": $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = col.danger)
            }
            Text(amount, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold, textDecoration = if (reversed) TextDecoration.LineThrough else null), color = if (reversed) col.subtle else MaterialTheme.colorScheme.onSurface)
        }
        if (menu) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { c.openReceipt(r.receiptGroup, r.pdfUrl) }) { Text("Open") }
            OutlinedButton(onClick = { c.shareReceipt(r.receiptGroup, r.pdfUrl, "Fee receipt ${r.receiptGroup}") }) { Text("Share") }
            if (canReverse && !reversed) TextButton(onClick = { c.askReverse(r) }) { Text("Reverse", color = col.danger) }
        }
    }
}

@Composable
private fun ReasonDialog(title: String, message: String, confirm: String, error: String?, busy: Boolean, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var reason by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(message, style = MaterialTheme.typography.bodyMedium)
                TextInput(reason, { reason = it.take(255) }, "Reason *", error = error)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(reason) }, enabled = !busy) { Text(confirm, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/* ================================================================== Expenses */

@Composable
fun ExpensesScreen(s: ExpensesState, c: FeeActions, onBack: () -> Unit) {
    val draft = s.adding
    if (draft != null) { ExpenseForm(draft, s.page, c); return }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        ScreenHeader("Expenses", onBack = onBack, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), action = if (s.page?.can?.create == true) ({
            androidx.compose.material3.Button(onClick = c::startExpense, shape = RoundedCornerShape(12.dp), modifier = Modifier.heightIn(min = 44.dp)) { Text("+ Add") }
        }) else null)
        val list = rememberLazyListState()
        val paging = pagingOf(s.page?.items, s.loading, s.error)
        LoadMoreNearEnd(list, paging) { c.loadExpenses(more = true) }
        MoneyList(list) {
            part("filters", FullWidthSpacing, gap = 0.dp) { ChipRow(RANGES, s.range, { if (it == 0) "This month" else "Last month" }, { c.loadExpenses(range = it) }) }
            s.page?.let { p -> part("total", FullWidthSpacing) {
                TCard(Modifier.fillMaxWidth(), padding = PaddingValues(16.dp), spacing = 4.dp, color = store.taleemerp.core.designsystem.Tk.Navy900, borderColor = store.taleemerp.core.designsystem.Tk.Navy900) {
                    Text("Spent", color = Color(0xFFAEB9CA), style = MaterialTheme.typography.bodySmall)
                    Text(Formats.money(p.totals.approved), color = Color.White, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                    if (p.totals.pending > 0) Text("${Formats.money(p.totals.pending)} waiting for approval", color = store.taleemerp.core.designsystem.Tk.Gold400, style = MaterialTheme.typography.bodySmall)
                    p.byCategory.take(3).forEach { t -> Text("${t.name}: ${Formats.money(t.total)}", color = Color(0xFFAEB9CA), style = MaterialTheme.typography.bodySmall) }
                }
            } }
            part("state", FullWidthSpacing) {
                if (s.loading && s.rows.isEmpty()) store.taleemerp.core.designsystem.SkeletonList(sidePadding = 0.dp)
                s.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (!s.loading && s.page != null && s.rows.isEmpty()) EmptyState(Icons.Outlined.Wallet, "No expenses", "Nothing recorded in this period.")
            }
            moneyRows(s.rows, "expense", { it.id }) { x -> ExpenseRowView(x, s.page?.can?.approve == true, c) }
            showMore(paging, FullWidthSpacing) { c.loadExpenses(more = true) }
            part("end", FullWidthSpacing) { Spacer(Modifier.height(16.dp)) }
        }
    }
    s.rejecting?.let { row -> ReasonDialog("Reject this expense?", "${row.category ?: "Expense"} · ${Formats.money(row.amount)}", "Reject", null, false, { c.decide(row, false, it) }, { c.askReject(null) }) }
}

@Composable
private fun ExpenseRowView(x: ExpenseRow, canApprove: Boolean, c: FeeActions) {
    val col = LocalTaleemColors.current
    val amount = remember(x.amount) { Formats.money(x.amount) }
    val line = remember(x) { listOfNotNull(x.payee, x.spentOn?.let { Formats.date(it) }, x.by).joinToString(" · ") }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(x.category ?: "Expense", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                Text(line, style = MaterialTheme.typography.bodySmall, color = col.subtle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                x.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = col.text2, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(amount, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold))
                when (x.status) {
                    "pending" -> Text("Waiting", color = store.taleemerp.core.designsystem.Tk.Amber700, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                    "rejected" -> Text("Rejected", color = col.danger, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
        if (x.status == "pending" && canApprove) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { c.decide(x, true) }) { Text("Approve") }
            TextButton(onClick = { c.askReject(x) }) { Text("Reject", color = col.danger) }
        }
    }
}

@Composable
private fun ExpenseForm(d: ExpenseDraft, page: ExpensesPage?, c: FeeActions) {
    val col = LocalTaleemColors.current
    var cameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val path = cameraPath; cameraPath = null
        if (path != null) { if (ok) c.billFromCamera(java.io.File(path)) else store.taleemerp.app.Discard.file(java.io.File(path)) }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(c::billFromGallery) }
    androidx.activity.compose.BackHandler { c.cancelExpense() }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        ScreenHeader("Add expense", page?.approval?.let { if (it && page.can.approve.not()) "Goes for approval" else null }, onBack = c::cancelExpense, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TCard(padding = PaddingValues(14.dp), spacing = 10.dp) {
                Text("What was it for? *", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp), color = col.text2)
                val cats = page?.categories.orEmpty().filter { it.isActive }
                ChipRow(cats.map { it.id }, d.categoryId, { id -> cats.first { it.id == id }.name }, { id -> c.editExpense { it.copy(categoryId = id, errors = it.errors - "category_id") } })
                (d.errors["category_id"])?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                TextInput(d.amount, { v -> c.editExpense { it.copy(amount = v.filter { ch -> ch.isDigit() || ch == '.' }.take(10), errors = it.errors - "amount") } }, "Amount *", prefix = "Rs", error = d.errors["amount"], keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                DateButton("Spent on", d.spentOn) { v -> c.editExpense { it.copy(spentOn = v) } }
                d.errors["spent_on"]?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                val methods = page?.methods.orEmpty().ifEmpty { mapOf("cash" to "Cash") }
                Text("Paid by", style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp), color = col.text2)
                WrapChips(methods.keys.toList(), d.method, { methods[it] ?: it }) { m -> c.editExpense { it.copy(method = m) } }
                TextInput(d.payee, { v -> c.editExpense { it.copy(payee = v.take(120)) } }, "Paid to (optional)", placeholder = "Shop or person", error = d.errors["payee"])
                TextInput(d.description, { v -> c.editExpense { it.copy(description = v.take(500)) } }, "Details (optional)", singleLine = false, error = d.errors["description"])
            }
            TCard(padding = PaddingValues(14.dp), spacing = 10.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.AttachFile, null, tint = col.subtle)
                    Text(if (d.bill != null) "Bill photo added" else "Photo of the bill (optional)", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                }
                OutlinedButton(onClick = { c.billCameraTarget()?.let { (f, u) -> cameraPath = f.absolutePath; camera.launch(u) } }, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
                    Icon(Icons.Outlined.CameraAlt, null, Modifier.size(16.dp)); Text("  Take photo")
                }
                OutlinedButton(onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) { Text("From gallery") }
                d.errors["attachment"]?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
            d.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(8.dp))
        }
        StickyBar { PrimaryButton("Save expense", c::saveExpense, Modifier.weight(1f).padding(horizontal = 16.dp, vertical = 10.dp), loading = d.busy, enabled = !d.busy) }
    }
}
