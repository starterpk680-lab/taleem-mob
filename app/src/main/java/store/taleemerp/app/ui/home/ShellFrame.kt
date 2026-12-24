package store.taleemerp.app.ui.home

import store.taleemerp.core.designsystem.LocalUnderStatusBar
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import store.taleemerp.app.navigation.NavItem
import store.taleemerp.app.navigation.QuickAction
import store.taleemerp.app.navigation.RoleNav
import store.taleemerp.app.ui.motion.FirstOpening
import store.taleemerp.app.ui.motion.LocalCovered
import store.taleemerp.app.ui.motion.LocalScreensOnTop
import store.taleemerp.app.ui.motion.OpenOver
import store.taleemerp.app.ui.motion.ScreensOnTop
import store.taleemerp.app.ui.motion.TabPages
import store.taleemerp.core.designsystem.BarTab
import store.taleemerp.core.designsystem.FloatingBarSpace
import store.taleemerp.core.designsystem.FloatingTabBar
import store.taleemerp.core.designsystem.LocalPageBottom
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Motion
import store.taleemerp.core.designsystem.SchoolLogo
import store.taleemerp.core.designsystem.TabLabel
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.rememberBackdrop
import store.taleemerp.core.designsystem.under

/** Opens "All tools" (the whole menu); null where the menu is always there (the side menu). */
val LocalOpenTools = compositionLocalOf<(() -> Unit)?> { null }

/**
 * The app frame. On a phone the tabs float over the page as a capsule, with the green + beside it for
 * people who have something to do ([actions]); it leaves while a screen lies over the tabs. A tablet, a
 * foldable or a phone turned sideways (600dp and wider) gets a side menu instead.
 *
 * Tabs fade into each other and keep their scroll position. Any other screen slides over the tab (or
 * the menu) it was opened from, and Back returns there; Back on a tab goes to Home first.
 *
 * The whole menu ("All tools") is the last tab where there is no +, and a screen opened from the + or
 * from Home where there is one. [topShown]: something is shown in [top], above the page.
 */
@Composable
fun ShellFrame(
    items: List<NavItem>,
    selected: String,
    onSelect: (String) -> Unit,
    online: Boolean,
    schoolName: String?,
    schoolLogo: String?,
    badges: Map<String, Int> = emptyMap(),
    top: @Composable () -> Unit = {},
    topShown: Boolean = false,
    userName: String? = null,
    userRole: String? = null,
    actions: List<QuickAction> = emptyList(),
    /** Pages that draw behind the phone's status bar themselves (a large title or a dark header). */
    edgeToEdge: (key: String) -> Boolean = { false },
    content: @Composable (key: String, wide: Boolean) -> Unit,
) {
    var moreOpen by rememberSaveable { mutableStateOf(false) }
    var openedFromMore by rememberSaveable { mutableStateOf(false) }
    var lastTab by rememberSaveable { mutableStateOf<String?>(null) }
    var plusOpen by rememberSaveable { mutableStateOf(false) }
    val plus = actions.isNotEmpty()
    val (primary, more) = remember(items, plus) { if (plus) items.take(TABS) to items.drop(TABS) else RoleNav.split(items, TABS) }
    val primaryKeys = primary.map { it.key }
    LaunchedEffect(selected, primaryKeys) {
        if (selected in primaryKeys) { lastTab = selected; openedFromMore = false }
    }
    // A screen opened from elsewhere (a tapped notification) takes the place of the menu.
    var shown by rememberSaveable { mutableStateOf(selected) }
    LaunchedEffect(selected) { if (selected != shown) { shown = selected; moreOpen = false } }

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        val wide = maxWidth >= 600.dp
        val home = items.first().key
        val menuIsTab = !plus && more.isNotEmpty()
        // With the side menu every screen is a tab; on a phone only the four at the bottom and More.
        val tab = when {
            wide -> selected
            menuIsTab && moreOpen -> MORE_TAB
            selected in primaryKeys -> selected
            menuIsTab && openedFromMore -> MORE_TAB
            else -> lastTab?.takeIf { it in primaryKeys } ?: home
        }
        val opened = when {
            wide -> null
            plus && (moreOpen || openedFromMore) -> MORE_TAB
            moreOpen || selected in primaryKeys -> null
            else -> selected
        }
        val close: () -> Unit = {
            when {
                opened == MORE_TAB -> { moreOpen = false; openedFromMore = false; if (selected != tab) onSelect(tab) }
                openedFromMore -> moreOpen = true
                else -> onSelect(tab)
            }
        }
        BackHandler(enabled = opened == null && tab != home && !LocalCovered.current) { moreOpen = false; onSelect(home) }

        val menu: @Composable () -> Unit = {
            AllTools(if (plus) items.filter { it.key != home } else more, badges, userName, userRole, schoolName) { picked ->
                // A website page opens over the menu, so the menu stays open under it.
                if (items.firstOrNull { it.key == picked }?.web != true) { openedFromMore = picked !in primaryKeys; moreOpen = false }
                onSelect(picked)
            }
        }
        val screen: @Composable (String) -> Unit = { key ->
            val opening = @Composable { FirstOpening(key) { content(key, wide) } }
            if (edgeToEdge(key)) opening() else BelowStatusBar(opening)
        }
        val strips = !online || topShown

        val body: @Composable (Modifier) -> Unit = { mod ->
            Column(mod) {
                Column(if (strips) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)) else Modifier) {
                    AnimatedVisibility(!online, enter = fadeIn(Motion.quick()), exit = fadeOut(Motion.quick())) { OfflineStrip() }
                    top()
                }
                // What stands above the page has left the room for the clock already.
                val page = if (strips) Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)) else Modifier
                val openTools: (() -> Unit)? = if (wide) null else ({ moreOpen = true })
                CompositionLocalProvider(LocalOpenTools provides openTools, LocalUnderStatusBar provides (!strips && !wide)) {
                    OpenOver(opened, onBack = close, page.weight(1f).fillMaxWidth(), underKey = tab, under = {
                        TabPages(tab, Modifier.fillMaxSize()) { key -> if (key == MORE_TAB) menu() else screen(key) }
                    }) { over ->
                        if (over == MORE_TAB) {
                            OpenOver(selected.takeIf { openedFromMore && !moreOpen }, onBack = { moreOpen = true }, Modifier.fillMaxSize(), under = menu) { key -> screen(key) }
                        } else {
                            // One opened screen leads to another (a notification while Library is open): like a tab.
                            TabPages(over, Modifier.fillMaxSize()) { key -> screen(key) }
                        }
                    }
                }
            }
        }

        if (wide) {
            Row(Modifier.fillMaxSize()) {
                SideMenu(items, selected, onSelect, badges, schoolName, schoolLogo)
                VerticalDivider(color = Color.White.copy(alpha = 0.06f))
                // The menu has left the room for a camera hole at its side already.
                body(Modifier.fillMaxSize().consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)))
            }
        } else {
            val tabs = primary.map { BarTab(it.key, it.tabLabel, iconFor(it.key), badges[it.key] ?: 0) } +
                if (menuIsTab) listOf(BarTab(MORE_TAB, "More", TkIcons.Grid, more.sumOf { badges[it.key] ?: 0 })) else emptyList()
            val onTop = remember { ScreensOnTop() }
            val backdrop = rememberBackdrop()
            val room = FloatingBarSpace + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            Box(Modifier.fillMaxSize().under(backdrop).background(MaterialTheme.colorScheme.background)) {
                CompositionLocalProvider(LocalScreensOnTop provides onTop, LocalPageBottom provides room) {
                    body(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)))
                }
            }
            // While a screen lies over the tabs, the bar is out of the way at the bottom.
            val away = animateFloatAsState(if (onTop.any) 1f else 0f, Motion.push(), label = "tabBarAway")
            val gone by remember { derivedStateOf { away.value >= 1f } }
            if (!gone) {
                FloatingTabBar(
                    tabs, if (plus) tab else tabFor(selected, primaryKeys, moreOpen, openedFromMore, lastTab),
                    onSelect = { key -> if (key == MORE_TAB) moreOpen = true else { moreOpen = false; onSelect(key) } },
                    backdrop, Modifier.align(Alignment.BottomCenter).graphicsLayer { translationY = away.value * size.height },
                    plusOpen = plusOpen, onPlus = if (plus) ({ plusOpen = true }) else null,
                )
            }
            QuickActionsSheet(actions.takeIf { plusOpen && plus }, onClose = { plusOpen = false }, onTools = { plusOpen = false; moreOpen = true }) { key ->
                plusOpen = false
                moreOpen = false
                onSelect(key)
            }
        }
    }
}

/** A page that does not draw behind the phone's status bar itself. */
@Composable
private fun BelowStatusBar(content: @Composable () -> Unit) =
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))) { content() }

@Composable
private fun OfflineStrip() = Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(TkIcons.CloudOff, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Offline — showing saved information", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SideMenu(items: List<NavItem>, selected: String, onSelect: (String) -> Unit, badges: Map<String, Int>, schoolName: String?, schoolLogo: String?) {
    val c = LocalTaleemColors.current
    NavigationRail(
        // Only its own side: the other side (camera hole, phone buttons) belongs to the page.
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)),
        containerColor = c.hero,
        header = { schoolName?.let { SchoolLogo(it, schoolLogo, size = 40.dp, modifier = Modifier.padding(vertical = 8.dp)) } },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            items.forEach { item ->
                NavigationRailItem(
                    selected = selected == item.key,
                    onClick = { onSelect(item.key) },
                    icon = {
                        val n = badges[item.key] ?: 0
                        if (n > 0) BadgedBox(badge = { Badge { Text(if (n > 99) "99+" else n.toString()) } }) { Icon(iconFor(item.key), null) } else Icon(iconFor(item.key), null)
                    },
                    label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TabLabel) },
                    colors = NavigationRailItemDefaults.colors(
                        selectedIconColor = Color.White, selectedTextColor = c.heroIcon, indicatorColor = c.button,
                        unselectedIconColor = c.heroMuted, unselectedTextColor = c.heroMuted,
                    ),
                )
            }
        }
    }
}

private const val TABS = 4

/** The key of the "More" tab, and of the menu it opens. */
const val MORE_TAB = "__more"

/**
 * The bottom tab to light for the open screen. A bottom tab lights itself; More lights while
 * the menu is open or for screens picked from it; any other screen keeps the tab it was
 * opened from (e.g. Receipts opened from the Fees tab keeps Fees lit).
 */
fun tabFor(selected: String, tabs: List<String>, moreOpen: Boolean, openedFromMore: Boolean, lastTab: String?): String = when {
    moreOpen -> MORE_TAB
    selected in tabs -> selected
    openedFromMore || lastTab == null || lastTab !in tabs -> MORE_TAB
    else -> lastTab
}
