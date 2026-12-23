package store.taleemerp.app.ui.password

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import store.taleemerp.core.data.SessionRepository
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.TextButton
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
    val pw = PasswordVisualTransformation()
    val opts = KeyboardOptions(keyboardType = KeyboardType.Password)

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (firstTime) "Choose your own password" else "Change password", style = MaterialTheme.typography.headlineMedium)
            Text(
                if (firstTime) "For your safety, replace the password the school gave you. You will use the new one from now on."
                else "Your other phones will be signed out. This phone stays signed in.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!firstTime) {
                OutlinedTextField(s.current, { vm.set(current = it) }, label = { Text("Current password") }, singleLine = true, visualTransformation = pw, keyboardOptions = opts,
                    isError = s.fieldErrors["current_password"] != null, supportingText = s.fieldErrors["current_password"]?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth())
            }
            OutlinedTextField(s.password, { vm.set(password = it) }, label = { Text("New password") }, singleLine = true, visualTransformation = pw, keyboardOptions = opts,
                isError = s.fieldErrors["password"] != null, supportingText = { Text(s.fieldErrors["password"] ?: "At least 8 characters, with letters and numbers.") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(s.confirm, { vm.set(confirm = it) }, label = { Text("Type it again") }, singleLine = true, visualTransformation = pw, keyboardOptions = opts,
                isError = s.fieldErrors["password_confirmation"] != null, supportingText = s.fieldErrors["password_confirmation"]?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth())
            s.error?.let { ErrorNote(it) }
            PrimaryButton("Save password", onClick = { vm.submit(firstTime, onDone) }, loading = s.loading)
            onCancel?.let { TextButton(onClick = it, modifier = Modifier.fillMaxWidth()) { Text("Cancel") } }
        }
    }
}
