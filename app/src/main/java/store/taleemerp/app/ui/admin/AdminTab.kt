package store.taleemerp.app.ui.admin

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.taleemerp.app.ui.motion.OpenOver
import store.taleemerp.app.ui.teacher.TeacherTab
import store.taleemerp.app.ui.teacher.TeacherViewModel
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.LocalGoBack
import store.taleemerp.core.designsystem.LocalMessages
import store.taleemerp.core.designsystem.Tell
import store.taleemerp.core.designsystem.Told

/** Screens the owner/admin app shows itself (the rest open "coming to the app"). */
val ADMIN_KEYS = setOf("home", "students", "admit", "staff", "attendance", "fees", "collect", "receipts", "expenses", "staff-attendance", "notices")

@Composable
fun AdminTab(vm: AdminViewModel, teacherVm: TeacherViewModel?, key: String, name: String?, schoolName: String?, onOpenTab: (String) -> Unit, canAdmit: Boolean = false, has: (String) -> Boolean = { false }, canReadmit: Boolean = false) {
    SideEffect { vm.readmit.allowed = canReadmit }
    val context = androidx.compose.ui.platform.LocalContext.current
    val told by vm.money.told.collectAsStateWithLifecycle()
    val messages = LocalMessages.current
    LaunchedEffect(told) { told?.let { messages?.show(it); vm.money.told.value = null } }
    val openUrl: (String) -> Unit = { url -> runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    val notice by vm.notice.collectAsStateWithLifecycle()
    Tell(notice)
    // Back to the screen this one was opened from; with the side menu there is none, so to its usual place.
    val goBack = LocalGoBack.current
    val back = { place: String -> goBack?.invoke() ?: onOpenTab(place) }
    when (key) {
        "home" -> {
            val d by vm.dashboard.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.loadDashboard() }
            AdminHomeScreen(d, name, notice, vm::loadDashboard, onOpenTab, schoolName = schoolName)
        }
        "students" -> {
            val res by vm.students.collectAsStateWithLifecycle()
            val q by vm.query.collectAsStateWithLifecycle()
            val cls by vm.classFilter.collectAsStateWithLifecycle()
            val classes by vm.classes.collectAsStateWithLifecycle()
            val total by vm.studentsTotal.collectAsStateWithLifecycle()
            val paging by vm.studentsPaging.collectAsStateWithLifecycle()
            val open by vm.profileFor.collectAsStateWithLifecycle()
            val profile by vm.profile.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) {
                if (vm.students.value.data == null) vm.search()
                vm.profileFor.value?.let(vm::openStudent) // back from Collect fee: what is owed has changed
            }
            val collect: ((Long) -> Unit)? = if (has("collect")) ({ id -> vm.money.openCollect(id); onOpenTab("collect") }) else null
            OpenOver(open?.let { it to profile }, onBack = { vm.openStudent(null) }, Modifier.fillMaxSize(), name = "student", under = {
                StudentsScreen(
                    res, q, cls, classes, total, paging.more, { vm.search(q = it, debounce = true) }, { vm.search(classId = it) }, { vm.search() }, vm::moreStudents, vm::openStudent,
                    onAdmit = if (canAdmit) ({ onOpenTab("admit") }) else null, paging = paging, onCollect = collect,
                )
            }) { (id, student) ->
                val back by vm.readmit.state.collectAsStateWithLifecycle()
                val here = back.takeIf { it.student == id }
                val card = here?.takeIf { it.info != null || it.loadError != null }
                OpenOver(here?.takeIf { it.open }, onBack = vm.readmit::close, Modifier.fillMaxSize(), name = "readmit", under = {
                    StudentScreen(student, schoolName, { vm.openStudent(id) }, onCollect = collect?.let { c -> { c(id) } }, wayBack = if (card == null) null else ({ ReadmitCard(card, vm.readmit::open) { vm.readmit.load(id) } }))
                }) { ReadmitForm(it, student.data?.name ?: "Student", student.data?.admissionNo, vm.readmit) }
            }
        }
        "staff-attendance" -> {
            val s by vm.staffDay.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.openStaffDay() }
            Tell(remember(s.message) { s.message?.let { Told(it) } })
            StaffAttendanceScreen(s, vm::staffShift, vm::staffStatus, vm::staffAll, vm::saveStaffDay, { vm.openStaffDay() })
        }
        "collect" -> {
            val s by vm.money.collect.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.money.openCollect() }
            // Left while a payment is on its way: the answer is then told as a message.
            DisposableEffect(Unit) { vm.money.collectShown = true; onDispose { vm.money.collectShown = false } }
            CollectFeeScreen(s, vm.money, openUrl, onBack = { back(if (has("fees")) "fees" else "home") }, schoolName)
        }
        "receipts" -> {
            val s by vm.money.receipts.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.money.loadReceipts() }
            ReceiptsScreen(s, vm.money, schoolName)
        }
        "expenses" -> {
            val s by vm.money.expenses.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.money.loadExpenses() }
            ExpensesScreen(s, vm.money)
        }
        "admit" -> {
            val s by vm.admission.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.openAdmission() }
            androidx.activity.compose.BackHandler(enabled = goBack == null) { onOpenTab(if (canAdmit) "students" else "home") }
            AdmissionScreen(
                s, vm::editAdmission, vm::admissionClass, vm::admissionPhoto, vm::admissionCameraTarget, vm::admissionCamera,
                onSubmit = { vm.admit() }, onAdmitAnyway = { vm.admit(confirmDuplicate = true) }, onDismissDuplicate = vm::dismissDuplicate,
                onRetry = vm::openAdmission,
                onOpenProfile = { id -> onOpenTab("students"); vm.openStudent(id) },
                onAnother = vm::admitAnother,
                onReadmit = { id -> onOpenTab("students"); vm.openAndReadmit(id) },
            )
        }
        "staff" -> {
            val s by vm.staff.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.loadStaff() }
            StaffScreen(Resource(s.data?.data, s.loading, s.error, s.savedAt, s.fromCache), vm::loadStaff)
        }
        // Owners take any register with the same screen teachers use.
        "attendance" -> if (teacherVm != null) TeacherTab(teacherVm, "attendance", name, onOpenTab)
        "fees" -> {
            val f by vm.fees.collectAsStateWithLifecycle()
            val months by vm.feeMonths.collectAsStateWithLifecycle()
            val reports = has("reports")
            LaunchedEffect(Unit) { vm.loadFees(reports) }
            FeesBoardScreen(
                f, schoolName, { vm.loadFees(reports) },
                actions = listOf("collect" to "Collect", "receipts" to "Receipts", "expenses" to "Expenses", "reports" to "Reports").filter { has(it.first) },
                onAction = onOpenTab,
                onCollectFor = if (has("collect")) ({ id -> vm.money.openCollect(id); onOpenTab("collect") }) else null,
                months = months.takeIf { reports },
            )
        }
        "notices" -> {
            val n by vm.notices.collectAsStateWithLifecycle()
            val ed by vm.noticeEditor.collectAsStateWithLifecycle()
            var leaving by rememberSaveable { mutableStateOf(false) }
            // A written notice must not be gone with one touch on Back.
            val leave = { if (vm.noticeEditor.value?.let { !it.save.saving && (it.draft.title.isNotBlank() || it.draft.body.isNotBlank()) } == true) leaving = true else vm.closeNotice() }
            OpenOver(ed, onBack = leave, Modifier.fillMaxSize(), name = "notice", under = {
                LaunchedEffect(Unit) { vm.loadNotices() }
                AdminNoticesScreen(n, notice, vm::loadNotices, vm::newNotice, vm::deleteNotice, vm::open)
            }) { NoticeForm(it, n.data, vm::updateNotice, vm::postNotice) }
            if (leaving) ConfirmBox("Leave without posting?", "The notice you wrote is not posted yet.", "Leave", onConfirm = { leaving = false; vm.closeNotice() }, onDismiss = { leaving = false })
        }
    }
}
