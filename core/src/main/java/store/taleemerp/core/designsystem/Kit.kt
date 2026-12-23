package store.taleemerp.core.designsystem

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import store.taleemerp.core.util.Formats
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Building blocks of every screen (docs/DESIGN.md). They take all colours, sizes and corners from
 * Theme.kt, so the whole app speaks one visual language.
 */

/** The very soft shadow under cards in light mode. Dark mode has none: there the card is lighter than the page. */
@Composable
fun Modifier.softShadow(shape: Shape): Modifier {
    if (LocalTaleemColors.current.dark) return this
    // Before Android 9 the shadow cannot be coloured and is always black, so it is kept lower.
    val tint = Tk.Ink.copy(alpha = 0.5f)
    val height = if (Build.VERSION.SDK_INT >= 28) 6.dp else 1.5.dp
    val entrance = LocalEntrance.current?.takeIf { it.plays } ?: return shadow(height, shape, clip = false, ambientColor = tint, spotColor = tint)
    return graphicsLayer {
        shadowElevation = if (entrance.shadows) height.toPx() else 0f
        this.shape = shape
        ambientShadowColor = tint
        spotShadowColor = tint
    }
}

/** A pressed button becomes a little smaller. Rows do not: only their background changes (PressTint). */
@Composable
fun Modifier.pressable(interaction: MutableInteractionSource, enabled: Boolean = true): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val s = animateFloatAsState(if (pressed && enabled) Motion.PRESS_SCALE else 1f, Motion.quick(), label = "press")
    // Read inside graphicsLayer: only the layer moves; the card is not built again on every frame.
    return this.graphicsLayer { scaleX = s.value; scaleY = s.value }
}

/**
 * White card, radius 22, very soft shadow and no outline. A tappable card is a row: its background
 * changes when pressed. With [button] it is one big button and becomes a little smaller instead.
 */
@Composable
fun TCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(16.dp),
    color: Color = MaterialTheme.colorScheme.surface,
    shape: Shape = CardShape,
    spacing: Dp = 6.dp,
    button: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val m = modifier
        .then(if (onClick != null && button) Modifier.pressable(interaction) else Modifier)
        .softShadow(shape)
        .clip(shape)
        .background(color)
        .then(if (onClick == null) Modifier else Modifier.clickable(interaction, if (button) null else LocalIndication.current, onClick = onClick))
        .padding(padding)
    Column(m, verticalArrangement = Arrangement.spacedBy(spacing), content = content)
}

/** Dark card with the header's gradient: the one big figure of a screen. */
@Composable
fun DarkCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, spacing: Dp = 4.dp, content: @Composable ColumnScope.() -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val m = modifier.fillMaxWidth()
        .then(if (onClick != null) Modifier.pressable(interaction) else Modifier)
        .clip(CardShape)
        .heroGradient()
        .then(if (onClick != null) Modifier.clickable(interaction, null, onClick = onClick) else Modifier)
        .padding(16.dp)
    Column(m, verticalArrangement = Arrangement.spacedBy(spacing)) { CompositionLocalProvider(LocalContentColor provides Color.White) { content() } }
}

/**
 * One row of a grouped white card in a lazy list. Each row is its own list item, so the card's
 * background and border are drawn piece by piece: only the first and last row are rounded, and
 * put together they look like one [TCard]. A thin edge stands in for the shadow, which
 * cannot be drawn in pieces.
 */
@Composable
fun Modifier.cardRow(
    first: Boolean,
    last: Boolean,
    color: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = LocalTaleemColors.current.cardEdge,
    radius: Dp = 22.dp,
): Modifier {
    val top = if (first) radius else 0.dp
    val bottom = if (last) radius else 0.dp
    return this
        .then(if (first || last) Modifier.clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)) else Modifier)
        .background(color)
        .drawWithContent {
            drawContent()
            val line = ceil(1.dp.toPx())
            if (!first && !last) { // most rows of a long list: two straight lines are enough
                drawRect(borderColor, size = Size(line, size.height))
                drawRect(borderColor, topLeft = Offset(size.width - line, 0f), size = Size(line, size.height))
                return@drawWithContent
            }
            val r = radius.toPx()
            // The whole card's outline, reaching past this row where the card goes on; only this row's part of it shows.
            val above = if (first) 0f else r * 2
            val below = if (last) 0f else r * 2
            clipRect {
                drawRoundRect(
                    borderColor,
                    topLeft = Offset(line / 2, line / 2 - above),
                    size = Size(size.width - line, size.height + above + below - line),
                    cornerRadius = CornerRadius(r - line / 2),
                    style = Stroke(line),
                )
            }
        }
}

/** Thin line between the rows of a card. */
@Composable
fun RowDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(Dimens.Hairline).background(LocalTaleemColors.current.divider))
}

/** The dark header's gradient, about 160 degrees: from the top left down to the lower right. */
@Composable
fun Modifier.heroGradient(): Modifier {
    val c = LocalTaleemColors.current
    return drawWithCache {
        val brush = cssGradient(size, 160f, c.hero, c.heroEnd)
        onDrawBehind { drawRect(brush) }
    }
}

/** A gradient at [degrees] as CSS counts them (0 is up, 90 is right), with the first colour kept for the first tenth. */
internal fun cssGradient(size: Size, degrees: Float, from: Color, to: Color): Brush {
    val a = Math.toRadians(degrees.toDouble())
    val dx = sin(a).toFloat()
    val dy = -cos(a).toFloat()
    val half = (abs(size.width * dx) + abs(size.height * dy)) / 2
    val middle = Offset(size.width / 2, size.height / 2)
    return Brush.linearGradient(0.1f to from, 1f to to, start = middle - Offset(dx * half, dy * half), end = middle + Offset(dx * half, dy * half))
}

/** Dark banner with the header's gradient. White text by default. */
@Composable
fun Hero(modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(20.dp), shape: Shape = CardShape, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(shape).heroGradient().padding(padding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides Color.White) { content() }
    }
}

/** Headline of the home banner with a gold serif accent: "Every finished task is *time given back*." Nowhere else. */
@Composable
fun HeroHeadline(before: String, accent: String, after: String = "", modifier: Modifier = Modifier, color: Color = Color.White) {
    val gold = LocalTaleemColors.current.gold
    Text(
        buildAnnotatedString {
            append(before)
            withStyle(SpanStyle(fontFamily = InstrumentSerif, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal, fontSize = 25.sp, letterSpacing = 0.sp, color = gold)) { append(accent) }
            append(after)
        },
        style = MaterialTheme.typography.displaySmall,
        color = color,
        modifier = modifier,
    )
}

/** Translucent box inside the hero (setup progress, quick figures). */
@Composable
fun HeroInset(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = InputShape
    Column(
        modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.09f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** Thin gold progress bar on the dark header. */
@Composable
fun GoldProgress(fraction: Float, modifier: Modifier = Modifier) {
    val f = animateFloatAsState(fraction.coerceIn(0f, 1f), Motion.count(), label = "progress")
    val gold = LocalTaleemColors.current.gold
    Box(
        modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.2f)).drawBehind {
            // Drawn at the animated width instead of laid out again on every frame.
            val w = (size.width * f.value).roundToInt().toFloat()
            val r = minOf(3.dp.toPx(), size.height / 2, w / 2)
            if (w > 0f) drawRoundRect(gold, size = Size(w, size.height), cornerRadius = CornerRadius(r))
        },
    )
}

/**
 * For a label in a narrow box. It wraps between words as usual, but when one word is wider than the
 * box the text is drawn a little smaller instead of breaking that word in two ("Attendanc-e").
 */
fun Modifier.wholeWords(least: Float = 0.45f): Modifier = shrinkBelow(least) { minIntrinsicWidth(it) }

/** Draws the content smaller, at most down to [least], when it needs more width than there is. */
private fun Modifier.shrinkBelow(least: Float, width: IntrinsicMeasurable.(height: Int) -> Int): Modifier = layout { measurable, constraints ->
    val need = measurable.width(constraints.maxHeight)
    if (!constraints.hasBoundedWidth || need <= constraints.maxWidth) {
        val p = measurable.measure(constraints)
        layout(p.width, p.height) { p.placeRelative(0, 0) }
    } else {
        val scale = (constraints.maxWidth / need.toFloat()).coerceAtLeast(least)
        val p = measurable.measure(constraints.copy(minWidth = 0, maxWidth = ceil(constraints.maxWidth / scale).toInt()))
        layout(constraints.constrainWidth((p.width * scale).roundToInt()), constraints.constrainHeight((p.height * scale).roundToInt())) {
            p.placeWithLayer(0, 0) { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, 0f) }
        }
    }
}

/**
 * An amount of money. It is never split over two lines and never cut ("Rs 1,23…" would mislead):
 * when the box is too narrow the whole amount is drawn a little smaller.
 */
@Composable
fun MoneyText(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.titleMedium, color: Color = Color.Unspecified, fontWeight: FontWeight? = null) {
    Text(text, modifier.shrinkBelow(0.4f) { maxIntrinsicWidth(it) }, color = color, style = style, fontWeight = fontWeight, maxLines = 1, softWrap = false)
}

/**
 * The total of a screen. It counts up once, when the screen opens for the first time; later it
 * simply shows the new amount. The screen reader always hears the real amount.
 */
@Composable
fun MoneyTotal(amount: Double, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.titleLarge, color: Color = Color.Unspecified, fontWeight: FontWeight? = null) {
    val entrance = LocalEntrance.current
    val share = remember { Animatable(if (entrance?.counts() == true) 0f else 1f) }
    LaunchedEffect(Unit) { if (share.value < 1f) share.animateTo(1f, Motion.count()) }
    val counting = share.value < 1f
    MoneyText(
        Formats.money(if (counting) floor(amount * share.value) else amount),
        if (counting) modifier.semantics { contentDescription = Formats.money(amount) } else modifier,
        style = style, color = color, fontWeight = fontWeight,
    )
}

/**
 * The money has arrived: a green circle grows out of the button that was tapped ([fromBelow] is how
 * far that was), the tick is drawn, and one soft ring spreads. Once; after that it stands still.
 */
@Composable
fun PaidMark(fromBelow: Dp, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    val c = LocalTaleemColors.current
    var shown by rememberSaveable { mutableStateOf(false) }
    val grow = remember { Animatable(if (shown) 1f else 0f) }
    val tick = remember { Animatable(if (shown) 1f else 0f) }
    val ring = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (shown) return@LaunchedEffect
        shown = true
        grow.animateTo(1f, Motion.push())
        haptics.success()
        launch { ring.animateTo(1f, Motion.count()) }
        tick.animateTo(1f, Motion.draw())
    }
    Box(
        modifier.size(84.dp).graphicsLayer {
            val left = 1f - grow.value
            translationY = fromBelow.toPx() * left
            val s = 1f - 0.6f * left
            scaleX = s
            scaleY = s
        }.semantics { contentDescription = "Payment received" },
    ) {
        Box(Modifier.matchParentSize().graphicsLayer {
            val r = ring.value
            alpha = if (r > 0f) 0.35f * (1f - r) else 0f
            scaleX = 1f + 0.7f * r
            scaleY = 1f + 0.7f * r
        }.clip(CircleShape).background(c.button))
        val path = remember { Path() }
        val part = remember { Path() }
        val measure = remember { PathMeasure() }
        Canvas(Modifier.matchParentSize().clip(CircleShape).background(c.button)) {
            if (tick.value <= 0f) return@Canvas
            path.rewind()
            path.moveTo(size.width * 0.30f, size.height * 0.52f)
            path.lineTo(size.width * 0.44f, size.height * 0.66f)
            path.lineTo(size.width * 0.71f, size.height * 0.36f)
            measure.setPath(path, false)
            part.rewind()
            measure.getSegment(0f, measure.length * tick.value, part, true)
            drawPath(part, c.onButton, style = Stroke(6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Quick action: a white square with a two-colour icon, label below. */
@Composable
fun QuickTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, accent: Accent = Accent.Green) {
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .pressable(interaction)
            .clickable(interaction, null, role = Role.Button, onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.size(58.dp).softShadow(shape).clip(shape).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
            TwoToneIcon(icon, accent = accent, size = 26.dp)
        }
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.wholeWords())
    }
}

/** Number card: label, big value, icon in the corner. [accent] says whether the number is fine, needs attention or is a problem. */
@Composable
fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Accent = Accent.Green,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    caption: String? = null,
    onClick: (() -> Unit)? = null,
) {
    TCard(modifier, onClick = onClick, spacing = 4.dp, button = true) {
        Row(verticalAlignment = Alignment.Top) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).padding(top = 2.dp, end = 6.dp).wholeWords())
            if (icon != null) IconTile(icon, accent = accent, size = 38.dp)
        }
        MoneyText(value, style = MaterialTheme.typography.headlineSmall, color = valueColor)
        if (caption != null) Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

enum class PillTone { Good, Warn, Bad, Info, Muted }

/** Status: an 8 dp dot and plain text. Only a problem colours the text; [PillTone.Muted] has no dot. */
@Composable
fun Pill(text: String, tone: PillTone, modifier: Modifier = Modifier) {
    val c = LocalTaleemColors.current
    val dot = tone.dot()
    val color = when (tone) {
        PillTone.Bad -> c.danger
        PillTone.Muted -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        if (dot != null) Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Text(text, color = color, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
    }
}

/** A number under its icon ("412 Students"), two beside each other. One big button when it leads somewhere. */
@Composable
fun CountCard(icon: ImageVector, value: String, label: String, modifier: Modifier = Modifier, accent: Accent = Accent.Green, valueColor: Color = MaterialTheme.colorScheme.onSurface, onClick: (() -> Unit)? = null) {
    TCard(modifier, onClick = onClick, spacing = 0.dp, button = true) {
        IconTile(icon, accent = accent)
        MoneyText(value, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.headlineMedium, color = valueColor)
        Text(label, Modifier.wholeWords(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Numbers beside each other in one card, each with its dot and name: "318 Present", "21 Absent". */
@Composable
fun DotFigures(figures: List<Triple<PillTone, String, String>>, modifier: Modifier = Modifier) {
    val one: @Composable (Triple<PillTone, String, String>, Modifier) -> Unit = { (tone, value, name), m ->
        Column(m.semantics(mergeDescendants = true) { }, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tone.dot()?.let { Box(Modifier.size(8.dp).clip(CircleShape).background(it)) }
                Text(name, Modifier.wholeWords(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
        figures.forEachIndexed { i, f ->
            if (i > 0) Box(Modifier.padding(vertical = 6.dp).width(Dimens.Hairline).fillMaxHeight().background(LocalTaleemColors.current.divider))
            one(f, Modifier.weight(1f).padding(horizontal = 4.dp))
        }
    }
}

@Composable
private fun PillTone.dot(): Color? = LocalTaleemColors.current.let { c ->
    when (this) { PillTone.Good -> c.good; PillTone.Warn -> c.attention; PillTone.Bad -> c.problem; PillTone.Info -> c.information; PillTone.Muted -> null }
}

/** Horizontally scrolling choices, for many options or long names; the selected one fills green. */
@Composable
fun <T> ChipRow(items: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier, contentPadding: Dp = 0.dp) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { item -> SelectChip(label(item), item == selected) { onSelect(item) } }
    }
}

@Composable
fun SelectChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val c = LocalTaleemColors.current
    val bg by animateColorAsState(if (selected) c.button else MaterialTheme.colorScheme.surface, Motion.quick(), label = "chipBg")
    val fg by animateColorAsState(if (selected) c.onButton else MaterialTheme.colorScheme.onSurfaceVariant, Motion.quick(), label = "chipFg")
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .pressable(interaction)
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, if (selected || c.dark) Color.Transparent else c.border, CircleShape)
            .clickable(interaction, null, role = Role.Tab) { if (!selected) haptics.tick(); onClick() }
            .semantics { this.selected = selected }
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = fg, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
}

enum class MarkKind { Good, Bad, Warn, Info }

/** Background and text of a mark that is on: present, absent, late, leave. */
@Composable
fun MarkKind.solid(): Pair<Color, Color> = when (this) {
    MarkKind.Good -> LocalTaleemColors.current.button to Color.White
    MarkKind.Bad -> Tk.MarkRed to Color.White
    MarkKind.Warn -> Tk.MarkGold to Tk.OnMarkGold
    MarkKind.Info -> Tk.BlueText to Color.White
}

/** Round attendance button (P / A / L): grey when off, solid colour when on. Colour changes animate. */
@Composable
fun MarkToggle(letter: String, on: Boolean, kind: MarkKind, onClick: () -> Unit, description: String, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    val c = LocalTaleemColors.current
    val (onBg, onFg) = kind.solid()
    val bg by animateColorAsState(if (on) onBg else c.selectorTrack, Motion.quick(), label = "markBg")
    val fg by animateColorAsState(if (on) onFg else MaterialTheme.colorScheme.onSurfaceVariant, Motion.quick(), label = "markFg")
    val pop = animateFloatAsState(if (on) 1f else 0.94f, Motion.bouncy(), label = "markPop")
    Box(
        modifier
            .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
            .graphicsLayer { val s = if (on) pop.value else 1f; scaleX = s; scaleY = s }
            .clip(CircleShape)
            .background(bg)
            .clickable(role = Role.RadioButton) { haptics.tick(); onClick() }
            .semantics { this.selected = on; contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(letter, color = fg, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)) }
}

/**
 * Choose one of a few: a sliding thumb for 2 to 6 short options. With more options, long names or
 * large text that does not fit, the same choice becomes a row of chips that scrolls sideways.
 */
@Composable
fun Selector(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.5.sp)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val room = with(LocalDensity.current) { ((maxWidth - 6.dp) / options.size.coerceAtLeast(1) - 12.dp).toPx() }
        val slides = options.size in 2..6 && options.all { measurer.measure(it, style, maxLines = 1).size.width <= room }
        if (slides) SegmentedControl(options, selected, onSelect)
        else ChipRow(options.indices.toList(), selected, { options[it] }, onSelect)
    }
}

/**
 * Selector for a few short options: grey track, and a "thumb" that slides to the chosen one.
 */
@Composable
fun SegmentedControl(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    val c = LocalTaleemColors.current
    BoxWithConstraints(modifier.fillMaxWidth().clip(CircleShape).background(c.selectorTrack).padding(3.dp)) {
        val w = maxWidth / options.size
        val x = animateDpAsState(w * selected, Motion.bouncy(), label = "thumb")
        Box(
            Modifier.width(w).height(42.dp).graphicsLayer { translationX = x.value.toPx() }
                .then(if (c.dark) Modifier else Modifier.shadow(2.dp, CircleShape, clip = false))
                .clip(CircleShape)
                .background(c.selectorThumb),
        )
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, label ->
                Box(
                    Modifier.weight(1f).height(42.dp).clip(CircleShape)
                        .clickable(role = Role.Tab) { if (i != selected) haptics.tick(); onSelect(i) }
                        .semantics { this.selected = i == selected },
                    contentAlignment = Alignment.Center,
                ) { Text(label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.5.sp), maxLines = 1) }
            }
        }
    }
}

/**
 * White bar at the bottom with a thin line on top, above the system bar. It is always on the screen,
 * so with very large phone text it stays small and leaves the room to the list above it.
 */
@Composable
fun StickyBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val c = LocalTaleemColors.current
    val large = LocalDensity.current.fontScale > BAR_TEXT
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(Dimens.Hairline).background(c.divider))
        TextScaleAtMost(BAR_TEXT) {
            Row(
                // On a tablet the button is as wide as the list above it, not as wide as the screen.
                Modifier.widthIn(max = 760.dp).fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(start = 16.dp, end = 16.dp, top = if (large) 8.dp else 12.dp, bottom = if (large) 8.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

/** How far text grows in title and bottom bars, which take room from the content. */
private const val BAR_TEXT = 1.3f

/** Text inside grows with the phone's setting, but not beyond [most] times its normal size. */
@Composable
fun TextScaleAtMost(most: Float, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    if (d.fontScale <= most) content() else CompositionLocalProvider(LocalDensity provides Density(d.density, most), content = content)
}

/** Large title of a screen (34 sp bold), small subtitle, optional action. */
@Composable
fun LargeTitle(title: String, subtitle: String? = null, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    val back = LocalGoBack.current
    val words: @Composable (Modifier) -> Unit = { m ->
        Column(m) {
            Text(title, style = MaterialTheme.typography.headlineLarge.titleScaled(), color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (back == null) Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { words(Modifier.weight(1f)); action?.invoke() }
    else Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Opened over another screen: the way back is above the title, the button on the other side.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) { RoundIconButton(TkIcons.Back, "Back", back); action?.invoke() }
        words(Modifier)
    }
}

/** Round icon button, 44 dp: white, or green for the main action. */
@Composable
fun RoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit, primary: Boolean = false, modifier: Modifier = Modifier) {
    val c = LocalTaleemColors.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier.pressable(interaction).size(Dimens.Touch)
            .then(if (primary) Modifier else Modifier.softShadow(CircleShape))
            .clip(CircleShape)
            .background(if (primary) c.button else MaterialTheme.colorScheme.surface)
            .clickable(interaction, null, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (primary) c.onButton else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp)) }
}

/** Back button, title, subtitle and an optional right-hand action. */
@Composable
fun ScreenHeader(title: String, subtitle: String? = null, onBack: (() -> Unit)? = LocalGoBack.current, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onBack != null) RoundIconButton(TkIcons.Back, "Back", onBack)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge.titleScaled(BAR_TEXT), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall.titleScaled(1.5f), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        action?.invoke()
    }
}

/** Initials in a circle, for people without a photo. */
@Composable
fun Avatar(name: String, size: Dp = 46.dp, modifier: Modifier = Modifier, selected: Boolean = false) {
    val c = LocalTaleemColors.current
    // The circle does not grow with the text, so the letters grow only a little.
    val letters = with(LocalDensity.current) { (size * 0.32f * fontScale.coerceIn(0.85f, 1.25f)).toSp() }
    val initials = name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "?" }
    Box(
        modifier.size(size).clip(CircleShape).background(if (selected) c.button else c.soft),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials,
            color = if (selected) c.onButton else c.link,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = letters, fontWeight = FontWeight.Bold),
        )
    }
}

/** Dark card with one big amount. */
@Composable
fun DarkSummary(label: String, amount: Double, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    DarkCard(modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = LocalTaleemColors.current.heroMuted)
        // The amount comes first: on a narrow card or with large text the note goes under it.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.Bottom) {
            MoneyTotal(amount, style = MaterialTheme.typography.headlineMedium, color = Color.White)
            trailing?.invoke()
        }
    }
}

/** Section heading with an optional link on the right ("Today's classes   Timetable"). */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, link: String? = null, onLink: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (link != null && onLink != null) {
            Text(
                link,
                style = MaterialTheme.typography.labelMedium,
                color = LocalTaleemColors.current.link,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onLink).padding(horizontal = 6.dp, vertical = 8.dp),
            )
        }
    }
}

/** Title above a group of rows ("Fees & accounts" in the More menu). */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = color, modifier = modifier)
}

/** Small red unread dot over an icon. */
@Composable
fun DotBadge(show: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier) {
        content()
        if (show) Canvas(Modifier.size(7.dp).align(Alignment.TopEnd).offset(x = 1.dp, y = (-1).dp)) { drawCircle(Tk.Problem) }
    }
}

/** Keeps a row of tiles to the same width with a gap (used for quick actions). */
@Composable
fun EvenRow(modifier: Modifier = Modifier, spacing: Dp = 10.dp, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing), verticalAlignment = Alignment.Top, content = content)
}

/** Label above an input or a group of choices. */
@Composable
fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier.padding(start = 4.dp))
}

/**
 * Text input: label above, 54 dp field, radius 16, a thin outline that turns green when
 * focused (animated) and red with a message on error.
 */
@Composable
fun TextInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
    prefix: String? = null,
    labelAction: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    keyboardActions: androidx.compose.foundation.text.KeyboardActions = androidx.compose.foundation.text.KeyboardActions.Default,
    fieldModifier: Modifier = Modifier,
) {
    val c = LocalTaleemColors.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val borderColor by animateColorAsState(
        when {
            error != null -> c.danger
            focused -> c.button
            else -> c.border
        },
        Motion.quick(), label = "inputBorder",
    )
    val shape = InputShape
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (label.isNotEmpty() || labelAction != null) Row(verticalAlignment = Alignment.CenterVertically) {
            FieldLabel(label, Modifier.weight(1f))
            labelAction?.invoke()
        }
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            interactionSource = interaction,
            textStyle = InputText.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = fieldModifier.fillMaxWidth().semantics { contentDescription = label },
            decorationBox = { inner ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = Dimens.Button).clip(shape).background(MaterialTheme.colorScheme.surface).border(1.5.dp, borderColor, shape).padding(start = 16.dp, end = if (trailing != null) 4.dp else 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (prefix != null) {
                        Text(prefix, style = InputText, color = MaterialTheme.colorScheme.onSurface)
                        Box(Modifier.padding(horizontal = 12.dp).width(1.dp).height(22.dp).background(c.divider))
                    }
                    Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
                        if (value.isEmpty() && placeholder != null) Text(placeholder, style = InputText, color = c.subtle, maxLines = 1)
                        inner()
                    }
                    trailing?.invoke()
                }
            },
        )
        if (error != null) Text(error, style = MaterialTheme.typography.bodySmall, color = c.danger)
    }
}

/** Search field: 46 dp, fully rounded, grey; a green outline while typing. */
@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val c = LocalTaleemColors.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val border by animateColorAsState(if (focused) c.button else Color.Transparent, Motion.quick(), label = "searchBorder")
    val shape = CircleShape
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        interactionSource = interaction,
        textStyle = InputText.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
        modifier = modifier.fillMaxWidth().semantics { contentDescription = placeholder },
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(shape).background(c.selectorTrack).border(1.5.dp, border, shape).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(TkIcons.Search, null, tint = c.subtle, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, style = InputText, color = c.subtle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
                if (value.isNotEmpty()) {
                    Icon(
                        TkIcons.Close, "Clear search", tint = c.subtle,
                        modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onValueChange("") }.padding(7.dp),
                    )
                }
            }
        },
    )
}
