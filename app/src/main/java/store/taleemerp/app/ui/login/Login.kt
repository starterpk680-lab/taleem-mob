package store.taleemerp.app.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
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
import store.taleemerp.core.designsystem.PrimaryButton
import store.taleemerp.core.designsystem.SchoolLogo
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.School
import store.taleemerp.core.util.LoginInput

data class LoginState(
    val login: String = "",
    val password: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val loginError: String? = null,
    val passwordError: String? = null,
)

class LoginViewModel(private val session: SessionRepository, private val school: School) : ViewModel() {
    val state = MutableStateFlow(LoginState())

    fun onLogin(v: String) = state.update { it.copy(login = v, loginError = null, error = null) }
    fun onPassword(v: String) = state.update { it.copy(password = v, passwordError = null, error = null) }

    fun submit(onDone: (mustChangePassword: Boolean) -> Unit) {
        val s = state.value
        if (s.loading) return
        if (s.login.isBlank()) return state.update { it.copy(loginError = "Enter your mobile number, CNIC, username or email.") }
        if (s.password.isEmpty()) return state.update { it.copy(passwordError = "Enter your password.") }
        state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            session.signIn(school, LoginInput.clean(s.login), s.password)
                .onSuccess { must -> state.update { it.copy(loading = false, password = "") }; onDone(must) }
                .onFailure { e ->
                    val field = (e as? ApiError.Validation)?.fields
                    state.update {
                        it.copy(
                            loading = false,
                            loginError = field?.get("login") ?: field?.get("school"),
                            passwordError = field?.get("password"),
                            error = if (field.isNullOrEmpty()) e.message else null,
                        )
                    }
                }
        }
    }
}

@Composable
fun LoginScreen(vm: LoginViewModel, school: School, onChangeSchool: () -> Unit, onSignedIn: (Boolean) -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    LoginContent(s, school, vm::onLogin, vm::onPassword, { vm.submit(onSignedIn) }, onChangeSchool)
}

@Composable
fun LoginContent(s: LoginState, school: School, onLogin: (String) -> Unit, onPassword: (String) -> Unit, onSubmit: () -> Unit, onChangeSchool: () -> Unit) {
    var show by remember { mutableStateOf(false) }
    val passwordFocus = remember { FocusRequester() }
    val focus = LocalFocusManager.current

    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(color = MaterialTheme.colorScheme.surface, shape = MaterialTheme.shapes.large, tonalElevation = 1.dp) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SchoolLogo(school.name, school.logoUrl, size = 48.dp)
                    Column(Modifier.weight(1f)) {
                        Text(school.name, style = MaterialTheme.typography.titleMedium)
                        Text("School sign-in", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = onChangeSchool) { Text("Change") }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("Sign in", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Use the mobile number, CNIC, username or email your school gave you.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = s.login,
                onValueChange = onLogin,
                label = { Text(LoginInput.hint(s.login)) },
                leadingIcon = { Icon(Icons.Outlined.Badge, null) },
                singleLine = true,
                isError = s.loginError != null,
                supportingText = s.loginError?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
            )
            OutlinedTextField(
                value = s.password,
                onValueChange = onPassword,
                label = { Text("Password") },
                leadingIcon = { Icon(Icons.Outlined.Lock, null) },
                trailingIcon = {
                    IconButton(onClick = { show = !show }) {
                        Icon(if (show) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (show) "Hide password" else "Show password")
                    }
                },
                singleLine = true,
                isError = s.passwordError != null,
                supportingText = s.passwordError?.let { { Text(it) } },
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus(); onSubmit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(passwordFocus),
                shape = MaterialTheme.shapes.medium,
            )
            s.error?.let { ErrorNote(it) }
            PrimaryButton("Sign in", onClick = { focus.clearFocus(); onSubmit() }, loading = s.loading)
            Text(
                "Forgot your password? Ask your school office to reset it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
