package store.taleemerp.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** What stands in a dark header: a big amount, a ring, round buttons. */

/**
 * The amount a money page is about. The eye hides it, for when somebody looks along at the counter.
 * Null: it has not come yet.
 */
@Composable
fun HeroAmount(label: String, amount: Double?, hidden: Boolean, onHide: (Boolean) -> Unit, modifier: Modifier = Modifier, below: String? = null, belowColor: Color = Tk.HeroMuted) {
    val style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp, lineHeight = 42.sp).titleScaled(1.3f)
    Column(modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            when {
                amount == null -> Box(Modifier.height(44.dp), contentAlignment = Alignment.CenterStart) { Box(Modifier.width(180.dp).height(28.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.1f))) }
                hidden -> Text("Rs •••••••", Modifier.weight(1f, fill = false).semantics { contentDescription = "Amount hidden" }, style = style, color = Color.White, maxLines = 1)
                else -> MoneyTotal(amount, Modifier.weight(1f, fill = false), style = style, color = Color.White)
            }
            if (amount != null) Box(
                Modifier.size(Dimens.Touch).clip(CircleShape).clickable(role = Role.Button) { onHide(!hidden) }.semantics { contentDescription = if (hidden) "Show amounts" else "Hide amounts" },
                contentAlignment = Alignment.Center,
            ) { Icon(if (hidden) TkIcons.EyeOff else TkIcons.Eye, null, Modifier.size(22.dp), tint = Color.White) }
        }
        if (below != null) Text(below, Modifier.wholeWords(), style = MaterialTheme.typography.bodySmall, color = belowColor)
    }
}

/** A round see-through button with its name under it, four beside each other. */
@Composable
fun HeroButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val press = remember { MutableInteractionSource() }
    Column(
        modifier.pressable(press).clickable(press, null, role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(Modifier.size(54.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(23.dp), tint = Color.White) }
        Text(label, Modifier.wholeWords(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 13.sp), color = Color.White, textAlign = TextAlign.Center, maxLines = 1)
    }
}

/** How much of something is done, as a ring; on the dark header unless [track] says otherwise. It fills once, when the screen opens for the first time. */
@Composable
fun Ring(fraction: Float, modifier: Modifier = Modifier, size: Dp = 104.dp, color: Color = RingGreen, track: Color = Color.White.copy(alpha = 0.15f), thick: Dp = 13.dp, content: @Composable () -> Unit) {
    val entrance = LocalEntrance.current
    val fill = remember { Animatable(if (entrance?.counts() == true) 0f else fraction) }
    LaunchedEffect(fraction) { if (fill.value != fraction) fill.animateTo(fraction, Motion.count()) }
    Box(
        modifier.size(size).drawBehind {
            val line = Stroke(thick.toPx(), cap = StrokeCap.Round)
            val edge = line.width / 2
            val inside = Size(this.size.width - line.width, this.size.height - line.width)
            drawArc(track, 0f, 360f, false, Offset(edge, edge), inside, style = line)
            if (fill.value > 0f) drawArc(color, -90f, 360f * fill.value, false, Offset(edge, edge), inside, style = line)
        },
        contentAlignment = Alignment.Center,
    ) { content() }
}

private val RingGreen = Color(0xFF22C58B)

/** How much of something there is, as a bar on a light card ("84 of 100"). It stands still: a list may have many. */
@Composable
fun Meter(fraction: Float, modifier: Modifier = Modifier, color: Color = LocalTaleemColors.current.button) {
    val track = LocalTaleemColors.current.track
    Box(
        modifier.fillMaxWidth().height(8.dp).drawBehind {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(track, cornerRadius = r)
            val w = size.width * fraction.coerceIn(0f, 1f)
            // Never thinner than it is high, or the round ends would not fit.
            if (w > 0f) drawRoundRect(color, size = Size(w.coerceAtLeast(size.height), size.height), cornerRadius = r)
        },
    )
}
