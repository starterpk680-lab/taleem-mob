package store.taleemerp.core.designsystem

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The key that takes away the last digit. */
const val KEY_DELETE = "delete"

private val KEYS = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("000", "0", KEY_DELETE))

/** Big number keys on the page itself, for an amount. The phone's keyboard stays away. */
@Composable
fun Keypad(onKey: (String) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, keyHeight: Dp = 54.dp) = TextScaleAtMost(1.3f) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        KEYS.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    val press = remember { MutableInteractionSource() }
                    Box(
                        Modifier.weight(1f).pressable(press, enabled).height(keyHeight).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface)
                            .clickable(press, null, enabled, role = Role.Button) { onKey(key) }
                            .then(if (key == KEY_DELETE) Modifier.semantics { contentDescription = "Delete last digit" } else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (key == KEY_DELETE) Icon(TkIcons.Backspace, null, Modifier.size(25.dp), tint = MaterialTheme.colorScheme.onSurface)
                        else Text(key, style = MaterialTheme.typography.titleLarge.copy(fontSize = 23.sp), color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}
