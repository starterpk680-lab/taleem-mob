package store.taleemerp.app.ui.office

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.taleemerp.app.ui.motion.OpenOver
import store.taleemerp.core.designsystem.Tell

/** Office pages with a screen of their own; what they leave out is one tap away on the website. */
val OFFICE_KEYS = setOf("subjects", "timetable", "invoices", "generate-fees", "send-sms", "password-requests")

/** [onWebsite]: path and title of a website page. [onCollect]: null for people who may not receive fees. */
@Composable
fun OfficeTab(vm: OfficeViewModel, key: String, onWebsite: (path: String, title: String) -> Unit, onCollect: ((Long) -> Unit)?) {
    val notice by vm.notice.collectAsStateWithLifecycle()
    Tell(notice)
    when (key) {
        "subjects" -> {
            val res by vm.subjects.collectAsStateWithLifecycle()
            val form by vm.subject.collectAsStateWithLifecycle()
            OpenOver(form, onBack = vm::closeSubject, Modifier.fillMaxSize(), name = "subject", under = {
                LaunchedEffect(Unit) { vm.loadSubjects() }
                SubjectsScreen(res, vm::loadSubjects, vm::openSubject) { onWebsite("academics/class-subjects", "Class subjects") }
            }) { SubjectFormPage(it, res.data, vm::editSubject, vm::saveSubject, vm::deleteSubject) }
        }
        "timetable" -> {
            val res by vm.timetable.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.loadTimetable() }
            OfficeTimetableScreen(res, { vm.loadTimetable() }, { vm.loadTimetable(section = it) }, { vm.loadTimetable(teacher = it) }, { onWebsite("academics/timetable", "Timetable") })
        }
        "invoices" -> {
            val s by vm.invoices.collectAsStateWithLifecycle()
            val open by vm.invoice.collectAsStateWithLifecycle()
            val page by vm.invoicePage.collectAsStateWithLifecycle()
            OpenOver(open?.let { it to page }, onBack = { vm.openInvoice(null) }, Modifier.fillMaxSize(), name = "invoice", under = {
                LaunchedEffect(Unit) { vm.loadInvoices() }
                InvoicesScreen(s, { vm.loadInvoices(more = it) }, { q -> vm.filterInvoices(search = q) }, { vm.filterInvoices(status = it) }, { vm.filterInvoices(classId = it) }, vm::openInvoice)
            }) { (row, p) -> InvoiceScreen(row, p, { vm.openInvoice(row) }, onCollect) }
        }
        "generate-fees" -> {
            val s by vm.generate.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.openGenerate() }
            GenerateFeesScreen(s, vm::shiftGenerate, vm::editGenerate, vm::makeFees, vm::openGenerate) { onWebsite("fees/generate", "Generate fees") }
        }
        "send-sms" -> {
            val s by vm.sms.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.openSms() }
            SendSmsScreen(s, vm::editSms, vm::checkSms, vm::sendSms, vm::closeSmsPreview, vm::openSms, { onWebsite("communication/sms-settings", "SMS settings") }) { onWebsite("communication/compose", "Send messages") }
        }
        "password-requests" -> {
            val s by vm.passwords.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { vm.loadPasswords() }
            PasswordRequestsScreen(s, vm::loadPasswords, vm::newPassword, vm::dismissRequest, vm::forgetPassword)
        }
    }
}
