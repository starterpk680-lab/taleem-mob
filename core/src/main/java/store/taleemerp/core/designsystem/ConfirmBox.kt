package store.taleemerp.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

/**
 * Asks before something is done: log out, reverse a receipt, reject, delete. [danger] (the usual case)
 * makes the button red. [cancel] = null leaves one button, for something that is only told. [content]
 * is for a reason to write. While [busy] nothing can be tapped twice.
 */
@Composable
fun ConfirmBox(
    title: String,
    text: String?,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    danger: Boolean = true,
    cancel: String? = "Cancel",
    busy: Boolean = false,
    enabled: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) = Dialog(onDismissRequest = { if (!busy) onDismiss() }, DialogProperties(usePlatformDefaultWidth = false)) {
    val size = remember { Animatable(1.18f) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(Unit) { launch { size.animateTo(1f, Motion.push()) }; fade.animateTo(1f, Motion.quick()) }
    ConfirmContent(
        title, text, confirm, onConfirm, onDismiss,
        Modifier.padding(horizontal = 24.dp, vertical = 16.dp).graphicsLayer { scaleX = size.value; scaleY = size.value; alpha = fade.value },
        danger, cancel, busy, enabled, content,
    )
}

/** The box itself, without the window around it. */
@Composable
fun ConfirmContent(
    title: String,
    text: String?,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = true,
    cancel: String? = "Cancel",
    busy: Boolean = false,
    enabled: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val c = LocalTaleemColors.current
    Column(
        modifier.widthIn(max = 340.dp).clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surface)
            .verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        if (text != null) Text(text, Modifier.padding(top = 6.dp, start = 8.dp, end = 8.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (content != null) Column(Modifier.fillMaxWidth().padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)

        val yes: @Composable (Modifier) -> Unit = { BoxButton(confirm, if (danger) Tk.MarkRed else c.button, Color.White, busy, enabled && !busy, onConfirm, it) }
        val no: @Composable (Modifier) -> Unit = { m -> cancel?.let { BoxButton(it, if (c.dark) c.selectorThumb else c.selectorTrack, MaterialTheme.colorScheme.onSurface, false, !busy, onDismiss, m) } }
        // Side by side; with very large text below each other, the safe one last, under the thumb.
        if (cancel == null) yes(Modifier.fillMaxWidth().padding(top = 20.dp))
        else if (LocalDensity.current.fontScale > 1.4f) Column(Modifier.fillMaxWidth().padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { yes(Modifier.fillMaxWidth()); no(Modifier.fillMaxWidth()) }
        else Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { no(Modifier.weight(1f)); yes(Modifier.weight(1f)) }
    }
}

@Composable
private fun BoxButton(text: String, color: Color, textColor: Color, loading: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val press = remember { MutableInteractionSource() }
    Box(
        modifier.pressable(press, enabled).clip(RoundedCornerShape(24.dp)).background(if (enabled || loading) color else color.copy(alpha = 0.4f))
            .clickable(press, null, enabled, role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = textColor)
        else Text(text, Modifier.wholeWords(), color = textColor, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), textAlign = TextAlign.Center)
    }
}
