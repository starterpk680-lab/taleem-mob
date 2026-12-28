package store.taleemerp.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import store.taleemerp.app.ui.home.CreamButton
import store.taleemerp.app.ui.home.HeroCard
import store.taleemerp.app.ui.home.HomeAction
import store.taleemerp.app.ui.home.HomeActions
import store.taleemerp.app.ui.home.HomeBar
import store.taleemerp.app.ui.home.LocalOpenTools
import store.taleemerp.app.ui.home.LocalUnreadNotifications
import store.taleemerp.app.ui.home.LocalUserRole
import store.taleemerp.app.ui.home.canOpen
import store.taleemerp.app.ui.home.homeHeader
import store.taleemerp.app.ui.parent.HeroFrame
import store.taleemerp.app.ui.parent.InfoCard
import store.taleemerp.app.ui.parent.part
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.BothEnds
import store.taleemerp.core.designsystem.CountCard
import store.taleemerp.core.designsystem.DotFigures
import store.taleemerp.core.designsystem.GoldProgress
import store.taleemerp.core.designsystem.HeroHeadline
import store.taleemerp.core.designsystem.Lamp
import store.taleemerp.core.designsystem.LampLight
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.MoneyTotal
import store.taleemerp.core.designsystem.Pill
import store.taleemerp.core.designsystem.PillTone
import store.taleemerp.core.designsystem.ResponsiveGrid
import store.taleemerp.core.designsystem.RowDivider
import store.taleemerp.core.designsystem.SectionHeader
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.wholeWords
import store.taleemerp.core.network.AdminDashboard
import store.taleemerp.core.network.AttendanceToday
import store.taleemerp.core.network.FeesSummary
import store.taleemerp.core.util.Formats

/**
 * Owner / admin home: who is signed in and the bell on a dark header with the lamp, then the things
 * done most, this month's fees, the numbers of the school and today's attendance. Every figure is one
 * the school's website sent; what it did not send is not there.
 */
@Composable
fun AdminHomeScreen(
    res: Resource<AdminDashboard>,
    name: String?,
    notice: store.taleemerp.core.designsystem.Told?,
    onRefresh: () -> Unit,
    onOpen: (String) -> Unit,
    schoolName: String? = null,
    unread: Boolean = LocalUnreadNotifications.current > 0,
    role: String? = LocalUserRole.current,
) {
    val openTools = LocalOpenTools.current
    HeroFrame(
        "Home", res, onRefresh,
        bar = { HomeBar(name, role, res.data?.date, unread, onProfile = { onOpen("profile") }, onBell = { onOpen("notifications") }) },
        header = homeHeader(notice),
        hero = { d ->
            val place = listOfNotNull(schoolName, d?.branch?.name, d?.session?.name).joinToString(" · ")
            if (place.isNotBlank()) Text(place, style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted)
            LampCard(d?.attendance, canTake = d != null && d.can.markAttendance && canOpen("attendance")) { onOpen("attendance") }
        },
    ) { d ->
        part("quick", gap = 0.dp) { QuickRow(d, onOpen, openTools) }
        d.fees?.let { f -> part("fees") { FeesCard(f, d.date, if (d.can.fees && canOpen("fees")) ({ onOpen("fees") }) else null) } }
        part("counts") { Counts(d, onOpen) }
        d.attendance?.let { a -> part("attendance") { AttendanceCard(a, if (d.can.attendance && canOpen("attendance")) ({ onOpen("attendance") }) else null) } }
        waiting(d, onOpen)
    }
}

/** The lamp, and how far today's registers are. Low, so that the figures of the school are on the first screen. */
@Composable
private fun LampCard(a: AttendanceToday?, canTake: Boolean, onTake: () -> Unit) {
    val density = LocalDensity.current
    val large = density.fontScale > 1.3f
    HeroCard {
        if (!large) Lamp(LampHeight, Modifier.align(Alignment.BottomEnd).padding(end = 8.dp), rememberLampLight())
        Column(
            Modifier.fillMaxWidth(if (large) 1f else 0.7f).heightIn(min = LampHeight).padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = if (large) 16.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        ) {
            // The headline of the design, one size smaller.
            CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * 0.84f)) {
                // The golden words stay together on a line, unless large letters leave no room for that.
                HeroHeadline("Light a lamp of learning, ", if (large) "it lights others" else "it\u00A0lights\u00A0others", ".")
            }
            if (a != null && a.sections > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (a.taken >= a.sections) "All ${a.sections} registers are taken" else "${a.taken} of ${a.sections} registers taken", style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted)
                    GoldProgress(a.taken.toFloat() / a.sections)
                }
                if (canTake && a.taken < a.sections) CreamButton("Take attendance", onTake)
            }
        }
    }
}

private val LampHeight = 104.dp

/** Switched on when Home opens for the first time; breathes a little each time the app comes back to it. */
@Composable
private fun rememberLampLight(): LampLight {
    var lit by rememberSaveable { mutableStateOf(false) }
    val light = remember { LampLight(lit) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(light, lifecycle) { lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { lit = true; light.play() } }
    return light
}

/** The things done most: only what this person may open. */
@Composable
private fun QuickRow(d: AdminDashboard, onOpen: (String) -> Unit, openTools: (() -> Unit)?) {
    val actions = buildList {
        if (d.can.attendance && canOpen("attendance")) add(HomeAction(TkIcons.Attendance, "Attendance") { onOpen("attendance") })
        if (d.can.fees && canOpen("collect")) add(HomeAction(TkIcons.Wallet, "Collect", Accent.Gold) { onOpen("collect") })
        if (canOpen("admit")) add(HomeAction(TkIcons.AddPerson, "Admission") { onOpen("admit") })
        if (size < 3 && d.can.students) add(HomeAction(TkIcons.Students, "Students") { onOpen("students") })
        if (size < 3 && d.can.notices) add(HomeAction(TkIcons.Megaphone, "Notices", Accent.Gold) { onOpen("notices") })
        if (size < 3 && d.can.staff) add(HomeAction(TkIcons.People, "Staff", Accent.Gold) { onOpen("staff") })
        openTools?.let { add(HomeAction(TkIcons.Grid, "More", Accent.Gold, it)) }
    }
    HomeActions(actions)
}

@Composable
private fun FeesCard(f: FeesSummary, date: String, onClick: (() -> Unit)?) = TCard(onClick = onClick, spacing = 4.dp) {
    BothEnds(
        start = { Text("Received in " + Formats.month(date.take(7)).substringBefore(' '), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        end = { if (f.overdueStudents > 0) Pill("${f.overdueStudents} overdue", PillTone.Bad) },
    )
    MoneyTotal(f.month, style = MaterialTheme.typography.headlineMedium)
    Text(if (f.outstanding > 0) "${Formats.money(f.outstanding)} still to come" else "Nothing is owed", Modifier.wholeWords(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private class Count(val label: String, val value: String, val screen: String, val icon: ImageVector, val accent: Accent = Accent.Green)

@Composable
private fun Counts(d: AdminDashboard, onOpen: (String) -> Unit) {
    val counts = buildList {
        d.stats.students?.let { add(Count("Students", "%,d".format(it), "students", TkIcons.Students)) }
        d.stats.staff?.let { add(Count("Staff", "%,d".format(it), "staff", TkIcons.People, Accent.Gold)) }
        d.fees?.let { add(Count("Received today", Formats.money(it.today), "fees", TkIcons.Cash)) }
        d.stats.admissionsMonth?.let { add(Count("Admissions this month", "%,d".format(it), "students", TkIcons.AddPerson)) }
    }
    ResponsiveGrid(counts.size, minItemWidth = 130.dp, maxPerRow = if (counts.size == 3) 3 else 4, spacing = 12.dp) { i, m ->
        val n = counts[i]
        CountCard(n.icon, n.value, n.label, m, n.accent, onClick = if (canOpen(n.screen)) ({ onOpen(n.screen) }) else null)
    }
}

@Composable
private fun AttendanceCard(a: AttendanceToday, onOpen: (() -> Unit)?) {
    SectionHeader("Attendance today", link = if (onOpen != null) "Open" else null, onLink = { onOpen?.invoke() })
    TCard(onClick = onOpen, spacing = 10.dp) {
        a.percent?.let { Text("${Formats.percent(it)} present", style = MaterialTheme.typography.titleMedium) }
        DotFigures(listOf(Triple(PillTone.Good, "${a.present}", "Present"), Triple(PillTone.Bad, "${a.absent}", "Absent"), Triple(PillTone.Info, "${a.leave}", "Leave")))
        if (a.staff != null || a.pending.isNotEmpty()) RowDivider()
        a.staff?.let { Text("Staff: ${it.present} of ${it.total} present", style = MaterialTheme.typography.bodySmall) }
        if (a.pending.isNotEmpty()) Text("Not taken yet: " + a.pending.joinToString(", ") { it.label }, style = MaterialTheme.typography.bodySmall, color = LocalTaleemColors.current.warning)
    }
}

/** What waits for somebody: expenses to approve, homework to check. */
private fun LazyListScope.waiting(d: AdminDashboard, onOpen: (String) -> Unit) {
    val f = d.fees
    val handIns = d.handInsWaiting ?: 0
    if (f?.expensesMonth == null && (f?.pendingExpenses ?: 0) == 0 && handIns == 0) return
    part("waiting") {
        SectionHeader("Also this month")
        val spent = f?.expensesMonth
        val pending = f?.pendingExpenses ?: 0
        if (spent != null || pending > 0) InfoCard(onClick = if (canOpen("expenses")) ({ onOpen("expenses") }) else null) {
            spent?.let { Text("Expenses: ${Formats.money(it)}", Modifier.wholeWords(), style = MaterialTheme.typography.bodyMedium) }
            if (pending > 0) Text(if (pending == 1) "1 expense is waiting for approval" else "$pending expenses are waiting for approval", style = MaterialTheme.typography.bodySmall, color = LocalTaleemColors.current.warning)
        }
        if (handIns > 0) Text(if (handIns == 1) "1 homework hand-in is waiting for a teacher to check." else "$handIns homework hand-ins are waiting for teachers to check.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
