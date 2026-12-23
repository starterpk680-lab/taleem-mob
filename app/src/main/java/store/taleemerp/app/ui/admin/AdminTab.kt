package store.taleemerp.app.ui.admin

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import store.taleemerp.app.ui.motion.OpenOver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.taleemerp.core.designsystem.LocalGoBack
import store.taleemerp.app.ui.teacher.TeacherTab
import store.taleemerp.app.ui.teacher.TeacherViewModel
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Tell
import store.taleemerp.core.designsystem.LocalMessages

/** Screens the owner/admin app shows itself (the rest open "coming to the app"). */
val ADMIN_KEYS = setOf("home", "students", "admit", "staff", "attendance", "fees", "collect", "receipts", "expenses", "staff-attendance", "notices")

@Composable
fun AdminTab(vm: AdminViewModel, teacherVm: TeacherViewModel?, key: String, name: String?, schoolName: String?, onOpenTab: (String) -> Unit, canAdmit: Boolean = false, has: (String) -> Boolean = { false }) {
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
            }) { (id, student) -> StudentScreen(student, schoolName, { vm.openStudent(id) }, collect?.let { c -> { c(id) } }) }
        }
        "staff-attendance" -> {
            val s by vm.staffDay.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.openStaffDay() }
            StaffAttendanceScreen(s, vm::staffShift, vm::staffStatus, vm::staffAll, vm::saveStaffDay, { vm.openStaffDay() }, onBack = { back("home") })
        }
        "collect" -> {
            val s by vm.money.collect.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.money.openCollect() }
            CollectFeeScreen(s, vm.money, openUrl, onBack = { back(if (has("fees")) "fees" else "home") })
        }
        "receipts" -> {
            val s by vm.money.receipts.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.money.loadReceipts() }
            ReceiptsScreen(s, vm.money, onBack = { back(if (has("fees")) "fees" else "home") })
        }
        "expenses" -> {
            val s by vm.money.expenses.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.money.loadExpenses() }
            ExpensesScreen(s, vm.money, onBack = { back(if (has("fees")) "fees" else "home") })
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
                onBack = { back("students") },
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
            LaunchedEffect(Unit) { vm.loadFees() }
            FeesBoardScreen(
                f, schoolName, vm::loadFees,
                actions = listOf("collect" to "Collect fee", "receipts" to "Receipts", "expenses" to "Expenses").filter { has(it.first) },
                onAction = onOpenTab,
                onCollectFor = if (has("collect")) ({ id -> vm.money.openCollect(id); onOpenTab("collect") }) else null,
            )
        }
        "notices" -> {
            val n by vm.notices.collectAsStateWithLifecycle()
            val ed by vm.noticeEditor.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.loadNotices() }
            AdminNoticesScreen(n, notice, vm::loadNotices, vm::newNotice, vm::deleteNotice, vm::open)
            NoticeEditorSheet(ed, n.data, vm::updateNotice, vm::postNotice, vm::closeNotice)
        }
    }
}
