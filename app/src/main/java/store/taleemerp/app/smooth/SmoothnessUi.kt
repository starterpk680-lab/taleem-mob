package store.taleemerp.app.smooth

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.Locale
import store.taleemerp.app.BuildConfig
import store.taleemerp.app.ui.motion.AppSheet
import store.taleemerp.core.designsystem.Accent
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.IconTile
import store.taleemerp.core.designsystem.ListDivider
import store.taleemerp.core.designsystem.ListRow
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TkIcons

/** Thin strip above every page while the check is on. It says nothing that changes, so it draws nothing by itself. */
@Composable
fun SmoothnessStrip(state: SmoothnessMeter.State, onFinish: () -> Unit) {
    if (state != SmoothnessMeter.State.On) return
    Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.fillMaxWidth().heightIn(min = Dimens.Touch).padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(TkIcons.Clock, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Smoothness check is on. Use the app for a minute.", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onFinish) { Text("Finish") }
        }
    }
}

/** What came out, in words, and as a text to send. */
@Composable
fun SmoothnessSheet(done: SmoothnessMeter.State.Done?, onSend: (String) -> Unit, onClose: () -> Unit) {
    AppSheet(done, onClose) { SmoothnessResult(it.result, onSend, onClose) }
}

@Composable
fun SmoothnessResult(r: Smoothness?, onSend: (String) -> Unit, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Smoothness check", style = MaterialTheme.typography.titleLarge)
        if (r == null) {
            Text("Too little happened on the screen to say anything. Start it again, scroll and open some pages, then tap Finish.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            TCard(padding = RowsPadding, spacing = 0.dp) {
                Verdict(r.smooth, "Pictures in time: ${one(r.inTime)}%", "Goal: 95% or more")
                ListDivider()
                Verdict(r.neverFrozen, if (r.neverFrozen) "It never froze" else "It froze ${r.frozen} time${if (r.frozen > 1) "s" else ""}", "Goal: never longer than 0.7 seconds")
                if (r.taps > 0) {
                    ListDivider()
                    Verdict(r.quick, "Quick answer to ${r.tapsInTime} of ${r.taps} taps", "Goal: within 100 ms. Slowest: ${ms(r.slowestTap)}")
                }
            }
            Text(
                "${r.frames} pictures in ${r.seconds} seconds, screen with ${r.hz} per second. One picture usually takes ${ms(r.usual)}, a slow one ${ms(r.slow)}, the slowest took ${ms(r.slowest)}.",
                Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PrimaryButton("Send result", { onSend(smoothnessText(r)) }, Modifier.fillMaxWidth())
        }
        TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Close") }
    }
}

@Composable
private fun Verdict(good: Boolean, title: String, text: String) = ListRow(title, text = text, picture = { IconTile(if (good) TkIcons.Tick else TkIcons.Alert, accent = if (good) Accent.Green else Accent.Red) })

private fun one(x: Double) = String.format(Locale.ENGLISH, "%.1f", x)
private fun ms(x: Double) = (if (x < 10) one(x) else x.toLong().toString()) + "\u00A0ms"

/** Only numbers, the kind of phone and the version of the app. */
internal fun smoothnessText(r: Smoothness, phone: String = "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}", app: String = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"): String = listOf(
    "TaleemERP smoothness check",
    "$phone, app $app",
    "Pictures in time: ${one(r.inTime)}% of ${r.frames} (goal 95%)",
    "Frozen longer than 0.7 s: ${r.frozen}",
    "Taps answered within 100 ms: ${r.tapsInTime} of ${r.taps}, slowest ${ms(r.slowestTap)}",
    "Usual ${ms(r.usual)}, slow (95%) ${ms(r.slow)}, slowest ${ms(r.slowest)}; ${r.hz} Hz, ${r.seconds} s",
).joinToString("\n")
