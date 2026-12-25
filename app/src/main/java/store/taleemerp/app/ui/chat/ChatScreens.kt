package store.taleemerp.app.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import store.taleemerp.app.ui.admin.pulled
import store.taleemerp.app.ui.motion.AppSheet
import store.taleemerp.app.ui.motion.OpenOver
import store.taleemerp.app.ui.parent.LoadMoreNearEnd
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.Paging
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.uniqueKeys
import store.taleemerp.app.ui.teacher.dayLabel
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.BarButton
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalGoBack
import store.taleemerp.core.designsystem.LocalPageBottom
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.PageWithBar
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RoundIconButton
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SchoolText
import store.taleemerp.core.designsystem.SearchField
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.Selector
import store.taleemerp.core.designsystem.Skeleton
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TextScaleAtMost
import store.taleemerp.core.designsystem.TimeAndMark
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.pressable
import store.taleemerp.core.network.ChatMessage
import store.taleemerp.core.network.ChatThread
import store.taleemerp.core.util.Formats

/** The Chats tab: the list, or one chat over it. Looks for new messages only while it is on the screen. */
@Composable
fun ChatTab(vm: ChatViewModel, role: String, openThread: Long? = null, onOpened: () -> Unit = {}) {
    // Stops with the app in the background as well: a phone in a pocket asks the school for nothing.
    LifecycleStartEffect(Unit) {
        vm.startWatching()
        onStopOrDispose { vm.stopWatching() }
    }
    LaunchedEffect(openThread) { openThread?.let { vm.open(it); onOpened() } }
    val list by vm.list.collectAsStateWithLifecycle()
    val conv by vm.conversation.collectAsStateWithLifecycle()
    val newChat by vm.newChat.collectAsStateWithLifecycle()
    OpenOver(conv, onBack = vm::close, Modifier.fillMaxSize(), name = "chat", under = {
        ChatListScreen(list, role, vm::open, vm::search, vm::setAll, vm::openNewChat, vm::refresh)
    }) { c -> ConversationScreen(c, vm::setDraft, vm::send, vm::loadOlder) }
    NewChatSheet(newChat, role, vm::searchContacts, vm::start, vm::closeNewChat)
}

/* ------------------------------------------------------------ The list */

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
    val error = ui.error?.let { if (ui.off) "Chat has been switched off by the school." else it }
    val threads = ui.threads.takeIf { it.isNotEmpty() || (!ui.loading && error == null) }
    val (res, refresh) = pulled(threads, ui.loading, error, onRetry)
    TitleFrame(
        "Chats", res, refresh,
        action = if (ui.canStart) ({ RoundIconButton(TkIcons.Pen, "New chat", onNew) }) else null,
        header = {
            if (ui.schoolCanRead) Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(TkIcons.Eye, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("The school's owner and principal can read these chats.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SearchField(ui.query, onSearch, "Search chats")
            if (ui.canMonitor) Selector(listOf("My chats", "All chats"), if (ui.all) 1 else 0, { onAll(it == 1) })
        },
        empty = { it.isEmpty() },
        emptyContent = {
            if (ui.query.isNotBlank()) NothingHere(TkIcons.Search, "No chats found", "No chat matches “${ui.query}”.")
            else EmptyState(
                TkIcons.Chat, "No chats yet",
                when {
                    ui.canStart && role == "parent" -> "Write to your child's teacher."
                    ui.canStart -> "Write to a parent of your class."
                    else -> "Chats appear here when someone writes to you."
                },
                Modifier.padding(top = 24.dp),
                action = if (ui.canStart) ({ PrimaryButton("Write a message", onNew, Modifier.padding(horizontal = 24.dp)) }) else null,
            )
        },
    ) { all ->
        cardRows(all, "thread", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { t -> ThreadRow(t) { onOpen(t.id) } }
        if (ui.more) part("more") { Text("These are the newest ${all.size} chats. Search to find older ones.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun ThreadRow(t: ChatThread, onClick: () -> Unit) {
    val time = remember(t.lastMessageAt) { ChatTime.short(t.lastMessageAt) }
    val fresh = t.unread > 0
    ListRow(
        t.title, text = "About ${t.student.name.orEmpty()}", picture = { Avatar(t.title) }, onClick = onClick,
        under = t.lastPreview?.takeIf { it.isNotBlank() }?.let { words ->
            {
                SchoolText(
                    words, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (fresh) FontWeight.SemiBold else null), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = if (fresh) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
    ) {
        TimeAndMark({ Text(time, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }, if (!fresh) null else ({
            Box(Modifier.heightIn(min = 21.dp).widthIn(min = 21.dp).clip(CircleShape).background(LocalTaleemColors.current.button).padding(horizontal = 6.dp, vertical = 2.dp).semantics { contentDescription = "${t.unread} new" }, contentAlignment = Alignment.Center) {
                Text(if (t.unread > 99) "99+" else "${t.unread}", Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = Color.White)
            }
        }))
    }
}

/* ------------------------------------------------------------ One chat */

/** One line of a chat: the day, or a message. [last]: the last of several by the same person, which gets the corner. */
@Immutable
internal sealed class ChatLine(val key: String) {
    class Day(val day: String) : ChatLine("day:$day")
    class Message(key: String, val message: ChatMessage, val first: Boolean, val last: Boolean, val state: String? = null) : ChatLine(key)
}

/** The lines from the newest to the oldest: the list grows upwards, so it opens at its end. */
internal fun chatLines(messages: List<ChatMessage>, pending: List<PendingMessage>): List<ChatLine> {
    // A repeated id from the server must never stop the app (Compose refuses two rows with one key).
    val sent = uniqueKeys(messages, "message") { it.id }
    val waiting = uniqueKeys(pending, "waiting") { it.key }
    val all = messages.mapIndexed { i, m -> Triple(sent[i], m, null as String?) } +
        pending.mapIndexed { i, p -> Triple(waiting[i], ChatMessage(-1, -1, mine = true, body = p.body), if (p.sending) "Sending…" else "Waiting for internet") }
    fun day(m: ChatMessage) = Formats.isoMillis(m.at)?.let(Formats::dayOf)
    fun by(m: ChatMessage) = if (m.mine) -1L else m.senderId
    val lines = mutableListOf<ChatLine>()
    val days = HashSet<String>()
    var shown: String? = null
    all.forEachIndexed { i, (key, m, state) ->
        val d = day(m)
        // A day that comes back out of order is not told twice.
        val newDay = d != null && d != shown
        if (newDay) { shown = d; if (days.add(d!!)) lines += ChatLine.Day(d) }
        val before = all.getOrNull(i - 1)?.second
        val after = all.getOrNull(i + 1)?.second
        val dayAfter = after?.let(::day)
        lines += ChatLine.Message(key, m, first = newDay || before == null || by(before) != by(m), last = after == null || by(after) != by(m) || (dayAfter != null && dayAfter != d), state = state)
    }
    return lines.asReversed().toList()
}

@Composable
fun ConversationScreen(ui: ConversationUi, onDraft: (String) -> Unit, onSend: () -> Unit, onOlder: () -> Unit) {
    val t = ui.thread
    val lines = remember(ui.messages, ui.pending) { chatLines(ui.messages, ui.pending) }
    val list = rememberLazyListState()
    LoadMoreNearEnd(list, Paging(ui.hasOlder && !ui.loading, loading = ui.loadingOlder, failed = ui.olderFailed), rowsBefore = 6, onMore = onOlder)
    // A new message is shown when the person is at the end, or wrote it. Somebody reading further up is left there.
    val newest = (lines.firstOrNull() as? ChatLine.Message)
    LaunchedEffect(newest?.key) { if (newest != null && (newest.message.mine || list.firstVisibleItemIndex <= 2)) list.animateScrollToItem(0) }
    PageWithBar(
        if (t == null) null else ({
            if (t.canSend) WriteBar(ui.draft, ui.sending, onDraft, onSend)
            else Row(Modifier.weight(1f).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(TkIcons.Lock, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(if (t.mine) "This chat is closed: the teacher no longer teaches this child." else "You can read this chat but not write in it.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }),
        Modifier.background(MaterialTheme.colorScheme.background),
    ) {
        Column(Modifier.fillMaxSize()) {
            ChatBar(t)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                if (ui.loading && lines.isEmpty()) ChatSkeleton()
                LazyColumn(
                    Modifier.widthIn(max = 760.dp).fillMaxSize(), list, reverseLayout = true,
                    contentPadding = PaddingValues(start = Dimens.Side, end = Dimens.Side, top = 12.dp, bottom = if (t == null) 12.dp + LocalPageBottom.current else 24.dp),
                ) {
                    ui.error?.let { item("error") { ErrorNote(it, Modifier.padding(top = 10.dp)) } }
                    items(lines.size, { lines[it].key }, { if (lines[it] is ChatLine.Day) "day" else "message" }) { i ->
                        when (val line = lines[i]) {
                            is ChatLine.Day -> DayMark(line.day)
                            is ChatLine.Message -> Bubble(line, t)
                        }
                    }
                    if (ui.hasOlder) item("older") {
                        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) { SoftButton(onClick = onOlder, enabled = !ui.loadingOlder) { Text(if (ui.loadingOlder) "Loading…" else "Show earlier messages") } }
                    }
                }
            }
        }
    }
}

/** Who one writes with, in the middle as in the design; with large text beside the way back. */
@Composable
private fun ChatBar(t: ChatThread?) {
    val back = LocalGoBack.current
    val line = LocalTaleemColors.current.divider
    val large = LocalDensity.current.fontScale > 1.3f
    Box(
        Modifier.fillMaxWidth().drawBehind { drawLine(line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).padding(horizontal = Dimens.Side, vertical = 8.dp),
    ) {
        if (back != null) BarButton(TkIcons.Back, "Back", back, dark = false, Modifier.align(Alignment.CenterStart))
        TextScaleAtMost(1.3f) {
            Column(Modifier.align(Alignment.Center).padding(horizontal = 56.dp).heightIn(min = 48.dp).semantics(mergeDescendants = true) { heading() }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (t != null) {
                    if (!large) Avatar(t.title, 36.dp)
                    Text(t.title, Modifier.padding(top = 3.dp), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("About ${t.student.name.orEmpty()}" + if (!t.mine) ", reading only" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun DayMark(day: String) = Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
    Text(dayLabel(day, Formats.today()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Bubble(l: ChatLine.Message, t: ChatThread?) {
    val m = l.message
    val c = LocalTaleemColors.current
    val who = if (l.first && t != null && !t.mine) (if (m.senderId == t.parent.id) t.parent.name else t.teacher.name) else null
    val time = remember(m.at) { Formats.time(m.at.orEmpty()).orEmpty() }
    val ink = if (m.mine) Color.White else MaterialTheme.colorScheme.onSurface
    val quiet = if (m.mine) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().padding(top = if (l.first) 9.dp else 3.dp).padding(start = if (m.mine) 48.dp else 0.dp, end = if (m.mine) 0.dp else 48.dp), horizontalArrangement = if (m.mine) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 420.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = if (l.last && !m.mine) 6.dp else 20.dp, bottomEnd = if (l.last && m.mine) 6.dp else 20.dp))
                .background(if (m.mine) c.button else MaterialTheme.colorScheme.surface).padding(horizontal = 14.dp, vertical = 9.dp).semantics(mergeDescendants = true) { },
        ) {
            who?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = c.link) }
            SchoolText(m.body, style = MaterialTheme.typography.bodyLarge, color = ink)
            val said = l.state ?: time
            if (said.isNotEmpty()) Text(said, Modifier.align(Alignment.End).padding(top = 1.dp), style = MaterialTheme.typography.labelSmall, color = quiet)
        }
    }
}

/** Where the messages will be. */
@Composable
private fun ChatSkeleton() = Column(Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(Dimens.Side), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    listOf(0.62f to false, 0.5f to false, 0.7f to true, 0.4f to false).forEach { (w, mine) ->
        Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) { Skeleton(Modifier.fillMaxWidth(w).height(52.dp)) }
    }
}

@Composable
private fun RowScope.WriteBar(text: String, sending: Boolean, onText: (String) -> Unit, onSend: () -> Unit) {
    val c = LocalTaleemColors.current
    val style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
    BasicTextField(
        text, onText, Modifier.weight(1f).semantics { contentDescription = "Message" }, textStyle = style, maxLines = 5, cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        decorationBox = { field ->
            Box(Modifier.fillMaxWidth().heightIn(min = 50.dp).clip(RoundedCornerShape(25.dp)).background(c.selectorTrack).padding(horizontal = 20.dp, vertical = 12.dp), contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) Text("Message", style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
                field()
            }
        },
    )
    val can = text.isNotBlank() && !sending
    val press = remember { MutableInteractionSource() }
    Box(
        Modifier.align(Alignment.Bottom).pressable(press, can).size(50.dp).clip(CircleShape).background(c.button.copy(alpha = if (can) 1f else 0.4f))
            .clickable(press, null, enabled = can, role = Role.Button, onClick = onSend).semantics { contentDescription = "Send" },
        contentAlignment = Alignment.Center,
    ) { Icon(TkIcons.Send, null, Modifier.size(24.dp), tint = Color.White) }
}

/* ------------------------------------------------------------ New chat */

/** Somebody a chat can be started with. */
private class Person(val student: Long, val user: Long, val name: String, val text: String)

@Composable
fun NewChatSheet(new: NewChatUi?, role: String, onSearch: (String) -> Unit, onStart: (Long, Long) -> Unit, onClose: () -> Unit) {
    AppSheet(new, onClose) { ui -> NewChat(ui, role, onSearch, onStart) }
}

@Composable
fun NewChat(ui: NewChatUi, role: String, onSearch: (String) -> Unit, onStart: (Long, Long) -> Unit) {
    val family = role == "parent"
    val contacts = ui.contacts
    val people = remember(contacts) {
        contacts.orEmpty().flatMap { c -> c.people.map { p -> Person(c.student.id, p.userId, p.name ?: "Without a name", listOfNotNull(p.role?.replaceFirstChar { it.uppercase() }, if (family) null else "of ${c.student.name}").joinToString(" ") + if (family) "" else c.student.className?.let { ", $it" }.orEmpty()) } }
    }
    // Families without a sign-in cannot be written to; the teacher should know why they are not in the list.
    val without = contacts.orEmpty().filter { it.people.isEmpty() }
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
        part("title") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("New chat", style = MaterialTheme.typography.titleLarge)
                Text(if (family) "Choose your child's teacher." else "Choose a parent of your classes.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!family) part("search") { SearchField(ui.query, onSearch, "Student name") }
        ui.error?.let { e -> part("error") { ErrorNote(e) } }
        when {
            contacts == null -> part("loading") { repeat(4) { Skeleton(Modifier.fillMaxWidth().height(64.dp)) } }
            contacts.isEmpty() && ui.error == null -> part("none") { Text(if (family) "No teachers are linked to your child's class yet." else "No students found.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        // A family sees the teachers of each child under the child's name.
        val groups = if (family) contacts.orEmpty().map { c -> c.student.name to people.filter { it.student == c.student.id } }.filter { it.second.isNotEmpty() } else listOf("" to people)
        groups.forEachIndexed { g, (child, list) ->
            if (family && groups.size > 1) part("child:$g", contentType = "child") { SectionHeader(child) }
            cardRows(list, "person:$g", { "${it.student}-${it.user}" }, contentType = "person", padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { p ->
                ListRow(p.name, text = p.text, picture = { Avatar(p.name) }, onClick = if (ui.busy) null else ({ onStart(p.student, p.user) })) { Icon(TkIcons.Forward, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        if (without.isNotEmpty()) part("without") {
            val names = without.take(6).joinToString(", ") { it.student.name } + if (without.size > 6) " and ${without.size - 6} more" else ""
            Text((if (family) "No teacher is linked yet for: " else "No sign-in for the parents of: ") + names, Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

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
        return if (day.format(d) == day.format(now)) fmt("h:mm a").format(d).lowercase(Locale.ENGLISH) else fmt("d MMM").format(d)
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
