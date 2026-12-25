package store.taleemerp.app.ui.school

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import store.taleemerp.app.ui.parent.HeroFrame
import store.taleemerp.app.ui.parent.MonthBar
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.parts
import store.taleemerp.app.ui.teacher.NoticeStrip
import store.taleemerp.app.ui.teacher.dayLabel
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.Avatar
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.DotFigures
import store.taleemerp.core.designsystem.FieldLabel
import store.taleemerp.core.designsystem.FormPage
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.InputShape
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.MoneyText
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SchoolText
import store.taleemerp.core.designsystem.SearchField
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.SmallAction
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TextScaleAtMost
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.Told
import store.taleemerp.core.designsystem.rowEnd
import store.taleemerp.core.network.AdminExamRow
import store.taleemerp.core.network.AdminExamsPage
import store.taleemerp.core.network.Borrower
import store.taleemerp.core.network.CertificatesPage
import store.taleemerp.core.network.ChildLibrary
import store.taleemerp.core.network.ClassesPage
import store.taleemerp.core.network.EventsPage
import store.taleemerp.core.network.InventoryPage
import store.taleemerp.core.network.InventoryRow
import store.taleemerp.core.network.LibraryBookRow
import store.taleemerp.core.network.LibraryPage
import store.taleemerp.core.util.Formats

internal fun range(from: String?, to: String?): String = when {
    from == null -> ""
    to == null || to == from -> Formats.date(from)
    from.take(7) == to.take(7) -> "${from.takeLast(2).trimStart('0')}–${Formats.date(to)}"
    from.take(4) == to.take(4) -> "${Formats.dayMonth(from)} – ${Formats.date(to)}"
    else -> "${Formats.date(from)} – ${Formats.date(to)}"
}

private fun label(s: String) = s.replaceFirstChar { it.uppercase() }

/** A date in the look of a [store.taleemerp.core.designsystem.TextInput]: a tap opens the calendar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateButton(label: String, value: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val c = LocalTaleemColors.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FieldLabel(label)
        Row(
            Modifier.fillMaxWidth().heightIn(min = Dimens.Button).clip(InputShape).background(MaterialTheme.colorScheme.surface).border(1.5.dp, c.border, InputShape)
                .clickable(role = Role.Button) { open = true }.semantics { contentDescription = "$label, ${Formats.date(value)}" }.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(Formats.date(value), Modifier.weight(1f).clearAndSetSemantics { }, style = MaterialTheme.typography.bodyLarge)
            Icon(TkIcons.Calendar, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (open) {
        val fmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).apply { timeZone = TimeZone.getTimeZone("UTC") } }
        val state = rememberDatePickerState(initialSelectedDateMillis = fmt.parse(value)?.time)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton(onClick = { state.selectedDateMillis?.let { onPick(fmt.format(java.util.Date(it))) }; open = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

/* ------------------------------------------------------------ Calendar */

private fun eventLook(type: String): Pair<ImageVector, Accent> = when (type) {
    "holiday" -> TkIcons.Moon to Accent.Green
    "ptm", "meeting" -> TkIcons.People to Accent.Gold
    "sports" -> TkIcons.Star to Accent.Gold
    "exam" -> TkIcons.Pen to Accent.Red
    else -> TkIcons.Calendar to Accent.Green
}

/** The school's days of one month: holidays, meetings, events. */
@Composable
fun CalendarScreen(res: Resource<EventsPage>, month: String, onRefresh: () -> Unit, onShift: (Int) -> Unit) {
    HeroFrame(
        "Calendar", res, onRefresh,
        hero = { d ->
            val n = d?.events?.size
            MonthBar(month, when (n) { null -> " "; 0 -> "Nothing planned"; 1 -> "1 entry"; else -> "$n entries" }, onShift)
        },
        empty = { it.events.isEmpty() }, emptyContent = { NothingHere(TkIcons.Calendar, "Nothing this month", "Holidays, events and meetings appear here.") },
    ) { d ->
        cardRows(d.events, "event", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { e ->
            val (icon, accent) = eventLook(e.type)
            val days = if (e.endsOn != e.startsOn) range(e.startsOn, e.endsOn) else dayLabel(e.startsOn, d.today)
            ListRow(
                e.title, text = listOfNotNull(days, listOfNotNull(e.startTime, e.endTime).joinToString("–").ifBlank { null }, e.location).joinToString(", "),
                picture = { IconTile(icon, accent = accent) },
                under = e.description?.takeIf { it.isNotBlank() }?.let { words -> { SchoolText(words, Modifier.fillMaxWidth().padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium) } },
            ) { Text(d.types[e.type] ?: label(e.type), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/* ------------------------------------------------------------ Library */

/** The books a child has at home, and those it brought back. */
@Composable
fun ChildLibraryScreen(res: Resource<ChildLibrary>, header: @Composable () -> Unit, onRefresh: () -> Unit) {
    TitleFrame("Library", res, onRefresh, header = { header() }, empty = { it.data.isEmpty() }, emptyContent = {
        NothingHere(TkIcons.Library, "No library books", "Books borrowed from the school library appear here with their return date.")
    }) { d ->
        val (back, out) = d.data.partition { it.returnedOn != null }
        if (out.isNotEmpty()) part("out") { SectionHeader("At home now") }
        cardRows(out, "book", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { b ->
            ListRow(
                b.title.orEmpty(), text = b.author, picture = { IconTile(TkIcons.Book, accent = if (b.overdue) Accent.Red else Accent.Green) },
                under = { Text("Return by ${Formats.date(b.dueOn)}", style = MaterialTheme.typography.bodyMedium, color = if (b.overdue) LocalTaleemColors.current.danger else MaterialTheme.colorScheme.onSurface) },
            ) {
                Column(horizontalAlignment = rowEnd()) {
                    if (b.overdue) Pill("Overdue", PillTone.Bad)
                    if (b.fine > 0) MoneyText("Fine ${Formats.money(b.fine)}", style = MaterialTheme.typography.bodySmall, color = LocalTaleemColors.current.danger)
                }
            }
        }
        if (back.isNotEmpty()) part("back") { SectionHeader("Returned") }
        cardRows(back, "returned", { it.id }, contentType = "book", padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { b ->
            ListRow(b.title.orEmpty(), text = listOfNotNull(b.author, "Returned ${Formats.date(b.returnedOn)}").joinToString("\n"), picture = { IconTile(TkIcons.Book) }) {
                if (b.fine > 0) MoneyText("Fine ${Formats.money(b.fine)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The library's desk: what is out, and the books to give out. [returning]: books whose return is being saved. */
@Composable
fun LibraryDeskScreen(res: Resource<LibraryPage>, search: String, notice: Told?, onSearch: (String) -> Unit, onRefresh: () -> Unit, onIssue: (LibraryBookRow) -> Unit, onReturn: (Long) -> Unit, returning: Set<Long> = emptySet()) {
    TitleFrame("Library", res, onRefresh, header = {
        NoticeStrip(notice)
        SearchField(search, onSearch, "Book title or author")
    }) { d ->
        if (search.isBlank()) {
            part("stats") {
                TCard(padding = PaddingValues(vertical = 14.dp, horizontal = 4.dp)) {
                    DotFigures(listOf(Triple(PillTone.Good, "${d.stats.titles}", "Titles"), Triple(PillTone.Info, "${d.stats.out}", "Out"), Triple(PillTone.Bad, "${d.stats.overdue}", "Overdue")))
                }
            }
            if (d.issues.isNotEmpty()) part("out-title") { SectionHeader("Books out now") }
            cardRows(d.issues, "out", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { x ->
                ListRow(
                    x.book.orEmpty(), text = x.borrower, picture = { IconTile(TkIcons.Book, accent = if (x.overdue) Accent.Red else Accent.Green) },
                    under = {
                        val bad = LocalTaleemColors.current.danger
                        Text("Due ${Formats.date(x.dueOn)}" + if (x.fine > 0) ", fine ${Formats.money(x.fine)}" else "", style = MaterialTheme.typography.bodySmall, color = if (x.overdue) bad else MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    end = if (d.can.issue) ({ SmallAction("Returned", { onReturn(x.id) }, enabled = x.id !in returning) }) else null,
                )
            }
        }
        part("books-title") {
            SectionHeader("Books")
            if (d.books.data.isEmpty()) Text(if (search.isBlank()) "Books added on the website appear here." else "No book matches “$search”.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        cardRows(d.books.data, "book", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { b ->
            ListRow(
                b.title, text = listOfNotNull(b.author, b.accessionNo?.let { "No.\u00A0$it" }).joinToString(", "), picture = { IconTile(TkIcons.Book, accent = Accent.Gold) },
                under = { Text("${b.available} of ${b.copies} on the shelf", style = MaterialTheme.typography.bodySmall, color = if (b.available > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant) },
                end = if (d.can.issue && b.available > 0) ({ SmallAction("Give out", { onIssue(b) }) }) else null,
            )
        }
        // The app gets the first page of the books; the others are found by searching.
        if (d.books.lastPage > 1) part("rest") { Text("Showing ${d.books.data.size} of ${d.books.total} books. Search to find the others.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Who takes the book, and until when. */
@Composable
fun IssueForm(ui: IssueUi, onQuery: (String) -> Unit, onPick: (Borrower) -> Unit, onDue: (String) -> Unit, onSave: () -> Unit) {
    FormPage("Give out a book", bar = {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ui.save.error?.let { Text(it, Modifier.padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            PrimaryButton(ui.who?.let { "Give to ${it.name}" } ?: "Choose who takes it", onSave, Modifier.fillMaxWidth(), loading = ui.save.busy, enabled = ui.who != null && !ui.save.busy)
        }
    }) {
        TCard(padding = RowsPadding) { ListRow(ui.book.title, text = listOfNotNull(ui.book.author, ui.book.accessionNo?.let { "No.\u00A0$it" }).joinToString(", "), picture = { IconTile(TkIcons.Book, accent = Accent.Gold) }) }
        SearchField(ui.query, onQuery, "Student or staff name")
        val who = ui.who
        val people = if (who != null) listOf(who) else ui.found
        if (people.isNotEmpty()) TCard(padding = RowsPadding, spacing = 0.dp) {
            people.forEachIndexed { i, b ->
                if (i > 0) ListDivider()
                ListRow(b.name, text = b.detail, picture = { Avatar(b.name) }, onClick = if (who == null) ({ onPick(b) }) else null) { if (who != null) Icon(TkIcons.Tick, "Chosen", tint = LocalTaleemColors.current.link) }
            }
        } else if (ui.query.isBlank()) Text("Type at least two letters of the name.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TCard { DateButton("Return by", ui.due, onDue) }
    }
}

/* ------------------------------------------------------------ Owner views */

@Composable
fun CertificatesScreen(res: Resource<CertificatesPage>, onRefresh: () -> Unit) {
    TitleFrame("Certificates", res, onRefresh, subtitle = "Issuing and printing stay on the website.", empty = { it.issued.data.isEmpty() }, emptyContent = {
        NothingHere(TkIcons.Certificate, "No certificates yet", "Certificates issued on the website appear here.")
    }) { d ->
        cardRows(d.issued.data, "certificate", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { c ->
            ListRow(c.student ?: c.title.orEmpty(), text = listOfNotNull(c.title.takeIf { c.student != null }, c.serialNo?.let { "No.\u00A0$it" }).joinToString(", "), picture = { IconTile(TkIcons.Certificate, accent = Accent.Gold) }) {
                c.issuedOn?.let { Text(Formats.dayMonth(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        if (d.issued.lastPage > 1) part("rest") { Text("The latest ${d.issued.data.size} of ${d.issued.total}. All of them are on the website.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** The school's stock. What runs low stands first. */
@Composable
fun InventoryScreen(res: Resource<InventoryPage>, onRefresh: () -> Unit) {
    val items = res.data?.items.orEmpty()
    val low = remember(items) { items.filter { it.low } }
    val groups = remember(items) { items.filterNot { it.low }.groupBy { it.category ?: "Other" }.toList() }
    TitleFrame("Inventory", res, onRefresh, empty = { it.items.isEmpty() }, emptyContent = { NothingHere(TkIcons.Box, "No items", "Stock items added on the website appear here.") }) {
        if (low.isNotEmpty()) part("low") { SectionHeader("Running low") }
        cardRows(low, "low", { it.id }, contentType = "item", padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { StockLine(it) }
        groups.forEach { (category, list) ->
            part("group:$category", contentType = "group") { SectionHeader(category) }
            cardRows(list, "item:$category", { it.id }, contentType = "item", padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { StockLine(it) }
        }
    }
}

@Composable
private fun StockLine(x: InventoryRow) = ListRow(
    x.name, text = listOfNotNull(x.category.takeIf { x.low }, x.location, "At least ${Formats.number(x.minStock)}".takeIf { x.low && x.minStock > 0 }).joinToString(", "),
    picture = { IconTile(TkIcons.Box, accent = if (x.low) Accent.Red else Accent.Green) },
) { Text("${Formats.number(x.stock)} ${x.unit.orEmpty()}".trim(), style = MaterialTheme.typography.titleMedium, color = if (x.low) LocalTaleemColors.current.danger else MaterialTheme.colorScheme.onSurface) }

/** Each class with its sections, their teacher and room. */
@Composable
fun ClassesScreen(res: Resource<ClassesPage>, onRefresh: () -> Unit) {
    TitleFrame("Classes", res, onRefresh, empty = { it.classes.isEmpty() }, emptyContent = { NothingHere(TkIcons.Building, "No classes", "Classes and sections set up on the website appear here.") }) { d ->
        parts(d.classes, "class", { it.id }) { c ->
            TCard(padding = RowsPadding, spacing = 0.dp) {
                Text(c.name, Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = if (c.sections.isEmpty()) 14.dp else 6.dp), style = MaterialTheme.typography.titleLarge)
                c.sections.forEachIndexed { i, s ->
                    if (i > 0) ListDivider()
                    ListRow(s.classTeacher ?: "No class teacher", text = listOfNotNull("Section ${s.name}", s.room?.takeIf { it.isNotBlank() }?.let { "Room $it" }).joinToString(", "), picture = { SectionBadge(s.name) })
                }
            }
        }
    }
}

/** "A" in the round place where other rows have a picture. */
@Composable
private fun SectionBadge(name: String) = Box(Modifier.size(42.dp).clip(CircleShape).background(LocalTaleemColors.current.tile), contentAlignment = Alignment.Center) {
    TextScaleAtMost(1.2f) { Text(name.take(3), Modifier.clearAndSetSemantics { }, style = MaterialTheme.typography.titleSmall, color = LocalTaleemColors.current.link, maxLines = 1) }
}

/** The exams of this session: those still open with their next step, then those the parents have. */
@Composable
fun AdminExamsScreen(res: Resource<AdminExamsPage>, onRefresh: () -> Unit, onOpen: ((Long) -> Unit)? = null) {
    TitleFrame("Exams", res, onRefresh, empty = { it.exams.isEmpty() }, emptyContent = { NothingHere(TkIcons.Star, "No exams this session", "Exams created on the website appear here.") }) { d ->
        val (sent, open) = d.exams.partition { it.publishedAt != null }
        parts(open, "exam", { it.id }) { e ->
            TCard(spacing = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconTile(TkIcons.Star, accent = Accent.Gold)
                    Column(Modifier.weight(1f)) {
                        Text(e.name, style = MaterialTheme.typography.titleLarge)
                        Text(examLine(e), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                DotFigures(listOf(Triple(PillTone.Info, "${e.papers}", "Papers"), Triple(PillTone.Good, "${e.marksEntered}", "Marks"), Triple(PillTone.Warn, "${e.results}", "Results")))
                onOpen?.let { SoftButton(onClick = { it(e.id) }, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Touch)) { Text(if (e.results > 0) "Check and publish" else "Work out results") } }
            }
        }
        if (sent.isNotEmpty()) part("sent") { SectionHeader("Finished") }
        cardRows(sent, "sent", { it.id }, padding = RowsPadding, between = 0.dp, divider = { ListDivider() }) { e ->
            ListRow(e.name, text = examLine(e), picture = { IconTile(TkIcons.Star) }, onClick = onOpen?.let { { it(e.id) } }) { Pill("Published", PillTone.Good) }
        }
    }
}

private fun examLine(e: AdminExamRow) = listOfNotNull(e.typeLabel, range(e.startDate, e.endDate).ifBlank { null }).joinToString(", ")
