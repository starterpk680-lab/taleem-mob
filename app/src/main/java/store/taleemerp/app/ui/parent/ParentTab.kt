package store.taleemerp.app.ui.parent

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.LocalMessages
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.Told

/** The screens parents and students use, all for the selected child. */
val PARENT_KEYS = setOf("home", "diary", "homework", "attendance", "results", "fees", "notices", "timetable")

/** Their pages with a dark header. */
private val ON_DARK = setOf("home", "attendance", "results", "fees")

@Composable
fun ParentTab(vm: ParentViewModel, key: String, onOpenTab: (String) -> Unit) {
    val children by vm.children.collectAsStateWithLifecycle()
    val childId by vm.childId.collectAsStateWithLifecycle()
    val messages = LocalMessages.current
    val context = LocalContext.current
    val openError by vm.openError.collectAsStateWithLifecycle()

    LaunchedEffect(key, childId) { vm.load(key) }
    LaunchedEffect(openError) {
        openError?.let { messages?.show(Told(it, ok = false)); vm.openError.value = null }
    }

    val header: @Composable () -> Unit = {
        if (key != "notices") ChildSwitcher(children, childId, onDark = key in ON_DARK) { vm.selectChild(it) }
    }
    val name = children.firstOrNull { it.id == childId }?.name
    val refresh = { vm.load(key, force = true) }

    val noChild by vm.noChild.collectAsStateWithLifecycle()
    if (noChild && key != "notices") {
        TitleFrame(if (key == "home") "Home" else key.replaceFirstChar { it.uppercase() }, Resource(Unit), refresh, empty = { true }, emptyContent = {
            NothingHere(TkIcons.Person, "No child is linked yet", "Ask the school office to link your child to this account.")
        }) {}
        return
    }

    when (key) {
        "home" -> ParentHome(vm.summary.collectAsStateWithLifecycle().value, refresh, onOpenTab, vm::open, header)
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
        "results" -> ResultsScreen(vm.results.collectAsStateWithLifecycle().value, refresh, header, onShare = { r -> shareText(context, resultMessage(name, r)) })
        "fees" -> FeesScreen(vm.fees.collectAsStateWithLifecycle().value, refresh, header, name)
        "notices" -> NoticesScreen(vm.notices.collectAsStateWithLifecycle().value, refresh, vm::open, header)
        "timetable" -> TimetableScreen(vm.timetable.collectAsStateWithLifecycle().value, refresh, header)
    }
}

/** Opens the phone's own list of apps to send [text] with. */
internal fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
