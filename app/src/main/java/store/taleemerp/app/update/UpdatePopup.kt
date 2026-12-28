package store.taleemerp.app.update

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import store.taleemerp.core.designsystem.Motion
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.update.Release
import store.taleemerp.core.update.UpdateState
import store.taleemerp.core.update.showsCard

/** One update in one stage. "Later" puts away this one only: a newer version, or the next stage, is shown again. */
internal fun UpdateState.stage(): String? = when (this) {
    is UpdateState.Available -> "new:${release.versionCode}"
    is UpdateState.Downloading -> "down:${release.versionCode}"
    is UpdateState.Ready -> "ready:${release.versionCode}"
    is UpdateState.NeedsPermission -> "allow:${release.versionCode}"
    is UpdateState.Failed -> release?.let { "failed:${it.versionCode}" }
    else -> null
}

/**
 * A new version of the app, floating over the screen: it drops in from the top, the page under it does
 * not move. Swiped up, or with "Later", it goes. While the update is being downloaded it is only a small
 * capsule, so the work can go on.
 */
@Composable
fun UpdatePopup(state: UpdateState, onDownload: (Release) -> Unit, onInstall: () -> Unit, onAllow: () -> Unit, modifier: Modifier = Modifier) {
    var later by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state) { if (state is UpdateState.Checking) later = null } // asked for in the profile, or an hour later
    val open = state.showsCard && state.stage() != later
    var last by remember { mutableStateOf(state) }
    if (open) last = state
    val there = remember { Animatable(0f) }
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(open) {
        if (open) { drag.snapTo(0f); delay(350); there.animateTo(1f, Motion.bouncy()) } else there.animateTo(0f, Motion.pop())
    }
    if (!open && there.value <= 0f) return
    val close = { later = state.stage() }
    val mayGo = state !is UpdateState.Downloading
    Box(modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.TopCenter) {
        AnimatedContent(
            last is UpdateState.Downloading,
            Modifier.graphicsLayer {
                val left = 1f - there.value
                translationY = -(size.height + 60.dp.toPx()) * left + drag.value
                scaleX = 1f - 0.12f * left
                scaleY = 1f - 0.12f * left
                alpha = (there.value * 2.5f).coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(0.5f, 0f)
            }.draggable(
                rememberDraggableState { by -> scope.launch { drag.snapTo((drag.value + by).coerceAtMost(0f)) } }, Orientation.Vertical, enabled = mayGo && open,
                onDragStopped = { speed -> if (drag.value < -60f || speed < -600f) close() else drag.animateTo(0f, Motion.bouncy()) },
            ),
            transitionSpec = { (fadeIn(Motion.quick()) + scaleIn(Motion.tab(), initialScale = 0.9f)).togetherWith(fadeOut(Motion.quick())).using(null) },
            contentAlignment = Alignment.TopCenter, label = "update",
        ) { small ->
            val s = last
            if (small) { if (s is UpdateState.Downloading) Progress(s.progress) } else UpdateBanner(s, onDownload, onInstall, onAllow, close)
        }
    }
}

/**
 * The brand green: it stands out on light pages and on the dark headers. White text can be read on both
 * ends (4.5:1). The two soft rings are only there to look at.
 */
private fun Modifier.brand() = drawWithCache {
    val green = Brush.linearGradient(listOf(Color(0xFF07604A), Color(0xFF0C8264)), Offset.Zero, Offset(size.width, size.height))
    val r = size.width * 0.34f
    onDrawBehind {
        drawRect(green)
        drawCircle(Color.White.copy(alpha = 0.07f), r, Offset(size.width * 0.96f, 0f))
        drawCircle(Color.White.copy(alpha = 0.06f), r * 0.62f, Offset(size.width * 0.96f, 0f))
    }
}

/** The card. */
@Composable
internal fun UpdateBanner(state: UpdateState, onDownload: (Release) -> Unit, onInstall: () -> Unit, onAllow: () -> Unit, onLater: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    val release = when (state) {
        is UpdateState.Available -> state.release
        is UpdateState.Ready -> state.release
        is UpdateState.NeedsPermission -> state.release
        is UpdateState.Failed -> state.release
        else -> null
    } ?: return
    val title = when (state) {
        is UpdateState.Ready -> "Ready to install"
        is UpdateState.NeedsPermission -> "One last step"
        is UpdateState.Failed -> "Update not finished"
        else -> "New version is here"
    }
    val under = when (state) {
        is UpdateState.Ready -> "Takes a few seconds"
        is UpdateState.NeedsPermission -> "Only this once"
        is UpdateState.Failed -> "Nothing was changed"
        else -> listOfNotNull(release.versionName.takeIf { it.isNotBlank() }?.let { "Version $it" }, sizeOf(release.size)).joinToString(" · ")
    }
    Column(
        Modifier.widthIn(max = 460.dp).fillMaxWidth().shadow(22.dp, shape, clip = false, ambientColor = Tk.HeroStart, spotColor = Tk.HeroStart).clip(shape).brand()
            .border(1.dp, Color.White.copy(alpha = 0.24f), shape).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val drop = remember(state::class) { Animatable(0f) }
            LaunchedEffect(drop) { delay(450); drop.animateTo(1f, Motion.bouncy()) }
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(Tk.Cream), contentAlignment = Alignment.Center) {
                val icon = when (state) { is UpdateState.Failed -> TkIcons.Alert; is UpdateState.NeedsPermission -> TkIcons.Key; is UpdateState.Ready -> TkIcons.Tick; else -> TkIcons.Download }
                Icon(icon, null, Modifier.size(24.dp).graphicsLayer { translationY = -26.dp.toPx() * (1f - drop.value); alpha = drop.value.coerceIn(0f, 1f) }, tint = Tk.GreenText)
            }
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                if (under.isNotBlank()) Text(under, color = Color(0xFFD5EFE5), style = MaterialTheme.typography.bodySmall)
            }
        }
        when (state) {
            is UpdateState.Available -> release.notes.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(3).ifEmpty { listOf("Small improvements and fixes.") }.let { lines ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    lines.forEach { l ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(TkIcons.Tick, null, Modifier.padding(top = 2.dp).size(16.dp), tint = Tk.Cream)
                            Text(l, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            is UpdateState.NeedsPermission -> Says("Tap Allow, switch on “Allow from this source”, then come back.")
            is UpdateState.Failed -> Says(state.message)
            else -> Says("Your sign-in and data stay as they are.")
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val (label, act) = when (state) {
                is UpdateState.Ready -> "Install" to onInstall
                is UpdateState.NeedsPermission -> "Allow" to onAllow
                is UpdateState.Failed -> "Try again" to { onDownload(release) }
                else -> "Update now" to { onDownload(release) }
            }
            Box(Modifier.weight(1f).clip(CircleShape).background(Tk.Cream).clickable(role = Role.Button, onClick = act).heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text(label, color = Tk.Ink, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
            }
            Box(Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onLater).heightIn(min = 48.dp).padding(horizontal = 18.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text("Later", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
        // "This can be pushed away."
        Box(Modifier.align(Alignment.CenterHorizontally).size(width = 36.dp, height = 4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.28f)))
    }
}

@Composable
private fun Says(text: String) = Text(text, color = Color.White, style = MaterialTheme.typography.bodyMedium)

@Composable
internal fun Progress(share: Float) {
    val filled by animateFloatAsState(share, Motion.tab(), label = "downloaded")
    Row(
        Modifier.shadow(14.dp, CircleShape, clip = false).clip(CircleShape).brand().border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape).heightIn(min = 44.dp).padding(start = 12.dp, end = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator({ filled }, Modifier.size(24.dp), color = Tk.Cream, strokeWidth = 3.dp, trackColor = Color.White.copy(alpha = 0.18f))
        }
        Text("Downloading update, ${(share * 100).toInt()}%", color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

private fun sizeOf(bytes: Long): String? = if (bytes > 0) "%.1f MB".format(java.util.Locale.US, bytes / 1048576.0) else null
