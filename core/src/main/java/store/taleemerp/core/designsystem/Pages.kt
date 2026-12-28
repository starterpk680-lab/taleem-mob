package store.taleemerp.core.designsystem

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.Window
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import java.util.WeakHashMap

/** Height of the top bar of a page, below the phone's status bar. */
val TopBarHeight = 64.dp

/**
 * The room a page leaves free at its end, so its last line can be scrolled out from under the
 * floating tab bar and the phone's own buttons. 0 where nothing lies over the page.
 */
val LocalPageBottom = compositionLocalOf { 0.dp }

/** Goes back to the screen under this one; null on a screen that lies under no other (a tab). */
val LocalGoBack = staticCompositionLocalOf<(() -> Unit)?> { null }

/** False where something else (a note above the page, the side menu) lies under the phone's clock. */
val LocalUnderStatusBar = compositionLocalOf { true }

/** Room the top bar of a page takes, with the phone's status bar: where a pulled-down list shows its circle. */
@Composable
fun topBarRoom(): Dp = TopBarHeight + WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()

/**
 * A page with [bar] at its end ("Save"): the bar stands above the floating tab bar, or above the
 * keyboard. Without a bar the page itself reaches the end of the screen.
 */
@Composable
fun PageWithBar(bar: (@Composable RowScope.() -> Unit)?, modifier: Modifier = Modifier, page: @Composable () -> Unit) {
    val room = LocalPageBottom.current
    Column(modifier.fillMaxSize().then(if (bar != null) Modifier.windowInsetsPadding(WindowInsets(bottom = room)) else Modifier).imePadding()) {
        Box(Modifier.weight(1f).fillMaxWidth()) { CompositionLocalProvider(LocalPageBottom provides if (bar != null) 0.dp else room, content = page) }
        if (bar != null) StickyBar(content = bar)
    }
}

/** The bar of a page that does not scroll under it: the way back and a small title. */
@Composable
fun PageBar(title: String, modifier: Modifier = Modifier, onBack: (() -> Unit)? = LocalGoBack.current, action: (@Composable () -> Unit)? = null) =
    Box(modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).height(TopBarHeight)) {
        BarInside(title, dark = false, onBack, action)
    }

/**
 * A page to fill in: the title always small in the bar, the fields below it, the button at the end
 * ([bar]). A form is short, so all of it is built at once.
 */
@Composable
fun FormPage(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = LocalGoBack.current,
    action: (@Composable () -> Unit)? = null,
    bar: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) = PageWithBar(bar, modifier.background(MaterialTheme.colorScheme.background)) {
    Column(Modifier.fillMaxSize()) {
        PageBar(title, onBack = onBack, action = action)
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                Modifier.widthIn(max = PageWidth + Dimens.Side * 2).fillMaxWidth().padding(start = Dimens.Side, end = Dimens.Side, bottom = Dimens.Side + LocalPageBottom.current),
                verticalArrangement = Arrangement.spacedBy(Dimens.Gap), content = content,
            )
        }
    }
}

/**
 * A page with a large title that scrolls away while the same title, small and centred, fades into a
 * frosted top bar. The bar costs nothing while the page has not been scrolled. [bottom] is the room to
 * leave at the end of the list. The page draws behind the phone's status bar itself.
 */
@Composable
fun LargeTitlePage(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = LocalGoBack.current,
    action: (@Composable () -> Unit)? = null,
    state: LazyListState = rememberLazyListState(),
    bottom: Dp = LocalPageBottom.current + Dimens.Side,
    content: LazyListScope.() -> Unit,
) {
    val page = MaterialTheme.colorScheme.background
    val backdrop = rememberBackdrop()
    // The large title is gone when the list has moved by most of its height.
    val scrolled by remember(state) {
        derivedStateOf {
            val first = state.layoutInfo.visibleItemsInfo.firstOrNull()
            state.firstVisibleItemIndex > 0 || (first != null && state.firstVisibleItemScrollOffset > first.size * 0.6f)
        }
    }
    BarOver(
        modifier.fillMaxSize().background(page),
        bar = { TopBar(title, scrolled, backdrop, page, onBack = onBack, action = action) },
    ) { top ->
        LazyColumn(Modifier.fillMaxSize().under(backdrop).background(page), state, PaddingValues(start = Dimens.Side, end = Dimens.Side, top = top, bottom = bottom), horizontalAlignment = Alignment.CenterHorizontally) {
            item(TITLE, TITLE) {
                Column(Modifier.widthIn(max = PageWidth).fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 2.dp)) {
                    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge.titleScaled(), color = MaterialTheme.colorScheme.onSurface)
                    if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            content()
        }
    }
}

/**
 * A page with a dark header ([hero]) over which a rounded sheet with the content scrolls. The header
 * stays where it is and is covered; the bar with the back button and the title always stays visible.
 * [bar] takes the place of these three (Home: who is signed in, and the bell).
 */
@Composable
fun HeroPage(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = LocalGoBack.current,
    action: (@Composable () -> Unit)? = null,
    bar: (@Composable RowScope.() -> Unit)? = null,
    state: LazyListState = rememberLazyListState(),
    bottom: Dp = LocalPageBottom.current + Dimens.Side,
    hero: @Composable ColumnScope.() -> Unit,
    content: LazyListScope.() -> Unit,
) {
    val page = MaterialTheme.colorScheme.background
    val c = LocalTaleemColors.current
    val backdrop = rememberBackdrop()
    // The bar gets its colour when the sheet reaches it. Before that nothing lies under it but the header
    // itself, and a coloured bar would stand out against the rest of the header.
    val reach = with(LocalDensity.current) { (topBarRoom() + SheetEdge).toPx() }
    val covered by remember(state, reach) {
        derivedStateOf {
            val first = state.layoutInfo.visibleItemsInfo.firstOrNull()
            state.firstVisibleItemIndex > 0 || (first != null && first.size - state.firstVisibleItemScrollOffset <= reach)
        }
    }
    if (LocalUnderStatusBar.current) WhiteStatusIcons()
    BarOver(
        modifier.fillMaxSize().background(page),
        bar = { TopBar(title, covered, backdrop, c.heroEnd, dark = true, solidity = 0.82f, onBack = onBack, action = action, bar = bar) },
    ) { top ->
        LazyColumn(Modifier.fillMaxSize().under(backdrop).background(page), state, PaddingValues(start = Dimens.Side, end = Dimens.Side, bottom = bottom), horizontalAlignment = Alignment.CenterHorizontally) {
            item(TITLE, TITLE) {
                Box(
                    Modifier.edgeToEdge(Dimens.Side).fillMaxWidth()
                        // Stays in its place while the list moves on, and is drawn only down to the edge of the sheet.
                        .graphicsLayer { translationY = scrolledBy(state).toFloat() }
                        .drawWithContent { clipRect(bottom = size.height - scrolledBy(state)) { this@drawWithContent.drawContent() } }
                        .heroGradient()
                        .padding(top = top, start = 20.dp, end = 20.dp, bottom = SheetEdge + 20.dp),
                    contentAlignment = Alignment.TopCenter,
                ) { Column(Modifier.widthIn(max = PageWidth).fillMaxWidth(), content = hero) }
            }
            // The round top of the sheet lies over the lowest part of the header.
            item(SHEET, SHEET) {
                Box(
                    Modifier.edgeToEdge(Dimens.Side).fillMaxWidth().layout { measurable, constraints ->
                        val h = SheetEdge.roundToPx()
                        val p = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                        layout(p.width, 0) { p.place(0, -h) }
                    }.clip(SheetShape).background(page),
                )
            }
            content()
        }
    }
}

private fun scrolledBy(state: LazyListState): Int = if (state.firstVisibleItemIndex == 0) state.firstVisibleItemScrollOffset else 0

/** As wide as the page, over the space [side] that the list keeps free at its sides. */
private fun Modifier.edgeToEdge(side: Dp) = layout { measurable, constraints ->
    val s = side.roundToPx()
    val p = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth + 2 * s))
    layout(constraints.maxWidth, p.height) { p.place(-s, 0) }
}

/** On a tablet nothing gets wider than this. */
private val PageWidth = 728.dp
private val SheetEdge = 28.dp
private const val TITLE = "page:title"
private const val SHEET = "page:sheet"

/** [page] with [bar] on top of it; the page is told how high the bar is, so its content starts below it. */
@Composable
private fun BarOver(modifier: Modifier, bar: @Composable () -> Unit, page: @Composable (top: Dp) -> Unit) = SubcomposeLayout(modifier) { constraints ->
    val b = subcompose("bar", bar).map { it.measure(constraints.copy(minHeight = 0)) }
    val top = b.maxOf { it.height }.toDp()
    val p = subcompose("page") { page(top) }.map { it.measure(constraints) }
    layout(constraints.maxWidth, constraints.maxHeight) {
        p.forEach { it.place(0, 0) }
        b.forEach { it.place(0, 0) }
    }
}

@Composable
private fun TopBar(
    title: String,
    shown: Boolean,
    backdrop: Backdrop,
    tint: Color,
    dark: Boolean = false,
    solidity: Float = 0.78f,
    onBack: (() -> Unit)?,
    action: (@Composable () -> Unit)?,
    bar: (@Composable RowScope.() -> Unit)? = null,
) {
    val there = animateFloatAsState(if (shown) 1f else 0f, Motion.quick(), label = "topBar")
    val line = LocalTaleemColors.current.divider
    Box(
        Modifier.fillMaxWidth().frosted(backdrop, tint, RectangleShape, solidity) { there.value }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).height(TopBarHeight),
    ) {
        if (bar != null) TextScaleAtMost(1.3f) {
            Row(barWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), content = bar)
        } else BarInside(title, dark, onBack, action, if (dark) null else ({ there.value }))
        if (!dark) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(Dimens.Hairline).graphicsLayer { alpha = there.value }.background(line))
    }
}

/** On a tablet as wide as the content below it. */
private fun BoxScope.barWidth() = Modifier.align(Alignment.Center).widthIn(max = PageWidth + Dimens.Side * 2).fillMaxSize().padding(horizontal = Dimens.Side)

/** Back button, small title in the middle, button on the right. [share]: how much of the title is there; its large copy is read already. */
@Composable
private fun BoxScope.BarInside(title: String, dark: Boolean, onBack: (() -> Unit)?, action: (@Composable () -> Unit)?, share: (() -> Float)? = null) = Box(barWidth()) {
    if (onBack != null) BarButton(TkIcons.Back, "Back", onBack, dark, Modifier.align(Alignment.CenterStart))
    TextScaleAtMost(1.3f) {
        Text(
            title,
            Modifier.align(Alignment.Center).padding(horizontal = 56.dp).then(
                if (share == null) Modifier.semantics { heading() }
                else Modifier.graphicsLayer { alpha = share(); translationY = 8.dp.toPx() * (1f - share()) }.clearAndSetSemantics { },
            ),
            color = if (dark) Color.White else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
    if (action != null) Box(Modifier.align(Alignment.CenterEnd)) { action() }
}

/** Round button in a top bar, 44 dp: white on a light page, see-through white on a dark header. */
@Composable
fun BarButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit, dark: Boolean, modifier: Modifier = Modifier) {
    if (!dark) { RoundIconButton(icon, description, onClick, modifier = modifier); return }
    val press = remember { MutableInteractionSource() }
    Box(
        modifier.pressable(press).size(Dimens.Touch).clip(CircleShape).background(Color.White.copy(alpha = 0.14f))
            .clickable(press, null, role = Role.Button, onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
}

/* ------------------------------------------------------------ Status bar */

/** What lies behind the clock and battery: how many pages with a dark top, and over them a [strip] (true: a dark one). */
private class Tops(var dark: Int = 0, var strip: Boolean? = null)

private val tops = WeakHashMap<Window, Tops>()

@Composable
private fun StatusIcons(key: Any?, come: Tops.() -> Unit, go: Tops.() -> Unit) {
    val window = LocalContext.current.activity()?.window ?: return
    val view = LocalView.current
    val darkTheme = LocalTaleemColors.current.dark
    DisposableEffect(window, darkTheme, key) {
        val icons = WindowCompat.getInsetsController(window, view)
        val here = tops.getOrPut(window) { Tops() }
        val show = { icons.isAppearanceLightStatusBars = !(here.strip ?: (here.dark > 0 || darkTheme)) }
        here.come()
        show()
        onDispose { here.go(); show() }
    }
}

/**
 * The clock and battery are white while a page with a dark top is on the screen. Counted, because
 * two such pages are there at once while one slides over the other.
 */
@Composable
fun WhiteStatusIcons() = StatusIcons(null, { dark++ }, { dark-- })

/** A strip lies behind the clock, over whatever page is there: its colour alone decides. */
@Composable
fun StatusIconsOnStrip(white: Boolean) = StatusIcons(white, { strip = white }, { strip = null })

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}
