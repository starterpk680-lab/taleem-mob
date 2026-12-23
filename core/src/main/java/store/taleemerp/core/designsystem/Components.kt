package store.taleemerp.core.designsystem

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest

/** Main action button with a built-in loading state (no fake delays). */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, loading: Boolean = false, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.fillMaxWidth().heightIn(min = 50.dp), // grows with large text instead of cutting it
        shape = RoundedCornerShape(13.dp),
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), disabledContentColor = androidx.compose.ui.graphics.Color.White),
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        } else {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** A friendly inline error, e.g. "No internet connection". */
@Composable
fun ErrorNote(message: String, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.small, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Text(message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/**
 * A round photo, asked for at the size it is shown (not the full-size picture), so a list of
 * students does not fill the phone's memory with large pictures.
 */
@Composable
fun RoundPhoto(url: Any, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    val request = remember(url, px) { ImageRequest.Builder(context).data(url).size(px).build() }
    AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier.size(size).clip(CircleShape))
}

/** School logo, or a letter badge when there is none / while offline. */
@Composable
fun SchoolLogo(name: String, logoUrl: String?, size: Dp = 44.dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(size * 0.26f)
    Box(modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
        val fallback: @Composable () -> Unit = {
            Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(size * 0.5f))
        }
        if (logoUrl.isNullOrBlank()) {
            fallback()
        } else {
            SubcomposeAsyncImage(
                model = logoUrl,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(size).background(androidx.compose.ui.graphics.Color.White).padding(3.dp),
                loading = { fallback() },
                error = { fallback() },
            )
        }
    }
}

/** Initials avatar for people (green-50 circle, green initials). */
@Composable
fun InitialsAvatar(name: String, size: Dp = 40.dp, modifier: Modifier = Modifier) = Avatar(name, size, modifier)

/** Lightweight skeleton block: a gentle pulse, cheap on low-end phones. */
@Composable
fun Skeleton(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "skeleton")
    val a = t.animateFloat(0.45f, 0.9f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "alpha")
    // The border shade: clearly visible on the page background in light and dark.
    // The pulse is read inside graphicsLayer, so a loading screen is not rebuilt 60 times a second.
    Box(modifier.graphicsLayer { alpha = a.value }.clip(RoundedCornerShape(16.dp)).background(LocalTaleemColors.current.border))
}

/** Placeholder for a list screen: a summary card, then rows (circle + two lines), so it never looks stuck. */
@Composable
fun SkeletonList(modifier: Modifier = Modifier, rows: Int = 6, summary: Boolean = true, sidePadding: Dp = 16.dp) {
    Column(modifier.fillMaxWidth().padding(horizontal = sidePadding, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (summary) Skeleton(Modifier.fillMaxWidth().height(96.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            repeat(rows) { i ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Skeleton(Modifier.size(36.dp).clip(RoundedCornerShape(50)))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Skeleton(Modifier.fillMaxWidth(if (i % 2 == 0) 0.62f else 0.48f).height(13.dp))
                        Skeleton(Modifier.fillMaxWidth(if (i % 2 == 0) 0.4f else 0.55f).height(10.dp))
                    }
                    Skeleton(Modifier.width(54.dp).height(14.dp))
                }
            }
        }
    }
}

/** Placeholder for a form: cards of labels and input boxes. */
@Composable
fun SkeletonForm(modifier: Modifier = Modifier, sections: Int = 3) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(sections) { sIdx ->
            Skeleton(Modifier.width(90.dp).height(11.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                repeat(if (sIdx == 0) 3 else 2) {
                    Skeleton(Modifier.width(110.dp).height(10.dp))
                    Skeleton(Modifier.fillMaxWidth().height(48.dp))
                }
            }
        }
    }
}

/** Placeholder for a website page shown in the app: title, a card and a table of rows. */
@Composable
fun SkeletonPage(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Skeleton(Modifier.fillMaxWidth(0.55f).height(22.dp))
        Skeleton(Modifier.fillMaxWidth(0.8f).height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) { Skeleton(Modifier.weight(1f).height(70.dp)) }
        }
        Skeleton(Modifier.fillMaxWidth().height(44.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            repeat(7) { i ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Skeleton(Modifier.weight(1.4f).height(12.dp))
                    Skeleton(Modifier.weight(1f).height(12.dp))
                    Skeleton(Modifier.weight(if (i % 2 == 0) 0.7f else 0.9f).height(12.dp))
                }
            }
        }
    }
}

/** Centred empty or informational state. */
@Composable
fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, message: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(LocalTaleemColors.current.track), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(26.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.widthIn(max = 420.dp))
        action?.invoke()
    }
}

/**
 * Fits as many [minItemWidth]-wide items per row as the screen allows,
 * counting the phone's text size: with large text, items get their own
 * line instead of being squeezed. Every item in a row gets the same width.
 */
@Composable
fun ResponsiveGrid(
    count: Int,
    modifier: Modifier = Modifier,
    minItemWidth: androidx.compose.ui.unit.Dp = 150.dp,
    maxPerRow: Int = 4,
    spacing: androidx.compose.ui.unit.Dp = 12.dp,
    item: @Composable (index: Int, modifier: Modifier) -> Unit,
) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxWidth()) {
        val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
        val perRow = ((maxWidth + spacing) / (minItemWidth * scale + spacing)).toInt().coerceIn(1, maxPerRow.coerceAtMost(count.coerceAtLeast(1)))
        androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spacing)) {
            (0 until count).chunked(perRow).forEach { row ->
                androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Max), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(spacing)) {
                    row.forEach { i -> item(i, Modifier.weight(1f).fillMaxHeight()) }
                    repeat(perRow - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
