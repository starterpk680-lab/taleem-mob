package store.taleemerp.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/*
 * The app's buttons, all fully rounded. Full-width ones are 54 dp high (Dimens.Button), small ones
 * inside a row at least 44 dp. Screens use these, not Material's: in dark mode a filled button is a
 * darker green (white text) than links are.
 */

/** Filled green button: the main action. */
@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = LocalTaleemColors.current.let { c ->
        ButtonDefaults.buttonColors(containerColor = c.button, contentColor = c.onButton, disabledContainerColor = c.button.copy(alpha = 0.4f), disabledContentColor = c.onButton)
    },
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) = Pressed { press ->
    androidx.compose.material3.Button(onClick, modifier.pressable(press, enabled), enabled, ButtonShape, colors, elevation = null, contentPadding = contentPadding, interactionSource = press, content = { ProvideTextStyle(Centred) { content() } })
}

/** A name of two lines stands in the middle of its button. */
private val Centred = TextStyle(textAlign = TextAlign.Center)

/** Light green button: any other action. */
@Composable
fun SoftButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val c = LocalTaleemColors.current
    Pressed { press ->
        androidx.compose.material3.Button(
            onClick, modifier.pressable(press, enabled), enabled, ButtonShape,
            ButtonDefaults.buttonColors(containerColor = c.soft, contentColor = c.link, disabledContainerColor = c.tile, disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            elevation = null, contentPadding = contentPadding, interactionSource = press, content = { ProvideTextStyle(Centred) { content() } },
        )
    }
}

/** Text only, in the green of links: Cancel, Later, Done. */
@Composable
fun TextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit,
) = Pressed { press ->
    androidx.compose.material3.TextButton(onClick, modifier.pressable(press, enabled), enabled, ButtonShape, ButtonDefaults.textButtonColors(contentColor = LocalTaleemColors.current.link), contentPadding = contentPadding, interactionSource = press, content = content)
}

/** A button that becomes smaller when pressed instead of showing Android's ripple. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Pressed(button: @Composable (MutableInteractionSource) -> Unit) {
    val press = remember { MutableInteractionSource() }
    CompositionLocalProvider(LocalRippleConfiguration provides null) { button(press) }
}

/** Full-width main button with a built-in loading state. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, loading: Boolean = false, enabled: Boolean = true) {
    // heightIn: grows with large text instead of cutting it.
    Button(onClick, modifier.fillMaxWidth().heightIn(min = Dimens.Button), enabled = enabled && !loading) {
        if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
        else Text(text, Modifier.wholeWords(), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** One choice of a few that wrap onto more lines; looks like the chips of [ChipRow]. */
@Composable
fun FilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val c = LocalTaleemColors.current
    androidx.compose.material3.FilterChip(
        selected, onClick, label, modifier, enabled, leadingIcon, shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surface, labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = c.button, selectedLabelColor = c.onButton, selectedLeadingIconColor = c.onButton,
        ),
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    )
}
