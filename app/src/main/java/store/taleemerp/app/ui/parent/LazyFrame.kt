package store.taleemerp.app.ui.parent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import store.taleemerp.app.net.LocalNoInternet
import store.taleemerp.app.ui.motion.afterArriving
import store.taleemerp.core.data.Resource
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.HeroPage
import store.taleemerp.core.designsystem.LargeTitlePage
import store.taleemerp.core.designsystem.Skeleton
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.cardRow
import store.taleemerp.core.designsystem.rises
import store.taleemerp.core.designsystem.topBarRoom

/*
 * Lists that can grow (students, receipts, notices…). Only the rows on the screen are built, so a
 * school with 1,000 students opens and scrolls as easily as one with 10. The spacing is the
 * same everywhere.
 */

/** Space between the parts of a screen, and how wide they may get on tablets. */
@Immutable
data class ListSpacing(val gap: Dp = 14.dp, val maxWidth: Dp = 728.dp)

private val FrameSpacing = ListSpacing()

/** What every list screen shows around its content: header, the note about a saved copy, grey blocks, error, or that there is nothing. */
private fun <T> LazyListScope.frame(
    resource: Resource<T>,
    data: T?,
    header: (@Composable ColumnScope.() -> Unit)?,
    empty: (T) -> Boolean,
    emptyContent: @Composable () -> Unit,
    content: LazyListScope.(T) -> Unit,
    tellSaved: Boolean,
) {
    if (header != null) part("frame:header") { header() }
    val error = resource.error
    when {
        data == null && error != null -> part("frame:error") { ErrorNote(error) }
        data == null -> part("frame:loading") { repeat(4) { Skeleton(Modifier.fillMaxWidth().height(if (it == 0) 120.dp else 76.dp)) } }
        else -> {
            // Money is always asked fresh: there is no saved copy to speak of, only what went wrong.
            if (error != null && resource.savedAt == null && !resource.fromCache) part("frame:saved") { ErrorNote(error) }
            else if (tellSaved) part("frame:saved") { SavedNote(resource.savedAt) }
            if (empty(data)) part("frame:empty") { emptyContent() } else content(data)
        }
    }
}

/**
 * Whether the page itself says that it shows a saved copy. Without internet the bar at the top says so
 * for the whole app, so only a school's server that does not answer is told here, and not before it is
 * clear which of the two it is. When the internet is back, the page asks again by itself.
 */
@Composable
private fun tellSaved(resource: Resource<*>, onRefresh: () -> Unit): Boolean {
    val offline = LocalNoInternet.current
    val failed = resource.error != null && resource.data != null
    var due by remember { mutableStateOf(false) }
    var wasOffline by remember { mutableStateOf(offline) }
    val again by rememberUpdatedState { if (resource.error != null && !resource.loading) onRefresh() }
    LaunchedEffect(offline) { if (offline) wasOffline = true else if (wasOffline) { wasOffline = false; again() } }
    LaunchedEffect(failed, offline) {
        due = false
        if (failed && !offline) { delay(SURE); due = true }
    }
    return due && failed && !offline
}

/** Longer than it takes to find out that there is no internet at all. */
private const val SURE = 4_000L

/** Pull down to refresh, on a page whose top bar lies over the list: the circle comes out from under the bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RefreshUnderBar(resource: Resource<*>, onRefresh: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberPullToRefreshState()
    val refreshing = resource.loading && resource.data != null
    PullToRefreshBox(
        refreshing, onRefresh, Modifier.fillMaxSize(), state,
        indicator = { PullToRefreshDefaults.Indicator(state, refreshing, Modifier.align(Alignment.TopCenter).padding(top = topBarRoom())) },
    ) { content() }
}

/** A screen with its data: a large title that becomes small in the top bar, loading, error, the saved copy, nothing to show, pull to refresh, and a lazy body. */
@Composable
fun <T> TitleFrame(
    title: String,
    resource: Resource<T>,
    onRefresh: () -> Unit,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
    header: (@Composable ColumnScope.() -> Unit)? = null,
    empty: (T) -> Boolean = { false },
    emptyContent: @Composable () -> Unit = {},
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.(T) -> Unit,
) {
    val data = afterArriving(resource.data)
    val told = tellSaved(resource, onRefresh)
    RefreshUnderBar(resource, onRefresh) {
        LargeTitlePage(title, subtitle = subtitle, action = action, state = state) { frame(resource, data, header, empty, emptyContent, content, told) }
    }
}

/** The same with a dark header over which the content scrolls. [hero] gets null while nothing has come yet. */
@Composable
fun <T> HeroFrame(
    title: String,
    resource: Resource<T>,
    onRefresh: () -> Unit,
    action: (@Composable () -> Unit)? = null,
    bar: (@Composable RowScope.() -> Unit)? = null,
    header: (@Composable ColumnScope.() -> Unit)? = null,
    empty: (T) -> Boolean = { false },
    emptyContent: @Composable () -> Unit = {},
    state: LazyListState = rememberLazyListState(),
    hero: @Composable ColumnScope.(T?) -> Unit,
    content: LazyListScope.(T) -> Unit,
) {
    val data = afterArriving(resource.data)
    val told = tellSaved(resource, onRefresh)
    RefreshUnderBar(resource, onRefresh) {
        HeroPage(title, action = action, bar = bar, state = state, hero = { hero(data) }) { frame(resource, data, header, empty, emptyContent, content, told) }
    }
}

/**
 * One part of a lazy screen: a title, a button, a card. What is inside is spaced like the parts themselves.
 * [rises]: false for what is there before the content is (filters, a loading note), so the first
 * opening waits for the content.
 */
fun LazyListScope.part(key: String, spacing: ListSpacing = FrameSpacing, gap: Dp = spacing.gap, contentType: Any = key, rises: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    item(key, contentType) {
        val m = if (rises && !key.startsWith("frame:")) Modifier.rises(key) else Modifier
        Column(m.widthIn(max = spacing.maxWidth).fillMaxWidth().gapAbove(gap), verticalArrangement = Arrangement.spacedBy(spacing.gap), content = content)
    }
}

/** One card (or line) per entry of [list]. [name] keeps the keys of different lists on a screen apart. */
fun <T> LazyListScope.parts(list: List<T>, name: String, id: (T) -> Any?, spacing: ListSpacing = FrameSpacing, contentType: Any = name, content: @Composable ColumnScope.(T) -> Unit) {
    val keys = uniqueKeys(list, name, id)
    items(list.size, { keys[it] }, { contentType }) { i ->
        Column(Modifier.rises(keys[i]).widthIn(max = spacing.maxWidth).fillMaxWidth().gapAbove(spacing.gap), verticalArrangement = Arrangement.spacedBy(spacing.gap)) { content(list[i]) }
    }
}

/**
 * A grouped white card whose rows are list items of their own: only the rows on screen are built.
 * [padding] is the card's inner padding and [between] the space around each [divider], as in TCard.
 */
fun <T> LazyListScope.cardRows(
    list: List<T>,
    name: String,
    id: (T) -> Any?,
    spacing: ListSpacing = FrameSpacing,
    gap: Dp = spacing.gap,
    padding: PaddingValues = PaddingValues(16.dp),
    between: Dp = 6.dp,
    contentType: Any = name,
    divider: @Composable () -> Unit = { HorizontalDivider() },
    row: @Composable ColumnScope.(T) -> Unit,
) {
    val keys = uniqueKeys(list, name, id)
    items(list.size, { keys[it] }, { contentType }) { i ->
        val first = i == 0
        val last = i == list.lastIndex
        val direction = LocalLayoutDirection.current
        Column(
            // The rows are one card, so they rise together.
            Modifier.rises("card:$name").widthIn(max = spacing.maxWidth).fillMaxWidth()
                .then(if (first) Modifier.gapAbove(gap) else Modifier)
                .cardRow(first, last)
                .padding(
                    start = padding.calculateStartPadding(direction),
                    end = padding.calculateEndPadding(direction),
                    top = if (first) padding.calculateTopPadding() else between,
                    bottom = if (last) padding.calculateBottomPadding() else 0.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(between),
        ) {
            if (!first) divider()
            row(list[i])
        }
    }
}

/**
 * Keys for a lazy list. The server's id keeps a row's state and position when the list changes.
 * Compose stops the app when two rows share a key, so an id that is missing or repeated gets its
 * place in the list added: a mistake in the data must never crash a screen.
 */
internal fun <T> uniqueKeys(list: List<T>, name: String, id: (T) -> Any?): List<String> {
    val seen = HashSet<String>(list.size * 2)
    return list.mapIndexed { i, x ->
        val key = "$name:${id(x) ?: "#$i"}"
        if (seen.add(key)) key else "$key#$i".also { seen.add(it) }
    }
}

/** Space above a part; none when the part turns out to be empty (nothing to show). */
private fun Modifier.gapAbove(gap: Dp): Modifier = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val top = if (p.height == 0) 0 else gap.roundToPx()
    layout(p.width, p.height + top) { p.placeRelative(0, top) }
}

/** How a list that comes in pages stands. */
@Immutable
data class Paging(val more: Boolean, val loading: Boolean = false, val failed: Boolean = false)

/** This list plus the rows of the next page that are not in it yet (rows move between pages when new ones are added). */
fun <T, K> List<T>.plusNew(page: List<T>, id: (T) -> K): List<T> {
    val have = mapTo(HashSet(size * 2)) { id(it) }
    return this + page.filter { have.add(id(it)) }
}

/**
 * Fetches the next page when the person is about [rowsBefore] rows from the end, so the list is
 * ready before they get there. After a failure it waits for a tap on "Show more".
 */
@Composable
fun LoadMoreNearEnd(state: LazyListState, paging: Paging, rowsBefore: Int = 10, onMore: () -> Unit) {
    val latest by rememberUpdatedState(onMore)
    val active = paging.more && !paging.loading && !paging.failed
    LaunchedEffect(state, active) {
        if (!active) return@LaunchedEffect
        // The number of rows while near the end (so a new page that is still short asks for the next), else null.
        snapshotFlow {
            val info = state.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: return@snapshotFlow null
            info.totalItemsCount.takeIf { last >= it - rowsBefore }
        }.collect { near -> if (near != null) latest() }
    }
}

/** The button at the end of a list that comes in pages: progress while loading, and the way to try again. */
fun LazyListScope.showMore(paging: Paging, spacing: ListSpacing = FrameSpacing, label: String = "Show more", minHeight: Dp = Dp.Unspecified, onMore: () -> Unit) {
    if (!paging.more) return
    part("frame:more", spacing) {
        val text: @Composable () -> Unit = { Text(if (paging.loading) "Loading…" else label) }
        val m = Modifier.fillMaxWidth().heightIn(min = minHeight)
        SoftButton(onClick = onMore, modifier = m, enabled = !paging.loading) { text() }
    }
}
