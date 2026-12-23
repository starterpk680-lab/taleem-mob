package store.taleemerp.app.ui.teacher

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.taleemerp.app.ui.parent.ScreenFrame
import store.taleemerp.core.data.Resource
import store.taleemerp.core.network.TeacherPeriod

/** Screens the teacher app shows itself (the rest open "coming to the app"). */
val TEACHER_KEYS = setOf("home", "classes", "attendance", "diary", "homework")

@Composable
fun TeacherTab(vm: TeacherViewModel, key: String, name: String?, onOpenTab: (String) -> Unit) {
    val home by vm.home.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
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
                store.taleemerp.app.ui.parent.NothingHere(Icons.Outlined.Schedule, "No periods today", "Your timetable periods for today appear here.")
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
            if (section == null) {
                RegisterPicker(home, vm::loadHome, vm::openRegister)
            } else {
                BackHandler(registers.size > 1) { vm.openRegister(null) }
                RegisterScreen(reg, marks, reason, save, notice, registers.size > 1, { vm.openRegister(null) }, { section?.let(vm::openRegister) }, vm::mark, vm::markRestPresent, { vm.reason.value = it }, vm::saveAttendance)
            }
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
            if (checkFor == null) {
                TeacherHomeworkScreen(list, home.data?.can?.homework ?: true, notice, vm::loadHomework, vm::newHomework) { vm.openCheck(it) }
            } else {
                val check by vm.check.collectAsStateWithLifecycle()
                val edits by vm.checkMarks.collectAsStateWithLifecycle()
                val save by vm.checkSave.collectAsStateWithLifecycle()
                val review by vm.review.collectAsStateWithLifecycle()
                val item = list.data?.firstOrNull { it.id == checkFor }
                BackHandler { vm.openCheck(null) }
                CheckScreen(
                    check, edits, save, notice, item?.canManage == true,
                    onBack = { vm.openCheck(null) }, onRefresh = { checkFor?.let(vm::openCheck) },
                    onMark = vm::setCheck, onSave = vm::saveChecks, onReview = vm::openReview,
                    onEdit = { item?.let(vm::editHomework) }, onDelete = { checkFor?.let(vm::deleteHomework) }, onOpen = vm::open,
                )
                review?.let { r -> ReviewSheet(r, check.data?.canCheck == true, vm::setFeedback, vm::decide, vm::open) { vm.openReview(null) } }
            }
        }
    }

    // Editors open over whichever screen started them (e.g. "Write diary" on Home).
    diaryEd?.let { DiaryEditorSheet(vm, it, options.data) }
    hwEd?.let { HomeworkEditorSheet(vm, it, options.data) }
}
