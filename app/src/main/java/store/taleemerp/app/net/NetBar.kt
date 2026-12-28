package store.taleemerp.app.net

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import store.taleemerp.core.designsystem.Motion
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons

/** What the capsule says, and its colours. */
internal class NetWords(val text: String, val icon: ImageVector, val back: Color, val front: Color, val sign: Color, val line: Color)

internal fun wordsFor(state: NetState): NetWords? = when (state) {
    NetState.Good -> null
    NetState.Offline -> NetWords("No internet. Showing saved pages", TkIcons.CloudOff, Color(0xFF24344F), Color.White, Tk.Attention, Tk.Attention)
    NetState.Slow -> NetWords("Slow internet. Please wait", TkIcons.Clock, Color(0xFFFFEBC2), Tk.AmberText, Tk.AmberText, Tk.Attention)
    NetState.Back -> NetWords("Internet is back", TkIcons.Tick, Color(0xFFC9F4DF), Tk.GreenText, Tk.GreenText, Color(0xFF5FE0B2))
}

/**
 * The internet, over every screen: a small capsule drops from the top and says what happened, then
 * makes way; while there is no internet a thin line stays along the upper edge. When it is back, the
 * line runs from the middle to both sides in light green and goes. Nothing on the page moves or is
 * covered for longer than it takes to read, and touches go through.
 */
@Composable
fun NetBar(state: NetState, modifier: Modifier = Modifier) {
    var last by remember { mutableStateOf(state) }
    if (state != NetState.Good) last = state
    val words = wordsFor(last) ?: return
    val there = remember { Animatable(0f) } // the capsule
    val line = remember { Animatable(0f) } // from the middle to both sides
    val lit = remember { Animatable(0f) }
    val sign = remember { Animatable(0f) } // the icon pops in after the capsule
    LaunchedEffect(state) {
        if (state == NetState.Good) {
            launch { lit.animateTo(0f, Motion.pop()) }
            launch { there.animateTo(0f, Motion.pop()) }
            return@LaunchedEffect
        }
        if (state == NetState.Back) line.snapTo(0f)
        lit.snapTo(1f)
        launch { line.animateTo(1f, Motion.count()) }
        launch { sign.snapTo(0f); delay(120); sign.animateTo(1f, Motion.bouncy()) }
        there.animateTo(1f, Motion.bouncy())
        if (state != NetState.Back) { delay(READ); there.animateTo(0f, Motion.pop()) }
    }
    val back by animateColorAsState(words.back, Motion.quick(), label = "netBack")
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        if (lit.value > 0f) Box(
            Modifier.fillMaxWidth().height(4.dp).graphicsLayer { scaleX = line.value; alpha = lit.value }.background(words.line)
                .semantics { contentDescription = words.text },
        )
        if (there.value > 0f) Row(
            Modifier.padding(top = top + 6.dp, start = 24.dp, end = 24.dp)
                .graphicsLayer {
                    val left = 1f - there.value
                    translationY = -72.dp.toPx() * left
                    scaleX = 1f - 0.45f * left
                    scaleY = 1f - 0.25f * left
                    alpha = (there.value * 2f).coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
                .shadow(10.dp, Capsule, clip = false).background(back, Capsule).border(1.dp, Color.White.copy(alpha = 0.22f), Capsule).heightIn(min = 34.dp).padding(start = 12.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(words.icon, null, Modifier.size(18.dp).graphicsLayer { scaleX = sign.value; scaleY = sign.value }.clearAndSetSemantics { }, tint = words.sign)
            Text(words.text, color = words.front, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
        }
    }
}

private val Capsule = RoundedCornerShape(24.dp)

/** Long enough to read; after that only the line stays. */
private const val READ = 4_000L
