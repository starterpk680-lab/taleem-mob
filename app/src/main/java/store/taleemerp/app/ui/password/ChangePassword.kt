package store.taleemerp.app.ui.password

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import store.taleemerp.core.data.SessionRepository
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.FormPage
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.TCard
import store.taleemerp.core.designsystem.TextButton
import store.taleemerp.core.designsystem.TextInput
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.network.ApiError

data class PasswordState(
    val current: String = "",
    val password: String = "",
    val confirm: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
)

class ChangePasswordViewModel(private val session: SessionRepository) : ViewModel() {
    val state = MutableStateFlow(PasswordState())

    fun set(current: String? = null, password: String? = null, confirm: String? = null) = state.update {
        it.copy(current = current ?: it.current, password = password ?: it.password, confirm = confirm ?: it.confirm, error = null, fieldErrors = emptyMap())
    }

    fun submit(firstTime: Boolean, onDone: () -> Unit) {
        val s = state.value
        val local = buildMap {
            if (!firstTime && s.current.isEmpty()) put("current_password", "Enter your current password.")
            if (s.password.length < 8) put("password", "Use at least 8 characters, with letters and numbers.")
            else if (s.password != s.confirm) put("password_confirmation", "The two passwords do not match.")
        }
        if (local.isNotEmpty()) return state.update { it.copy(fieldErrors = local) }
        state.update { it.copy(loading = true) }
        viewModelScope.launch {
            session.changePassword(if (firstTime) null else s.current, s.password, s.confirm)
                .onSuccess { state.update { PasswordState() }; onDone() }
                .onFailure { e ->
                    val fields = (e as? ApiError.Validation)?.fields.orEmpty()
                    state.update { it.copy(loading = false, fieldErrors = fields, error = if (fields.isEmpty()) e.message else null) }
                }
        }
    }
}

@Composable
fun ChangePasswordScreen(vm: ChangePasswordViewModel, firstTime: Boolean, onDone: () -> Unit, onCancel: (() -> Unit)?) {
    val s by vm.state.collectAsStateWithLifecycle()
    ChangePasswordForm(s, firstTime, vm::set, { vm.submit(firstTime, onDone) }, onCancel)
}

/** [onCancel] goes back, or signs out where the school's first password must be replaced ([firstTime]). */
@Composable
fun ChangePasswordForm(s: PasswordState, firstTime: Boolean, onChange: (current: String?, password: String?, confirm: String?) -> Unit, onSave: () -> Unit, onCancel: (() -> Unit)?) {
    FormPage(if (firstTime) "Your own password" else "Change password", onBack = onCancel.takeIf { !firstTime }, bar = { PrimaryButton("Save password", onSave, Modifier.weight(1f), loading = s.loading, enabled = !s.loading) }) {
        Text(
            if (firstTime) "For your safety, replace the password the school gave you. You will use the new one from now on."
            else "Your other phones will be signed out. This phone stays signed in.",
            Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        s.error?.let { ErrorNote(it) }
        TCard(spacing = 14.dp) {
            if (!firstTime) Secret(s.current, { onChange(it, null, null) }, "Current password", s.fieldErrors["current_password"])
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Secret(s.password, { onChange(null, it, null) }, "New password", s.fieldErrors["password"])
                if (s.fieldErrors["password"] == null) Text("At least 8 characters, with letters and numbers.", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Secret(s.confirm, { onChange(null, null, it) }, "New password again", s.fieldErrors["password_confirmation"], last = true, onSave = onSave)
        }
        if (firstTime && onCancel != null) TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("Log out") }
    }
}

/** A password field that can be looked at: most mistakes in a new password are typing mistakes. */
@Composable
private fun Secret(value: String, onChange: (String) -> Unit, label: String, error: String?, last: Boolean = false, onSave: () -> Unit = {}) {
    var shown by rememberSaveable { mutableStateOf(false) }
    TextInput(
        value, onChange, label, error = error, visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = if (last) ImeAction.Done else ImeAction.Next),
        keyboardActions = KeyboardActions(onDone = { onSave() }),
        trailing = {
            IconButton(onClick = { shown = !shown }) { Icon(if (shown) TkIcons.EyeOff else TkIcons.Eye, if (shown) "Hide $label" else "Show $label", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        },
    )
}
