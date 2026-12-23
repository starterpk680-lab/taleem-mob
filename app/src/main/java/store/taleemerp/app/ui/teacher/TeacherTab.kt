package store.taleemerp.app.ui.teacher

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.taleemerp.app.ui.home.LocalOpenable
import store.taleemerp.app.ui.motion.OpenOver
import store.taleemerp.app.ui.parent.ScreenFrame
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Tell
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.network.CheckData
import store.taleemerp.core.network.RegisterSheet
import store.taleemerp.core.network.TeacherPeriod

/** Screens the teacher app shows itself (the rest open "coming to the app"). */
val TEACHER_KEYS = setOf("home", "classes", "attendance", "diary", "homework")

@Composable
fun TeacherTab(vm: TeacherViewModel, key: String, name: String?, onOpenTab: (String) -> Unit) {
    val home by vm.home.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    Tell(notice)
    val options by vm.options.collectAsStateWithLifecycle()
    val diaryEd by vm.diaryEditor.collectAsStateWithLifecycle()
    val hwEd by vm.homeworkEditor.collectAsStateWithLifecycle()

    when (key) {
        "home" -> {
            LaunchedEffect(Unit) { vm.loadHome() }
            TeacherHomeScreen(home, name, notice, vm::loadHome, { s -> vm.openRegister(s); onOpenTab("attendance") }, onOpenTab, vm::newDiary, vm::newHomework)
        }
        "classes" -> {
            LaunchedEffect(Unit) { vm.loadHome() }
            ScreenFrame(Resource(home.data?.periods, home.loading, home.error, home.savedAt, home.fromCache), vm::loadHome, empty = { it.isEmpty() }, emptyContent = {
                store.taleemerp.app.ui.parent.NothingHere(TkIcons.Clock, "No periods today", "Your timetable periods for today appear here.")
            }) { periods: List<TeacherPeriod> ->
                androidx.compose.material3.Text("Today's periods", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall)
                store.taleemerp.app.ui.parent.InfoCard { periods.forEach { p -> androidx.compose.material3.Text(listOfNotNull(listOfNotNull(p.starts, p.ends).joinToString("–"), p.className, p.subject, p.room?.let { "Room $it" }).filter { it.isNotBlank() }.joinToString(" · ")) } }
            }
        }
        "attendance" -> {
            val section by vm.sectionId.collectAsStateWithLifecycle()
            val reg by vm.register.collectAsStateWithLifecycle()
            val marks by vm.marks.collectAsStateWithLifecycle()
            val reason by vm.reason.collectAsStateWithLifecycle()
            val save by vm.attendanceSave.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.loadHome() }
            val registers = home.data?.registers.orEmpty()
            // One register only: open it straight away.
            LaunchedEffect(registers.size, section) { if (section == null && registers.size == 1) vm.openRegister(registers.first().sectionId) }
            val register: @Composable (OpenRegister, Boolean) -> Unit = { r, fromList ->
                RegisterScreen(r.sheet, r.marks, r.reason, r.save, notice, fromList, { vm.openRegister(null) }, { vm.openRegister(r.section) }, vm::mark, vm::markRestPresent, { vm.reason.value = it }, vm::saveAttendance, label = registers.firstOrNull { it.sectionId == r.section }?.label)
            }
            val staff: (() -> Unit)? = if (LocalOpenable.current?.contains("staff-attendance") == true) ({ onOpenTab("staff-attendance") }) else null
            val open = section?.let { OpenRegister(it, reg, marks, reason, save) }
            // The only register is the tab itself; one of several slides over the list of classes.
            if (open != null && registers.size == 1) register(open, false)
            else OpenOver(open, onBack = { vm.openRegister(null) }, Modifier.fillMaxSize(), name = "register", under = { RegisterPicker(home, vm::loadHome, staff, vm::openRegister) }) { register(it, registers.size > 1) }
        }
        "diary" -> {
            val list by vm.diary.collectAsStateWithLifecycle()
            val paging by vm.diaryPaging.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.loadDiary(); vm.loadOptions() }
            TeacherDiaryScreen(list, paging.more, home.data?.can?.diary ?: true, notice, vm::loadDiary, vm::moreDiary, vm::newDiary, vm::editDiary, vm::deleteDiary, vm::open, paging)
        }
        "homework" -> {
            val list by vm.homework.collectAsStateWithLifecycle()
            val checkFor by vm.checkFor.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.loadHomework(); vm.loadOptions() }
            val check by vm.check.collectAsStateWithLifecycle()
            val edits by vm.checkMarks.collectAsStateWithLifecycle()
            val save by vm.checkSave.collectAsStateWithLifecycle()
            val review by vm.review.collectAsStateWithLifecycle()
            OpenOver(checkFor?.let { OpenCheck(it, check, edits, save) }, onBack = { vm.openCheck(null) }, Modifier.fillMaxSize(), name = "check", under = {
                TeacherHomeworkScreen(list, home.data?.can?.homework ?: true, notice, vm::loadHomework, vm::newHomework) { vm.openCheck(it) }
            }) { c ->
                val item = list.data?.firstOrNull { it.id == c.homework }
                CheckScreen(
                    c.sheet, c.edits, c.save, notice, item?.canManage == true,
                    onBack = { vm.openCheck(null) }, onRefresh = { vm.openCheck(c.homework) },
                    onMark = vm::setCheck, onSave = vm::saveChecks, onReview = vm::openReview,
                    onEdit = { item?.let(vm::editHomework) }, onDelete = { vm.deleteHomework(c.homework) }, onOpen = vm::open,
                )
            }
            ReviewSheet(review, check.data?.canCheck == true, vm::setFeedback, vm::decide, vm::open) { vm.openReview(null) }
        }
    }

    // Editors open over whichever screen started them (e.g. "Write diary" on Home).
    DiaryEditorSheet(vm, diaryEd, options.data)
    HomeworkEditorSheet(vm, hwEd, options.data)
}

/** An open register or homework check with everything on it, so it stays whole while it slides away. */
@Immutable
private data class OpenRegister(val section: Long, val sheet: Resource<RegisterSheet>, val marks: Map<Long, String>, val reason: String, val save: SaveState)

@Immutable
private data class OpenCheck(val homework: Long, val sheet: Resource<CheckData>, val edits: Map<Long, String?>, val save: SaveState)
