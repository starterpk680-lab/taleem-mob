package store.taleemerp.app.ui.parent

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** The screens parents and students use, all for the selected child. */
val PARENT_KEYS = setOf("home", "diary", "homework", "attendance", "results", "fees", "notices", "timetable")

@Composable
fun ParentTab(vm: ParentViewModel, key: String, wide: Boolean, onOpenTab: (String) -> Unit) {
    val children by vm.children.collectAsStateWithLifecycle()
    val childId by vm.childId.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val openError by vm.openError.collectAsStateWithLifecycle()

    LaunchedEffect(key, childId) { vm.load(key) }
    LaunchedEffect(openError) {
        openError?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show(); vm.openError.value = null }
    }

    val header: @Composable () -> Unit = { ChildSwitcher(children, childId) { vm.selectChild(it) } }
    val refresh = { vm.load(key, force = true) }

    when (key) {
        "home" -> ParentHome(vm.summary.collectAsStateWithLifecycle().value, wide, refresh, onOpenTab, vm::open, header)
        "diary" -> {
            val paging by vm.diaryPaging.collectAsStateWithLifecycle()
            DiaryScreen(vm.diary.collectAsStateWithLifecycle().value, paging.more, refresh, vm::loadMoreDiary, vm::open, header, paging)
        }
        "homework" -> {
            LaunchedEffect(Unit) { vm.refreshPending() }
            HomeworkScreen(vm.homework.collectAsStateWithLifecycle().value, refresh, vm::open, header, vm.pendingDrafts.collectAsStateWithLifecycle().value, vm::startHandIn, vm.waiting.collectAsStateWithLifecycle().value)
            HandInHost(vm)
        }
        "attendance" -> AttendanceScreen(vm.attendance.collectAsStateWithLifecycle().value, vm.month.collectAsStateWithLifecycle().value, refresh, vm::shiftMonth, header)
        "results" -> ResultsScreen(vm.results.collectAsStateWithLifecycle().value, refresh, header)
        "fees" -> FeesScreen(vm.fees.collectAsStateWithLifecycle().value, refresh, header)
        "notices" -> NoticesScreen(vm.notices.collectAsStateWithLifecycle().value, refresh, vm::open)
        "timetable" -> TimetableScreen(vm.timetable.collectAsStateWithLifecycle().value, refresh, header)
    }
}
