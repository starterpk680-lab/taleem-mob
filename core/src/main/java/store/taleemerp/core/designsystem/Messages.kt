package store.taleemerp.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Something to tell the person: it worked ([ok]), or it did not. Not a data class on purpose: "Saved"
 * for a second save is a new message, also when the words are the same.
 */
@Immutable
class Told(val text: String, val ok: Boolean = true)

/** The message capsule at the top of the app. One at a time: a new message takes the place of the old one. */
@Stable
class Messages {
    internal var current by mutableStateOf<Shown?>(null)
    private var last: Told? = null

    fun show(told: Told?) {
        if (told == null || told.text.isBlank()) return
        // The same message comes from every screen that shows it; it is told once.
        if (told === last) return
        last = told
        current = Shown(told)
    }

    internal class Shown(val told: Told)
}

/** Null where no capsule can be shown (a part drawn on its own). */
val LocalMessages = staticCompositionLocalOf<Messages?> { null }

/** Tells [told] in the capsule, wherever the screen below has been scrolled to. */
@Composable
fun Tell(told: Told?) {
    val messages = LocalMessages.current
    LaunchedEffect(told, messages) { messages?.show(told) }
}

/** Long enough to read: 2.2 seconds for "Saved", up to 7 for two lines. */
internal fun readingTime(text: String): Long = (1_800L + 45L * text.length).coerceIn(2_200L, 7_000L)

/**
 * The app with its message capsule on top. A sheet or a box is a window of its own and lies over the
 * app: while one is open the capsule is put [above] it.
 */
@Composable
fun MessageHost(
    messages: Messages = remember { Messages() },
    above: @Composable (text: String, capsule: @Composable () -> Unit) -> Unit = { _, capsule -> capsule() },
    content: @Composable () -> Unit,
) {
    val window = LocalWindowInfo.current
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    CompositionLocalProvider(LocalMessages provides messages) {
        Box(Modifier.fillMaxSize()) {
            content()
            val shown = messages.current
            if (shown != null) {
                val covered = remember(shown) { !window.isWindowFocused }
                val gone = { if (messages.current === shown) messages.current = null }
                if (covered) above(shown.told.text) { Capsule(shown, Modifier.padding(top = top), gone) }
                else Capsule(shown, Modifier.align(Alignment.TopCenter).padding(top = top), gone)
            }
        }
    }
}

@Composable
private fun Capsule(shown: Messages.Shown, modifier: Modifier, onGone: () -> Unit) {
    val there = remember { Animatable(0f) }
    val access = LocalAccessibilityManager.current
    LaunchedEffect(shown) {
        there.animateTo(1f, Motion.bouncy())
        val time = readingTime(shown.told.text)
        delay(access?.calculateRecommendedTimeoutMillis(time, containsIcons = false, containsText = true, containsControls = false) ?: time)
        there.animateTo(0f, Motion.quick())
        onGone()
    }
    MessageCapsule(
        shown.told,
        modifier.padding(top = 8.dp, start = 16.dp, end = 16.dp)
            .graphicsLayer {
                val left = 1f - there.value
                translationY = -90.dp.toPx() * left
                scaleX = 1f - 0.6f * left
                scaleY = 1f - 0.3f * left
                alpha = (there.value * 2f).coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** The capsule itself: black, the same in light and dark. */
@Composable
fun MessageCapsule(told: Told, modifier: Modifier = Modifier) {
    Row(
        modifier.widthIn(max = 420.dp).clip(RoundedCornerShape(30.dp)).background(Color.Black).padding(start = 9.dp, end = 20.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        Box(Modifier.size(34.dp).clip(CircleShape).background(if (told.ok) Tk.Good else Tk.MarkRed), contentAlignment = Alignment.Center) {
            Icon(if (told.ok) TkIcons.Tick else TkIcons.Info, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Text(told.text, Modifier.weight(1f, fill = false), color = Color.White, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
}
