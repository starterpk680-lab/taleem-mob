package store.taleemerp.app.ui.chat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import store.taleemerp.app.ui.parent.uniqueKeys
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.network.ChatMessage
import store.taleemerp.core.network.ChatThread
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import androidx.compose.runtime.remember

/** The Messages tab: list of chats, or one chat when opened. Checks for new messages while visible. */
@Composable
fun ChatTab(vm: ChatViewModel, role: String, openThread: Long? = null, onOpened: () -> Unit = {}) {
    DisposableEffect(Unit) {
        vm.startWatching()
        onDispose { vm.stopWatching() }
    }
    LaunchedEffect(openThread) { openThread?.let { vm.open(it); onOpened() } }
    val list by vm.list.collectAsStateWithLifecycle()
    val conv by vm.conversation.collectAsStateWithLifecycle()
    val newChat by vm.newChat.collectAsStateWithLifecycle()
    val c = conv
    if (c != null) {
        BackHandler { vm.close() }
        ConversationScreen(c, vm::setDraft, vm::send, vm::loadOlder, vm::close)
    } else {
        ChatListScreen(list, role, vm::open, vm::search, vm::setAll, vm::openNewChat, vm::refresh)
    }
    newChat?.let { NewChatSheet(it, role, vm::searchContacts, vm::start, vm::closeNewChat) }
}

@Composable
fun ChatListScreen(
    ui: ChatListUi,
    role: String,
    onOpen: (Long) -> Unit,
    onSearch: (String) -> Unit,
    onAll: (Boolean) -> Unit,
    onNew: () -> Unit,
    onRetry: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Messages", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    if (ui.schoolCanRead) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Visibility, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("The school's owner and principal can read these chats.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    OutlinedTextField(
                        value = ui.query, onValueChange = onSearch, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        leadingIcon = { Icon(Icons.Outlined.Search, null) }, placeholder = { Text("Search") },
                    )
                    if (ui.canMonitor) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !ui.all, onClick = { onAll(false) }, label = { Text("My chats") })
                            FilterChip(selected = ui.all, onClick = { onAll(true) }, label = { Text("All chats") })
                        }
                    }
                    ui.error?.let { ErrorNote(if (ui.off) "Chat has been switched off by the school." else it) }
                    if (ui.error != null && !ui.off) TextButton(onClick = onRetry) { Text("Try again") }
                }
            }
            if (ui.loading && ui.threads.isEmpty()) {
                item { store.taleemerp.core.designsystem.SkeletonList(rows = 6, summary = false) }
            } else if (ui.threads.isEmpty() && ui.error == null) {
                item {
                    EmptyState(
                        Icons.Outlined.Forum, "No chats yet",
                        when {
                            ui.canStart && role == "parent" -> "Tap Write to message your child's teacher."
                            ui.canStart -> "Tap Write to message a parent of your class."
                            else -> "Chats appear here when someone writes to you."
                        },
                        Modifier.padding(16.dp),
                    )
                }
            }
            items(ui.threads, key = { it.id }, contentType = { "thread" }) { t -> ThreadRow(t) { onOpen(t.id) } }
        }
        if (ui.canStart) {
            androidx.compose.material3.ExtendedFloatingActionButton(
                onClick = onNew, icon = { Icon(Icons.Outlined.Edit, null) }, text = { Text("Write") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }
}

@Composable
private fun ThreadRow(t: ChatThread, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Text(remember(t.title) { initials(t.title) }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t.title, style = MaterialTheme.typography.titleSmall, fontWeight = if (t.unread > 0) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(remember(t.lastMessageAt) { ChatTime.short(t.lastMessageAt) }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("About ${t.student.name.orEmpty()}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t.lastPreview.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = if (t.unread > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (t.unread > 0) {
                    Box(Modifier.padding(start = 8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(horizontal = 7.dp, vertical = 1.dp)) {
                        Text(if (t.unread > 99) "99+" else t.unread.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    HorizontalDivider(Modifier.padding(start = 72.dp))
}

@Composable
fun ConversationScreen(ui: ConversationUi, onDraft: (String) -> Unit, onSend: () -> Unit, onOlder: () -> Unit, onBack: () -> Unit) {
    val t = ui.thread
    val state = rememberLazyListState()
    val count = ui.messages.size + ui.pending.size
    LaunchedEffect(count) { if (count > 0) state.animateScrollToItem(count) }
    Column(Modifier.fillMaxSize().imePadding()) {
        Surface(tonalElevation = 2.dp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back to chats") }
                Column(Modifier.weight(1f)) {
                    Text(t?.title ?: "…", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    t?.let { Text("About ${it.student.name.orEmpty()}" + if (!it.mine) " · reading only" else "", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
            state = state, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (ui.loading) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            if (ui.hasOlder) item { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TextButton(onClick = onOlder) { Text("Show earlier messages") } } }
            items(ui.messages, key = { it.id }, contentType = { "message" }) { m -> Bubble(m, t) }
            items(ui.pending, key = { it.key }, contentType = { "message" }) { p -> Bubble(ChatMessage(-1, -1, mine = true, body = p.body), t, waiting = true) }
        }
        ui.error?.let { ErrorNote(it, Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) }
        when {
            t == null -> Unit
            t.canSend -> Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = ui.draft, onValueChange = onDraft, placeholder = { Text("Write a message") }, maxLines = 5,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences), modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                )
                FilledIconButton(onClick = onSend, enabled = ui.draft.isNotBlank() && !ui.sending, modifier = Modifier.size(52.dp)) {
                    if (ui.sending) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Icon(Icons.AutoMirrored.Outlined.Send, "Send")
                }
            }
            else -> Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Lock, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (t.mine) "This chat is closed: the teacher no longer teaches this child." else "You can read this chat but not write in it.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Bubble(m: ChatMessage, t: ChatThread?, waiting: Boolean = false) {
    val mine = m.mine
    val who = if (t != null && !t.mine) (if (m.senderId == t.parent.id) t.parent.name else t.teacher.name) else null
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Surface(
            color = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            contentColor = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = if (mine) 18.dp else 4.dp, bottomEnd = if (mine) 4.dp else 18.dp),
            shadowElevation = 1.dp,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                who?.let { Text(it, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold) }
                Text(m.body, style = MaterialTheme.typography.bodyLarge)
                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (waiting) Icon(Icons.Outlined.Schedule, null, Modifier.size(12.dp))
                    Text(if (waiting) "Waiting for internet" else remember(m.at) { ChatTime.short(m.at) }, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatSheet(ui: NewChatUi, role: String, onSearch: (String) -> Unit, onStart: (Long, Long) -> Unit, onClose: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose) {
        val contacts = ui.contacts
        val below = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp + below), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item("title") { Text("New message", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) }
            item("hint") { Text(if (role == "parent") "Choose your child's teacher." else "Find a student of your classes, then choose the parent.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (role != "parent") item("search") { OutlinedTextField(value = ui.query, onValueChange = onSearch, singleLine = true, placeholder = { Text("Student name") }, leadingIcon = { Icon(Icons.Outlined.Search, null) }, modifier = Modifier.fillMaxWidth()) }
            ui.error?.let { e -> item("error") { ErrorNote(e) } }
            when {
                contacts == null -> item("loading") { store.taleemerp.core.designsystem.SkeletonList(rows = 5, summary = false) }
                contacts.isEmpty() -> item("none") { Text(if (role == "parent") "No teachers are linked to your child's class yet." else "No students found, or their parents do not have a login yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            val people = contacts.orEmpty()
            val keys = uniqueKeys(people, "student") { it.student.id }
            items(people.size, { keys[it] }, { "student" }) { i ->
                val c = people[i]
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(c.student.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        c.student.className?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (c.people.isEmpty()) Text("No teachers linked yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            c.people.forEach { p ->
                                OutlinedButton(onClick = { onStart(c.student.id, p.userId) }, enabled = !ui.busy, modifier = Modifier.heightIn(min = 48.dp)) {
                                    Text(p.name.orEmpty() + (p.role?.let { " · $it" } ?: ""), maxLines = 2)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun initials(name: String) = name.split(Regex("\\s+")).filter { it.isNotBlank() && it.first().isLetter() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

/** "2:05 PM" today, otherwise "12 Dec" (Pakistan time). */
object ChatTime {
    private val tz = TimeZone.getTimeZone("Asia/Karachi")
    /** One formatter per pattern and thread: making a new one for every message made long chats stutter. */
    private val made = object : ThreadLocal<HashMap<String, SimpleDateFormat>>() {
        override fun initialValue() = HashMap<String, SimpleDateFormat>()
    }

    private fun fmt(p: String): SimpleDateFormat = made.get()!!.getOrPut(p) { SimpleDateFormat(p, Locale.ENGLISH).apply { timeZone = tz } }
    private val fraction = Regex("\\.\\d+")
    private val offset = Regex("[+-]\\d{2}:\\d{2}$")

    fun short(iso: String?, now: Date = Date()): String {
        val d = parse(iso) ?: return ""
        val day = fmt("yyyyMMdd")
        return if (day.format(d) == day.format(now)) fmt("h:mm a").format(d) else fmt("d MMM").format(d)
    }

    /** ISO time from the server ("2026-12-11T13:55:00+05:00"); works on Android 6 (no "XXX" pattern there). */
    fun parse(iso: String?): Date? {
        if (iso.isNullOrBlank()) return null
        val noFraction = iso.replace(fraction, "")
        val rfc = when {
            noFraction.endsWith("Z") -> noFraction.dropLast(1) + "+0000"
            offset.containsMatchIn(noFraction) -> noFraction.dropLast(3) + noFraction.takeLast(2)
            else -> noFraction
        }
        return runCatching { fmt("yyyy-MM-dd'T'HH:mm:ssZ").parse(rfc) }.getOrNull()
    }
}
