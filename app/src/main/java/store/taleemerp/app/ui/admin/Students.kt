package store.taleemerp.app.ui.admin

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import store.taleemerp.app.ui.parent.HeroFrame
import store.taleemerp.app.ui.parent.LoadMoreNearEnd
import store.taleemerp.app.ui.parent.NothingHere
import store.taleemerp.app.ui.parent.Paging
import store.taleemerp.app.ui.parent.TitleFrame
import store.taleemerp.app.ui.parent.cardRows
import store.taleemerp.app.ui.parent.part
import store.taleemerp.app.ui.parent.showMore
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.ChipRow
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.MoneyText
import store.taleemerp.core.designsystem.ResponsiveGrid
import store.taleemerp.core.designsystem.RoundIconButton
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.SearchField
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.SwipeAction
import store.taleemerp.core.designsystem.SwipeColors
import store.taleemerp.core.designsystem.SwipeRow
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.rememberSwipedRow
import store.taleemerp.core.designsystem.wholeWords
import store.taleemerp.core.network.ClassOption
import store.taleemerp.core.network.StudentProfile
import store.taleemerp.core.network.StudentRow
import store.taleemerp.core.util.Formats

/** All students in one card, found by name, admission number or a parent's phone. A row is swiped to collect a fee ([onCollect]). */
@Composable
fun StudentsScreen(
    res: Resource<List<StudentRow>>,
    query: String,
    classFilter: Long?,
    classes: List<ClassOption>,
    total: Int,
    hasMore: Boolean,
    onQuery: (String) -> Unit,
    onClass: (Long?) -> Unit,
    onRefresh: () -> Unit,
    onMore: () -> Unit,
    onOpen: (Long) -> Unit,
    onAdmit: (() -> Unit)? = null,
    paging: Paging = Paging(hasMore),
    onCollect: ((Long) -> Unit)? = null,
) {
    val list = rememberLazyListState()
    LoadMoreNearEnd(list, paging, onMore = onMore)
    val swiped = rememberSwipedRow()
    TitleFrame(
        "Students", res, onRefresh, state = list,
        subtitle = if (res.data != null) "%,d %s".format(total, if (total == 1) "student" else "students") else null,
        action = onAdmit?.let { admit -> { RoundIconButton(TkIcons.AddPerson, "New admission", admit) } },
        header = {
            SearchField(query, onQuery, "Name, admission no. or phone")
            if (classes.isNotEmpty()) {
                val options = remember(classes) { listOf<Long?>(null) + classes.map { it.id } }
                ChipRow(options, classFilter, { id -> if (id == null) "All" else classes.firstOrNull { it.id == id }?.name ?: "" }, onClass)
            }
        },
        empty = { it.isEmpty() },
        emptyContent = { NothingHere(TkIcons.Students, "No students found", "Try another name, admission number or phone.") },
    ) { rows ->
        cardRows(rows, "student", { it.id }, padding = PaddingValues(0.dp), between = 0.dp, divider = { ListDivider() }) { s ->
            val collect = onCollect?.let { c -> listOf(SwipeAction("Collect", TkIcons.Wallet, SwipeColors.First) { c(s.id) }) }
            SwipeRow(s.id, collect.orEmpty(), swiped) {
                val text = remember(s) { listOfNotNull(listOfNotNull(classAndRoll(s.className, s.rollNo), s.admissionNo).joinToString(" · ").ifBlank { null }, s.fatherName).joinToString("\n") }
                ListRow(s.name, text = text, picture = { Avatar(s.photo, s.name) }, onClick = { onOpen(s.id) })
            }
        }
        showMore(paging, minHeight = 48.dp, onMore = onMore)
    }
}

/** "Class 5 A, Roll 3". */
private fun classAndRoll(className: String?, roll: Int?): String? = listOfNotNull(className, roll?.let { "Roll $it" }).joinToString(", ").ifBlank { null }

/**
 * One student: the photo on a dark header, this month's attendance, the last result, what is owed and
 * the family. Opens over the list. [onCollect] is there for people who may receive fees, [wayBack] for a student who left.
 */
@Composable
fun StudentScreen(res: Resource<StudentProfile>, schoolName: String?, onRefresh: () -> Unit, onCollect: (() -> Unit)? = null, wayBack: (@Composable () -> Unit)? = null) = HeroFrame(
    "Student", res, onRefresh,
    header = if (wayBack == null) null else ({ wayBack() }),
    hero = { p ->
        Column(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (p == null) { Box(Modifier.size(100.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f))); return@Column }
            Box(Modifier.border(4.dp, Color.White.copy(alpha = 0.2f), CircleShape).padding(4.dp)) { Avatar(p.photo, p.name, 92.dp) }
            Text(p.name, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.headlineSmall, color = Color.White, textAlign = TextAlign.Center)
            Text(listOfNotNull(classAndRoll(p.className, p.rollNo), p.admissionNo).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted, textAlign = TextAlign.Center)
        }
    },
    empty = { it.attendance == null && it.result == null && it.fees == null && it.openInvoices.isEmpty() && it.guardians.isEmpty() && it.emergency == null },
    emptyContent = { NothingHere(TkIcons.Students, "Nothing more yet", "Attendance, results, fees and the family appear here.") },
) { p ->
    val figures = buildList {
        p.attendance?.percent?.let { add(Formats.percent(it) to "Attendance") }
        p.result?.percentage?.let { add(Formats.percent(it) to "Last result") }
        p.result?.position?.let { add(place(it) to "In class") }
    }
    if (figures.isNotEmpty()) part("figures", gap = 0.dp) {
        ResponsiveGrid(figures.size, minItemWidth = 88.dp, maxPerRow = 3, spacing = 10.dp) { i, m ->
            TCard(m, padding = PaddingValues(horizontal = 6.dp, vertical = 14.dp), spacing = 0.dp) {
                Text(figures[i].first, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(figures[i].second, Modifier.fillMaxWidth().wholeWords(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
    p.fees?.let { f ->
        part("fees") {
            TCard(padding = RowsPadding, spacing = 0.dp) {
                val next = p.openInvoices.firstOrNull()
                ListRow(
                    if (f.balance > 0) "${Formats.money(f.balance)} due" else "Fees are paid up",
                    text = when {
                        f.overdue > 0 -> "${Formats.money(f.overdue)} is overdue"
                        next != null -> listOfNotNull(next.title, next.dueDate?.let { "due " + Formats.date(it) }).joinToString(", ")
                        else -> null
                    },
                    picture = { IconTile(TkIcons.Wallet, accent = if (f.overdue > 0) Accent.Red else if (f.balance > 0) Accent.Gold else Accent.Green) },
                    end = if (onCollect != null && f.balance > 0) ({ SoftButton(onClick = onCollect) { Text("Collect") } }) else null,
                )
            }
        }
    }
    val facts = buildList {
        p.attendance?.takeIf { it.total > 0 }?.let { a -> add(Triple(TkIcons.Attendance, "Attendance", "${a.present + a.late} of ${a.total} days this month")) }
        p.result?.let { r -> add(Triple(TkIcons.Star, "Results", listOfNotNull(r.exam, r.percentage?.let { Formats.percent(it) }, r.grade?.let { "grade $it" }).joinToString(", "))) }
    }
    if (facts.isNotEmpty()) part("facts") {
        TCard(padding = RowsPadding, spacing = 0.dp) {
            facts.forEachIndexed { i, (icon, title, text) ->
                if (i > 0) ListDivider()
                ListRow(title, text = text, picture = { IconTile(icon, accent = if (i == 0) Accent.Green else Accent.Gold) })
            }
        }
    }
    if (p.openInvoices.isNotEmpty()) part("invoices") {
        SectionHeader("Unpaid fees")
        TCard(padding = RowsPadding, spacing = 0.dp) {
            p.openInvoices.forEachIndexed { i, inv ->
                if (i > 0) ListDivider(picture = false)
                ListRow(inv.title ?: inv.invoiceNo ?: "Invoice", text = inv.dueDate?.let { (if (inv.overdue) "Was due " else "Due ") + Formats.date(it) }) {
                    MoneyText(Formats.money(inv.balance), style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), color = if (inv.overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
    if (p.guardians.isNotEmpty() || p.emergency != null) part("family") {
        SectionHeader("Family")
        TCard(padding = RowsPadding, spacing = 0.dp) {
            p.guardians.forEachIndexed { i, g ->
                if (i > 0) ListDivider()
                ListRow(g.name, text = listOfNotNull(g.relation?.replaceFirstChar { it.uppercase() }, g.phone).joinToString(", "), picture = { Avatar(null, g.name) }) {
                    ContactIcons(g.name, g.phone, "Assalam-o-Alaikum ${g.name}, this is ${schoolName ?: "the school"} about ${p.name}.")
                }
            }
            p.emergency?.let { e ->
                if (p.guardians.isNotEmpty()) ListDivider()
                ListRow(e.name ?: "Emergency contact", text = listOfNotNull("Emergency contact".takeIf { e.name != null }, e.phone).joinToString(", "), picture = { IconTile(TkIcons.Phone, accent = Accent.Red) }) { ContactIcons(e.name ?: "the emergency contact", e.phone) }
            }
        }
    }
}

/** 1 → "1st", 12 → "12th". */
internal fun place(n: Int): String = "$n" + when {
    n % 100 in 11..13 -> "th"
    n % 10 == 1 -> "st"
    n % 10 == 2 -> "nd"
    n % 10 == 3 -> "rd"
    else -> "th"
}
