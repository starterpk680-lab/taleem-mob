package store.taleemerp.app.ui.office

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.home.openUrl
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.parts
import store.taleemerp.app.ui.parent.shareText
import store.taleemerp.app.ui.teacher.Picker
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.FieldLabel
import store.taleemerp.core.designsystem.FormPage
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SchoolText
import store.taleemerp.core.designsystem.SelectChip
import store.taleemerp.core.designsystem.Selector
import store.taleemerp.core.designsystem.SkeletonForm
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextInput
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.util.Formats
import store.taleemerp.core.util.Phone

/* ------------------------------------------------------------ SMS to many */

/** Write, count, send. Nothing goes out before the person has seen how many SMS it is and how one reads. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SendSmsScreen(s: SmsState, onChange: ((SmsState) -> SmsState) -> Unit, onCheck: () -> Unit, onSend: () -> Unit, onClosePreview: () -> Unit, onRetry: () -> Unit, onSetUp: () -> Unit, onWebsite: () -> Unit) {
    val page = s.page
    val busy = s.save.busy
    FormPage("Send SMS", bar = if (page?.sms == null) null else ({
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (s.preview == null) s.save.error?.let { ErrorNote(it) }
            PrimaryButton("Check and send", onCheck, Modifier.fillMaxWidth(), loading = busy && s.preview == null, enabled = !busy)
        }
    })) {
        when {
            page == null && s.error != null -> { ErrorNote(s.error); PrimaryButton("Try again", onRetry) }
            page == null -> SkeletonForm()
            page.sms == null -> {
                EmptyState(TkIcons.Sim, "SMS is not set up yet", "Connect the school's SMS phone or an SMS company first. Then you can write to all parents from here.", action = { PrimaryButton("Set up SMS", onSetUp, Modifier.padding(horizontal = 24.dp)) })
                OnTheWebsite("Send by WhatsApp instead", onWebsite)
            }
            else -> {
                TCard(spacing = 14.dp) {
                    FieldLabel("To")
                    val kinds = listOfNotNull("parents" to "Parents", ("defaulters" to "With unpaid fee").takeIf { page.hasFees }, "staff" to "Staff")
                    Selector(kinds.map { it.second }, kinds.indexOfFirst { it.first == s.to }.coerceAtLeast(0), { i -> onChange { it.copy(to = kinds[i].first) } }, wrap = true)
                    if (s.to != "staff" && page.classes.size > 1) {
                        FieldLabel("Classes")
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SelectChip("All", s.classes.isEmpty()) { onChange { it.copy(classes = emptySet()) } }
                            page.classes.forEach { c -> SelectChip(c.name, c.id in s.classes) { onChange { it.copy(classes = if (c.id in it.classes) it.classes - c.id else it.classes + c.id) } } }
                        }
                    }
                }
                TCard(spacing = 14.dp) {
                    val ready = page.templates.flatMap { t -> listOfNotNull(t.english?.takeIf { it.isNotBlank() }?.let { it to t.name }, t.urdu?.takeIf { it.isNotBlank() }?.let { it to "${t.name} (Urdu)" }) }
                    if (ready.isNotEmpty()) Picker("Start from a ready message", ready, s.body, enabled = !busy) { v -> onChange { it.copy(body = v) } }
                    TextInput(s.body, { v -> onChange { it.copy(body = v.take(1000)) } }, "Message", singleLine = false, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), fieldModifier = Modifier.heightIn(min = 130.dp))
                    Text("Words in { } are filled in for each person, e.g. {student_name}. An Urdu SMS costs more: 70 letters each.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OnTheWebsite("Send by WhatsApp, or to typed numbers", onWebsite)
            }
        }
    }
    s.preview?.let { p ->
        val none = p.count == 0
        ConfirmBox(
            if (none) "Nobody to send to" else "Send to ${p.count} ${if (p.count == 1) "person" else "people"}?",
            when {
                none -> "Nobody matches, or no one has a mobile number."
                else -> listOfNotNull("${p.parts} SMS", p.cost?.takeIf { it > 0 }?.let { "about ${Formats.plain(Formats.money(it))}" }).joinToString(", ") + (p.slow?.let { ".\n$it" } ?: "")
            },
            if (none) "OK" else "Send now", onConfirm = if (none) onClosePreview else onSend, onDismiss = onClosePreview, danger = false, cancel = if (none) null else "Go back", busy = busy, enabled = none || p.unknown.isEmpty(),
        ) {
            if (p.unknown.isNotEmpty()) ErrorNote("Not known: ${p.unknown.joinToString(", ")}. Please correct it.")
            p.samples.firstOrNull()?.takeIf { !none }?.let { x ->
                TCard(color = LocalTaleemColors.current.tile) {
                    Text("To ${listOfNotNull(x.name, x.to).joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SchoolText(x.body, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium)
                }
            }
            s.save.error?.let { ErrorNote(it) }
        }
    }
}

/* ------------------------------------------------------------ Password requests */

/** Who asked for a new password ("Forgot?"), or is locked out. */
@Composable
fun PasswordRequestsScreen(s: PasswordsState, onRefresh: () -> Unit, onNew: (Long) -> Unit, onDismiss: (Long) -> Unit, onClose: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf<Long?>(null) }
    TitleFrame(
        "Password requests", Resource(s.list, loading = s.loading, error = s.error), onRefresh, empty = { it.isEmpty() },
        emptyContent = { NothingHere(TkIcons.Key, "Nobody is waiting", "When someone taps \"Forgot?\", the name appears here.") },
    ) { list ->
        part("note") { Text("Give the new password only to this person. If you are not sure who asked, call the number first.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        parts(list, "request", { it.id }) { r ->
            val on = r.id !in s.busy
            TCard(padding = RowsPadding, spacing = 0.dp) {
                ListRow(
                    r.name, picture = { Avatar(r.name) },
                    text = listOfNotNull(r.role, r.children?.takeIf { it.isNotBlank() }, r.phone?.takeIf { it.isNotBlank() }, r.askedAt?.let { "asked ${Formats.ago(Formats.isoMillis(it))}" }).joinToString(", "),
                    end = if (r.locked) ({ Pill("Locked", PillTone.Bad) }) else null,
                )
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { asking = r.id }, enabled = on, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Make a new password") }
                    SoftButton(onClick = { onDismiss(r.id) }, enabled = on, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Not needed") }
                }
            }
        }
    }
    s.list?.firstOrNull { it.id == asking }?.let { r ->
        ConfirmBox("New password for ${r.name}?", "The old password stops working and ${r.name} is signed out everywhere.", "Make it", onConfirm = { asking = null; onNew(r.id) }, onDismiss = { asking = null }, danger = false)
    }
    s.made?.let { NewPasswordBox(it, onClose) }
}

@Composable
private fun NewPasswordBox(c: Credentials, onClose: () -> Unit) {
    val context = LocalContext.current
    ConfirmBox("New password for ${c.name}", "It is shown only once. Give it to this person now.", "Done", onConfirm = onClose, onDismiss = {}, danger = false, cancel = null) {
        TCard(color = LocalTaleemColors.current.tile) {
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    c.login?.let { Text("Username: $it", style = MaterialTheme.typography.bodyMedium) }
                    Text(c.password, style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold))
                }
            }
        }
        val chat = Phone.whatsAppUrl(c.phone, c.message)
        if (chat != null) Button(onClick = { openUrl(context, chat) }, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Text("Send by WhatsApp") }
        SoftButton(onClick = { shareText(context, c.message) }, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button)) { Text("Send another way") }
    }
}
