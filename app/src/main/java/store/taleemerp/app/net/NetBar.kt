package store.taleemerp.app.net

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import store.taleemerp.core.designsystem.Motion
import store.taleemerp.core.designsystem.StatusIconsOnStrip
import store.taleemerp.core.designsystem.TextScaleAtMost
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons

/** What the bar says, and its colours. [dark]: the clock and battery on it are white. */
internal class NetWords(val text: String, val icon: ImageVector, val back: Color, val front: Color, val sign: Color, val dark: Boolean)

internal fun wordsFor(state: NetState): NetWords? = when (state) {
    NetState.Good -> null
    NetState.Offline -> NetWords("No internet. Showing saved pages", TkIcons.CloudOff, Color(0xFF24344F), Color.White, Tk.Attention, dark = true)
    NetState.Slow -> NetWords("Slow internet. Please wait", TkIcons.Clock, Color(0xFFFFE3AE), Tk.AmberText, Tk.AmberText, dark = false)
    NetState.Back -> NetWords("Internet is back", TkIcons.Tick, Color(0xFFB4F0D3), Tk.GreenText, Tk.GreenText, dark = false)
}

/** True while the bar says that there is no internet: a page need not say it again. */
val LocalNoInternet = compositionLocalOf { false }

/**
 * The app with one slim bar at its upper edge that says when the internet is gone, slow or back. It
 * comes down behind the clock and the [page] makes room for its one line, so it covers nothing; it stays
 * as long as there is no internet. When that is back, light green runs over it from the middle to both
 * sides, and it goes up again.
 */
@Composable
fun NetBar(state: NetState, modifier: Modifier = Modifier, page: @Composable () -> Unit) {
    var last by remember { mutableStateOf(state) }
    var before by remember { mutableStateOf<Color?>(null) }
    if (state != NetState.Good && state != last) { before = wordsFor(last)?.back; last = state }
    val there = remember { Animatable(0f) } // the bar
    val spread = remember { Animatable(1f) } // its new colour, from the middle to both sides
    val sign = remember { Animatable(0f) } // the icon pops in after it
    LaunchedEffect(state) {
        if (state == NetState.Good) { there.animateTo(0f, Motion.pop()); return@LaunchedEffect }
        if (there.value > 0f) launch { spread.snapTo(0f); spread.animateTo(1f, Motion.count()) } else spread.snapTo(1f)
        launch { sign.snapTo(0f); delay(160); sign.animateTo(1f, Motion.bouncy()) }
        there.animateTo(1f, Motion.push())
    }
    val shown by remember { derivedStateOf { there.value > 0f } }
    val words = wordsFor(last)
    val edge = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)
    Layout(
        content = {
            CompositionLocalProvider(LocalNoInternet provides (state == NetState.Offline)) { Box(propagateMinConstraints = true) { page() } }
            if (shown && words != null) Strip(words, before, { spread.value }, { sign.value })
        },
        modifier = modifier,
    ) { parts, limits ->
        val strip = parts.getOrNull(1)?.measure(limits.copy(minWidth = limits.maxWidth, minHeight = 0))
        // The page has its own room for the clock already: it only gives way for the line of text.
        val line = if (strip == null) 0 else ((strip.height - edge.getTop(this)).coerceAtLeast(0) * there.value).roundToInt()
        val below = parts[0].measure(limits.copy(minHeight = (limits.minHeight - line).coerceAtLeast(0), maxHeight = (limits.maxHeight - line).coerceAtLeast(0)))
        layout(below.width, below.height + line) {
            below.place(0, line)
            strip?.placeWithLayer(0, 0) { translationY = -strip.height * (1f - there.value) }
        }
    }
}

@Composable
private fun Strip(words: NetWords, before: Color?, spread: () -> Float, sign: () -> Float) {
    StatusIconsOnStrip(words.dark)
    Box(
        Modifier.fillMaxWidth().background(before ?: words.back).drawBehind {
            val w = size.width * spread()
            drawRect(words.back, Offset((size.width - w) / 2f, 0f), Size(w, size.height))
        }.semantics { liveRegion = LiveRegionMode.Polite }.testTag("netbar"),
        contentAlignment = Alignment.Center,
    ) {
        TextScaleAtMost(1.3f) {
            Row(
                Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).heightIn(min = 26.dp).padding(start = 16.dp, end = 16.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(words.icon, null, Modifier.size(15.dp).graphicsLayer { scaleX = sign(); scaleY = sign() }, tint = words.sign)
                Text(words.text, color = words.front, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
