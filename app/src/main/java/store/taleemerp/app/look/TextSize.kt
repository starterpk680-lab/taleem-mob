package store.taleemerp.app.look

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import store.taleemerp.app.ui.motion.AppSheet
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.RowDivider
import store.taleemerp.core.designsystem.RowsPadding
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.wholeWords

/** How large the app writes, chosen in the profile. */
enum class TextSize(val label: String) { Fit("Fits the screen"), Large("Large"), Largest("Largest") }

/** The width the design was made for, and the narrowest phone. In between, a narrower phone gets smaller letters, so that a page looks the same there. */
private const val DESIGN_WIDTH = 360f
private const val NARROW_WIDTH = 320f

/** From here on the phone's own setting says that this person needs large letters. */
private const val NEEDS_LARGE = 1.3f

/**
 * How much larger than designed the app writes. [phone]: the phone's own text setting (1 = normal),
 * [width]: its narrow side in dp.
 *
 * Fits the screen: the design's sizes, 0.9 of them on a narrow phone. The phone's setting still
 * counts, but only as far as the pages keep their look: up to 1.15, on a narrow phone 0.95. Who needs
 * more chooses Large or Largest, which is as large as the phone says, up to double.
 */
fun textScale(size: TextSize, phone: Float, width: Int): Float = when (size) {
    TextSize.Fit -> {
        // 0 on the narrowest phone, 1 where the design fits.
        val room = if (width <= 0) 1f else ((width - NARROW_WIDTH) / (DESIGN_WIDTH - NARROW_WIDTH)).coerceIn(0f, 1f)
        (phone * (0.9f + 0.1f * room)).coerceIn(0.85f, 0.95f + 0.2f * room)
    }
    TextSize.Large -> 1.3f
    TextSize.Largest -> phone.coerceIn(1.6f, 2f)
}

/** Keeps the choice on this phone. Read before the first picture, so it lies in a small file of its own. */
class TextSizes(context: Context) {
    private val prefs = (context.applicationContext ?: context).getSharedPreferences("look", Context.MODE_PRIVATE)

    var chosen: TextSize
        get() = TextSize.entries.firstOrNull { it.name == prefs.getString("text", null) } ?: TextSize.Fit
        private set(value) = prefs.edit().putString("text", value.name).apply()

    /** [phone]: the settings of the phone itself, not those of a page that writes larger already. */
    fun scale(phone: Configuration, size: TextSize = chosen): Float = textScale(size, phone.fontScale, phone.smallestScreenWidthDp)

    /** Asked once, and only where the phone is set to large letters: the app writes smaller than that person is used to. */
    fun mayAsk(phone: Configuration): Boolean = phone.fontScale >= NEEDS_LARGE && !prefs.contains("text")

    fun choose(size: TextSize, activity: Activity) {
        chosen = size
        apply(activity)
    }

    /**
     * Writes in the chosen size from now on. The window stays: opened anew (`recreate`) while a sheet
     * is still closing, Android sometimes gave the focus to no window, and Back got no answer.
     */
    fun apply(activity: Activity) {
        val wanted = scale(activity.baseContext.resources.configuration)
        val resources = activity.resources
        if (abs(resources.configuration.fontScale - wanted) < 0.01f) return
        val next = Configuration(resources.configuration).apply { fontScale = wanted }
        @Suppress("DEPRECATION") // What is offered instead needs a new window.
        resources.updateConfiguration(next, resources.displayMetrics)
        activity.window.decorView.dispatchConfigurationChanged(next)
    }
}

/** Three sizes, each written as large as it is. [asking]: the app asks by itself, at the first start. */
@Composable
fun TextSizeSheet(open: Boolean, chosen: TextSize, scale: (TextSize) -> Float, asking: Boolean, onChoose: (TextSize) -> Unit, onClose: () -> Unit) =
    AppSheet(chosen.takeIf { open }, onClose) { TextSizeChoice(it, scale, asking, onChoose) }

@Composable
fun TextSizeChoice(chosen: TextSize, scale: (TextSize) -> Float, asking: Boolean, onChoose: (TextSize) -> Unit) {
    val density = LocalDensity.current
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(if (asking) "Which size can you read easily?" else "Text size", style = MaterialTheme.typography.titleLarge)
            if (asking) Text("Your phone is set to large text. You can change this later in your profile.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TCard(Modifier.selectableGroup(), padding = RowsPadding, spacing = 0.dp) {
            TextSize.entries.forEachIndexed { i, size ->
                if (i > 0) RowDivider(Modifier.padding(horizontal = 16.dp))
                Row(
                    Modifier.fillMaxWidth().selectable(size == chosen, role = Role.RadioButton) { onChoose(size) }.heightIn(min = Dimens.Row).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.weight(1f)) {
                        CompositionLocalProvider(LocalDensity provides Density(density.density, scale(size))) {
                            Text(size.label, Modifier.wholeWords(), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    if (size == chosen) Icon(TkIcons.Tick, null, Modifier.size(22.dp), tint = LocalTaleemColors.current.link)
                }
            }
        }
    }
}
