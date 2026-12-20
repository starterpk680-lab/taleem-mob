package store.taleemerp.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/*
 * Building blocks from the TaleemERP mobile design handoff (03-design-system.md).
 * Every screen is composed from these so the whole app speaks one visual language.
 */

/** Pressed: scale 0.98, 120 ms ease-out (handoff "States"). */
@Composable
fun Modifier.pressable(interaction: MutableInteractionSource, enabled: Boolean = true): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed && enabled) 0.98f else 1f, tween(120), label = "press")
    return this.scale(s)
}

/** P-Card: white, 1px border, radius 16, no shadow. Tappable cards shrink a little when pressed. */
@Composable
fun TCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(14.dp),
    color: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = LocalTaleemColors.current.border,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    spacing: Dp = 6.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val m = modifier
        .then(if (onClick != null) Modifier.pressable(interaction) else Modifier)
        .clip(shape)
        .background(color)
        .border(1.dp, borderColor, shape)
        .then(if (onClick != null) Modifier.clickable(interaction, androidx.compose.material3.ripple(), onClick = onClick) else Modifier)
        .padding(padding)
    Column(m, verticalArrangement = Arrangement.spacedBy(spacing), content = content)
}

/** Divider line used between rows inside a card. */
@Composable
fun RowDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(LocalTaleemColors.current.divider))
}

/**
 * P-Hero: deep green with a soft light in the top-right, a warm lamp glow at the bottom-right
 * and a very faint 22dp grid. White text by default. [lamp] draws a small desk lamp on the right
 * (home screens), like the 2026 design concept.
 */
@Composable
fun Hero(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(20.dp),
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
    lamp: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val base = LocalTaleemColors.current.hero
    val grid = with(LocalDensity.current) { 22.dp.toPx() }
    Box(modifier.clip(shape).background(base)) {
        Box(
            Modifier.matchParentSize().drawBehind {
                if (size.width > 1f) {
                    drawRect(Brush.radialGradient(listOf(Tk.ForestGlow.copy(alpha = 0.75f), base.copy(alpha = 0f)), center = Offset(size.width, 0f), radius = size.width * 0.85f))
                    drawRect(Brush.radialGradient(listOf(Tk.LampGlow.copy(alpha = if (lamp) 0.20f else 0.08f), base.copy(alpha = 0f)), center = Offset(size.width * 0.92f, size.height * 0.95f), radius = size.width * 0.55f))
                }
                val line = Color.White.copy(alpha = 0.025f)
                var x = 0f
                while (x < size.width) { drawLine(line, Offset(x, 0f), Offset(x, size.height), 1f); x += grid }
                var y = 0f
                while (y < size.height) { drawLine(line, Offset(0f, y), Offset(size.width, y), 1f); y += grid }
            },
        )
        if (lamp) LampArt(Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 10.dp).size(width = 64.dp, height = 84.dp))
        Column(
            Modifier.fillMaxWidth().padding(padding).then(if (lamp) Modifier.padding(end = 56.dp) else Modifier),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CompositionLocalProvider(LocalContentColor provides Color.White) { content() }
        }
    }
}

/** A small desk lamp with a warm glow, drawn in code (no image file). Decorative only. */
@Composable
fun LampArt(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        // Glow under the shade.
        drawCircle(Brush.radialGradient(listOf(Tk.LampGlow.copy(alpha = 0.55f), Tk.LampGlow.copy(alpha = 0f)), center = Offset(w * 0.5f, h * 0.48f), radius = w * 0.62f), radius = w * 0.62f, center = Offset(w * 0.5f, h * 0.48f))
        // Shade (trapezoid).
        val shade = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.30f, h * 0.10f); lineTo(w * 0.70f, h * 0.10f); lineTo(w * 0.88f, h * 0.42f); lineTo(w * 0.12f, h * 0.42f); close()
        }
        drawPath(shade, Brush.verticalGradient(listOf(Color(0xFFF7D58C), Color(0xFFE0A63E)), startY = h * 0.10f, endY = h * 0.42f))
        drawLine(Color(0xFFFFF1CC).copy(alpha = 0.7f), Offset(w * 0.13f, h * 0.42f), Offset(w * 0.87f, h * 0.42f), strokeWidth = w * 0.025f)
        // Stem and base.
        val metal = Color(0xFF2A1F14)
        drawLine(metal, Offset(w * 0.5f, h * 0.42f), Offset(w * 0.5f, h * 0.86f), strokeWidth = w * 0.06f)
        drawRoundRect(metal, topLeft = Offset(w * 0.28f, h * 0.86f), size = androidx.compose.ui.geometry.Size(w * 0.44f, h * 0.07f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.04f))
    }
}

/** Hero headline with a gold serif accent: "Every finished task is *time given back*." */
@Composable
fun HeroHeadline(before: String, accent: String, after: String = "", modifier: Modifier = Modifier, color: Color = Color.White) {
    val gold = LocalTaleemColors.current.gold
    Text(
        buildAnnotatedString {
            append(before)
            withStyle(SpanStyle(fontFamily = InstrumentSerif, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Normal, fontSize = 31.sp, color = gold)) { append(accent) }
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
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .clip(shape)
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** 5px gold progress bar (hero). */
@Composable
fun GoldProgress(fraction: Float, modifier: Modifier = Modifier) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(600), label = "progress")
    Box(modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.12f))) {
        Box(Modifier.fillMaxWidth(f).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(LocalTaleemColors.current.gold))
    }
}

/**
 * Quick action tile: a white card with a light-green icon box and the label under it
 * (2026 concept). Use 4 in a row on home screens.
 */
@Composable
fun QuickTile(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, badge: Int = 0) {
    val interaction = remember { MutableInteractionSource() }
    val c = LocalTaleemColors.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .pressable(interaction)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, c.border, shape)
            .clickable(interaction, androidx.compose.material3.ripple(bounded = true), role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(c.successBg), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
            if (badge > 0) {
                Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-5).dp).sizeIn(minWidth = 18.dp, minHeight = 18.dp).clip(CircleShape).background(c.dot).padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(if (badge > 99) "99+" else badge.toString(), color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)) }
            }
        }
        FitText(label, MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, color = c.text2, textAlign = TextAlign.Center), maxLines = 1, minSize = 9f)
    }
}

/**
 * Tiles side by side that move to fewer per row when there isn't room: on a small phone or with
 * very large phone text, 4 quick tiles become 2 + 2 instead of squeezing their words.
 * [minCellWidth] is the narrowest a tile may be at normal text size (it grows with the text size).
 */
@Composable
fun AdaptiveRow(
    count: Int,
    modifier: Modifier = Modifier,
    minCellWidth: Dp = 76.dp,
    spacing: Dp = 10.dp,
    cell: @Composable (index: Int, modifier: Modifier) -> Unit,
) {
    if (count <= 0) return
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val min = minCellWidth * scale
        val fit = ((maxWidth + spacing) / (min + spacing)).toInt().coerceIn(1, count)
        // Keep rows even: 4 tiles → 4 or 2 per row, never 3 + 1.
        val perRow = (fit downTo 1).first { count % it == 0 || it == 1 || count <= it }
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            (0 until count).chunked(perRow).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    row.forEach { i -> cell(i, Modifier.weight(1f)) }
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * Short text in a narrow box (tile labels, big figures): with very large phone text it shrinks
 * a little to stay whole on its lines instead of breaking inside a word ("Atten-dance") or
 * cutting a number ("Rs …"). Never smaller than [minSize] sp.
 */
@Composable
fun FitText(text: String, style: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier, maxLines: Int = 1, minSize: Float = 10f) {
    val max = if (style.fontSize.isSpecified) style.fontSize else 14.sp
    androidx.compose.foundation.text.BasicText(
        text,
        modifier,
        style = style,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = minSize.sp, maxFontSize = max, stepSize = 0.5.sp),
    )
}

/** Icon chip used in stat cards: 34dp, radius 10, tinted. */
@Composable
fun IconChip(icon: ImageVector, tint: Color, background: Color, size: Dp = 34.dp, iconSize: Dp = 18.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(10.dp)).background(background), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

/** Stat card: label, big value, tinted icon chip in the corner. */
@Composable
fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    tintBg: Color = LocalTaleemColors.current.successBg,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    caption: String? = null,
    onClick: (() -> Unit)? = null,
) {
    TCard(modifier, onClick = onClick, padding = PaddingValues(horizontal = 14.dp, vertical = 13.dp), spacing = 4.dp) {
        Row(verticalAlignment = Alignment.Top) {
            Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f).padding(top = 2.dp))
            if (icon != null) IconChip(icon, tint, tintBg)
        }
        Text(value, style = MaterialTheme.typography.headlineSmall, color = valueColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (caption != null) Text(caption, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

enum class PillTone { Good, Warn, Bad, Info, Muted }

/** Badge: pill, 11.5/600. Paid (green), Due (amber), Overdue (red). */
@Composable
fun Pill(text: String, tone: PillTone, modifier: Modifier = Modifier) {
    val c = LocalTaleemColors.current
    val (bg, fg) = when (tone) {
        PillTone.Good -> c.successBg to c.success
        PillTone.Warn -> c.warningBg to c.warning
        PillTone.Bad -> c.dangerBg to c.danger
        PillTone.Info -> c.blueBg to c.blue
        PillTone.Muted -> c.track to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(modifier.clip(CircleShape).background(bg).padding(horizontal = 9.dp, vertical = 4.dp)) {
        Text(text, color = fg, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

/**
 * Overview tile (2026 concept): tinted icon on top, big number, short label under it.
 * Several sit side by side in a row; [caption] is an optional small line ("+1 this week").
 */
@Composable
fun OverviewTile(
    value: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
    tintBg: Color = LocalTaleemColors.current.successBg,
    caption: String? = null,
    onClick: (() -> Unit)? = null,
) {
    TCard(modifier, onClick = onClick, padding = PaddingValues(horizontal = 10.dp, vertical = 12.dp), spacing = 4.dp) {
        IconChip(icon, tint, tintBg, size = 32.dp, iconSize = 17.dp)
        Spacer(Modifier.height(2.dp))
        FitText(value, MaterialTheme.typography.titleLarge.copy(color = MaterialTheme.colorScheme.onSurface), maxLines = 1, minSize = 12f)
        FitText(label, MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 1.25.em, color = MaterialTheme.colorScheme.onSurfaceVariant), maxLines = 2, minSize = 9f)
        if (caption != null) Text(caption, style = MaterialTheme.typography.labelSmall, color = LocalTaleemColors.current.success, maxLines = 1)
    }
}

/**
 * List card (2026 concept): tinted icon (or any [leading]), bold title, up to two grey lines,
 * a status pill on the right and an arrow when it opens something.
 */
@Composable
fun ListCard(
    title: String,
    modifier: Modifier = Modifier,
    lines: List<String> = emptyList(),
    icon: ImageVector? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    tintBg: Color = LocalTaleemColors.current.successBg,
    leading: (@Composable () -> Unit)? = null,
    pill: Pair<String, PillTone>? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    TCard(modifier.fillMaxWidth(), onClick = onClick, padding = PaddingValues(horizontal = 14.dp, vertical = 13.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            when {
                leading != null -> leading()
                icon != null -> IconChip(icon, tint, tintBg, size = 44.dp, iconSize = 22.dp)
            }
            Column(Modifier.weight(1f).labelColumn(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                lines.take(2).forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (pill != null) Pill(pill.first, pill.second)
                trailing?.invoke()
            }
            if (onClick != null) Icon(Icons.Outlined.ChevronRight, null, tint = LocalTaleemColors.current.subtle, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * Notice banner (2026 concept): soft tinted strip with a round icon, e.g.
 * "2 fee vouchers are due this week." [action] adds a text button on the right.
 */
@Composable
fun NoticeBanner(
    text: String,
    modifier: Modifier = Modifier,
    tone: PillTone = PillTone.Warn,
    icon: ImageVector = Icons.Outlined.Info,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val c = LocalTaleemColors.current
    val (bg, fg, border) = when (tone) {
        PillTone.Good -> Triple(c.successBg, c.success, c.successBorder)
        PillTone.Warn -> Triple(c.warningBg, c.warning, c.warningBorder)
        PillTone.Bad -> Triple(c.dangerBg, c.danger, c.dangerBorder)
        PillTone.Info -> Triple(c.blueBg, c.blue, c.blueBg)
        PillTone.Muted -> Triple(c.track, MaterialTheme.colorScheme.onSurfaceVariant, c.border)
    }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier.fillMaxWidth().clip(shape).background(bg).border(1.dp, border, shape).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(fg), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (c.dark) MaterialTheme.colorScheme.background else Color.White, modifier = Modifier.size(17.dp))
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(
                action,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onAction).padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

/**
 * P-Chips: horizontally scrolling pills; the selected one fills green (smoothly).
 * [count] adds the number in brackets, e.g. "Pending (2)"; null = no number.
 */
@Composable
fun <T> ChipRow(
    items: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: Dp = 0.dp,
    count: ((T) -> Int?)? = null,
) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { item -> SelectChip(label(item), item == selected, count = count?.invoke(item)) { onSelect(item) } }
    }
}

@Composable
fun SelectChip(text: String, selected: Boolean, count: Int? = null, onClick: () -> Unit) {
    val c = LocalTaleemColors.current
    val bg by animateColorAsState(if (selected) c.selected else MaterialTheme.colorScheme.surface, tween(180), label = "chipBg")
    val fg by animateColorAsState(if (selected) c.onSelected else c.text2, tween(180), label = "chipFg")
    val border by animateColorAsState(if (selected) c.selected else c.borderInput, tween(180), label = "chipBorder")
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .pressable(interaction)
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .clickable(interaction, androidx.compose.material3.ripple(), role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) { Text(if (count != null) "$text ($count)" else text, color = fg, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
}

enum class MarkKind { Good, Bad, Warn, Info }

/** P-Toggle3 button (P / A / L): 44dp square, coloured when on. Colour changes animate. */
@Composable
fun MarkToggle(letter: String, on: Boolean, kind: MarkKind, onClick: () -> Unit, description: String, modifier: Modifier = Modifier) {
    val c = LocalTaleemColors.current
    val (onBg, onFg, onBorder) = when (kind) {
        MarkKind.Good -> Triple(c.successBg, c.success, c.successBorder)
        MarkKind.Bad -> Triple(c.dangerBg, c.danger, c.dangerBorder)
        MarkKind.Warn -> Triple(c.warningBg, c.warning, c.warningBorder)
        MarkKind.Info -> Triple(c.blueBg, c.blue, c.blue.copy(alpha = 0.35f))
    }
    val bg by animateColorAsState(if (on) onBg else MaterialTheme.colorScheme.surface, tween(160), label = "markBg")
    val fg by animateColorAsState(if (on) onFg else c.subtle, tween(160), label = "markFg")
    val border by animateColorAsState(if (on) onBorder else c.borderInput, tween(160), label = "markBorder")
    val pop by animateFloatAsState(if (on) 1f else 0.94f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "markPop")
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier
            .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
            .scale(if (on) pop else 1f)
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = on; contentDescription = description },
        contentAlignment = Alignment.Center,
    ) { Text(letter, color = fg, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold)) }
}

/**
 * Segmented control: grey track, the white "thumb" slides to the chosen option.
 * Used for Phone / Email on sign-in and other two- or three-way switches.
 */
@Composable
fun SegmentedControl(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = LocalTaleemColors.current
    BoxWithConstraints(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(c.track).padding(4.dp)) {
        val w = maxWidth / options.size
        val x by animateDpAsState(w * selected, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow), label = "thumb")
        Box(
            Modifier.offset(x = x).width(w).height(40.dp)
                .shadow(1.dp, RoundedCornerShape(9.dp), clip = false)
                .clip(RoundedCornerShape(9.dp))
                .background(MaterialTheme.colorScheme.surface),
        )
        Row(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, label ->
                val fg by animateColorAsState(if (i == selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, tween(180), label = "segFg")
                Box(
                    Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(9.dp))
                        .clickable(role = Role.Tab) { onSelect(i) }
                        .semantics { this.selected = i == selected },
                    contentAlignment = Alignment.Center,
                ) { Text(label, color = fg, style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.5.sp)) }
            }
        }
    }
}

/** Segment tile: 64dp, icon above label; selected = green tint and border. */
@Composable
fun SegmentTile(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = LocalTaleemColors.current
    val bg by animateColorAsState(if (selected) c.successBg else MaterialTheme.colorScheme.surface, tween(160), label = "tileBg")
    val fg by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else c.text2, tween(160), label = "tileFg")
    val border by animateColorAsState(if (selected) MaterialTheme.colorScheme.primary else c.borderInput, tween(160), label = "tileBorder")
    val shape = RoundedCornerShape(13.dp)
    Column(
        modifier.heightIn(min = 64.dp).clip(shape).background(bg).border(1.5.dp, border, shape).clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }.padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(19.dp))
        Text(label, color = fg, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp))
    }
}

/** P-StickyAction: white bar at the bottom with a top border, above the system bar. */
@Composable
fun StickyBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val c = LocalTaleemColors.current
    Column(modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** P-LargeTitle: 24/700 title, muted subtitle, optional square action. */
@Composable
fun LargeTitle(title: String, subtitle: String? = null, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        action?.invoke()
    }
}

/** Square icon button: 40dp bordered, or 44dp green (primary). */
@Composable
fun SquareIconButton(icon: ImageVector, description: String, onClick: () -> Unit, primary: Boolean = false, modifier: Modifier = Modifier) {
    val c = LocalTaleemColors.current
    val size = if (primary) 44.dp else 40.dp
    val shape = RoundedCornerShape(if (primary) 12.dp else 10.dp)
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp).pressable(interaction),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(size).clip(shape)
                .background(if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                .then(if (primary) Modifier else Modifier.border(1.dp, c.borderInput, shape))
                .clickable(interaction, androidx.compose.material3.ripple(), role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = if (primary) Color.White else c.text2, modifier = Modifier.size(if (primary) 20.dp else 18.dp)) }
    }
}

/** P-Header: back button, title, subtitle and an optional right-hand action. */
@Composable
fun ScreenHeader(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (onBack != null) SquareIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        action?.invoke()
    }
}

/** Initials avatar: green-50 circle with green initials. */
@Composable
fun Avatar(name: String, size: Dp = 42.dp, modifier: Modifier = Modifier, selected: Boolean = false) {
    val c = LocalTaleemColors.current
    val initials = name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "?" }
    Box(
        modifier.size(size).clip(CircleShape).background(if (selected) MaterialTheme.colorScheme.primary else c.successBg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials,
            color = if (selected) Color.White else MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = (size.value * 0.32f).sp, fontWeight = FontWeight.Bold),
        )
    }
}

/** Dashed call-to-action / empty card ("Import students"). */
@Composable
fun DashedCard(icon: ImageVector, title: String, subtitle: String, onClick: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    val c = LocalTaleemColors.current
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .drawBehind {
                drawRoundRect(c.dash, style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))), cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()))
            }
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(c.track), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.5.sp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onClick != null) Icon(Icons.Outlined.ChevronRight, null, tint = c.subtle)
    }
}

/** P-DarkSummary: navy card with a big number. */
@Composable
fun DarkSummary(label: String, value: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Hero(modifier.fillMaxWidth(), padding = PaddingValues(horizontal = 16.dp, vertical = 14.dp), shape = RoundedCornerShape(16.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = Color(0xFFCBD5E1))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.headlineLarge, color = Color.White, modifier = Modifier.weight(1f))
            trailing?.invoke()
        }
    }
}

/** Section heading with an optional link on the right ("Today's classes   Timetable"). */
@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, link: String? = null, onLink: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
        if (link != null && onLink != null) {
            Text(
                link,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onLink).padding(horizontal = 6.dp, vertical = 8.dp),
            )
        }
    }
}

/** Uppercase group label (11/600, +0.08em), e.g. "ACADEMICS" in the More menu. */
@Composable
fun GroupLabel(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, letterSpacing = 0.08f.toEmUnit()), color = color, modifier = modifier)
}

private fun Float.toEmUnit() = androidx.compose.ui.unit.TextUnit(this, androidx.compose.ui.unit.TextUnitType.Em)

/** Small red unread dot over an icon. */
@Composable
fun DotBadge(show: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier) {
        content()
        if (show) Canvas(Modifier.size(7.dp).align(Alignment.TopEnd).offset(x = 1.dp, y = (-1).dp)) { drawCircle(Tk.NotifDot) }
    }
}

/** Day tile for a week strip (student home): today filled green. */
@Composable
fun DayTile(day: String, date: String, today: Boolean, modifier: Modifier = Modifier) {
    val c = LocalTaleemColors.current
    val shape = RoundedCornerShape(13.dp)
    Column(
        modifier.height(58.dp).clip(shape)
            .background(if (today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .then(if (today) Modifier else Modifier.border(1.dp, c.border, shape)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(day, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium), color = if (today) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(date, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = if (today) Color.White else MaterialTheme.colorScheme.onSurface)
    }
}

/** Space that keeps the last item clear of a sticky bar. */
@Composable
fun BottomSpace(height: Dp = 12.dp) = Spacer(Modifier.height(height))

/** Surface used for bottom sheets and dialogs that follow the handoff radius. */
@Composable
fun SheetSurface(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(modifier, shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, LocalTaleemColors.current.border), content = content)
}

/** Keeps a row of tiles to the same width with a gap (used for quick actions). */
@Composable
fun EvenRow(modifier: Modifier = Modifier, spacing: Dp = 10.dp, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing), verticalAlignment = Alignment.Top, content = content)
}

/** Text width hint for labels next to big numbers (keeps layout stable). */
fun Modifier.labelColumn(): Modifier = this.widthIn(min = 0.dp)

/**
 * Text input from the handoff: label above (12.5/600), 50dp field, radius 12,
 * 1px border that turns 1.5px green when focused (animated), red with a message on error.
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
            focused -> MaterialTheme.colorScheme.primary
            else -> c.borderInput
        },
        tween(150), label = "inputBorder",
    )
    val borderWidth by animateDpAsState(if (focused || error != null) 1.5.dp else 1.dp, tween(150), label = "inputWidth")
    val shape = RoundedCornerShape(12.dp)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp), color = c.text2, modifier = Modifier.weight(1f))
            labelAction?.invoke()
        }
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            interactionSource = interaction,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = fieldModifier.fillMaxWidth().semantics { contentDescription = label },
            decorationBox = { inner ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 50.dp).clip(shape).background(MaterialTheme.colorScheme.surface).border(borderWidth, borderColor, shape).padding(start = 14.dp, end = if (trailing != null) 4.dp else 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (prefix != null) {
                        Text(prefix, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        Box(Modifier.padding(horizontal = 12.dp).width(1.dp).height(22.dp).background(c.borderInput))
                    }
                    Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
                        if (value.isEmpty() && placeholder != null) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = c.subtle, maxLines = 1)
                        inner()
                    }
                    trailing?.invoke()
                }
            },
        )
        if (error != null) Text(error, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = c.danger)
    }
}

/** Search field from the handoff: 44dp high, radius 12, search icon, subtle placeholder. */
@Composable
fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val c = LocalTaleemColors.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val border by animateColorAsState(if (focused) MaterialTheme.colorScheme.primary else c.borderInput, tween(150), label = "searchBorder")
    val shape = RoundedCornerShape(12.dp)
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        interactionSource = interaction,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
        modifier = modifier.fillMaxWidth().semantics { contentDescription = placeholder },
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(shape).background(MaterialTheme.colorScheme.surface).border(1.dp, border, shape).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(androidx.compose.material.icons.Icons.Outlined.Search, null, tint = c.subtle, modifier = Modifier.size(18.dp))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal), color = c.subtle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
                if (value.isNotEmpty()) {
                    Icon(
                        androidx.compose.material.icons.Icons.Outlined.Close, "Clear search", tint = c.subtle,
                        modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onValueChange("") }.padding(7.dp),
                    )
                }
            }
        },
    )
}
