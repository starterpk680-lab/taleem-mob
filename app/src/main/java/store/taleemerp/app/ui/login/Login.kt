package store.taleemerp.app.ui.login

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import store.taleemerp.core.designsystem.Hero
import store.taleemerp.core.designsystem.HeroHeadline
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.SegmentedControl
import store.taleemerp.core.designsystem.TextInput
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
import store.taleemerp.core.data.SignInOutcome
import store.taleemerp.core.network.SchoolChoice
import androidx.compose.ui.text.withStyle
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
    /** Set only when the person came through a school's link; otherwise the server finds the school. */
    val school: School? = null,
    /** The login and password work in several schools: pick one. */
    val choices: List<SchoolChoice> = emptyList(),
)

/**
 * Sign-in without choosing a school first: the server finds the school from the
 * login (asks "Which school?" only when the same login works in several).
 */
class LoginViewModel(private val session: SessionRepository, school: School? = null) : ViewModel() {
    val state = MutableStateFlow(LoginState(school = school))

    init {
        // A school link gives only the address: show the school's name and logo.
        if (school != null && school.name.isBlank()) {
            viewModelScope.launch { session.school(school.slug).onSuccess { full -> state.update { it.copy(school = full) } } }
        }
    }

    /** Sign in without a particular school. */
    fun anySchool() = state.update { it.copy(school = null, loginError = null, error = null) }

    /** Picked from "Which school?": sign in to that one. */
    fun choose(c: SchoolChoice, onDone: (mustChangePassword: Boolean) -> Unit) {
        state.update { it.copy(school = School(slug = c.slug, name = c.name, logoUrl = c.logoUrl, city = c.city), choices = emptyList()) }
        submit(onDone)
    }

    fun dismissChoices() = state.update { it.copy(choices = emptyList()) }

    fun onLogin(v: String) = state.update { it.copy(login = v, loginError = null, error = null) }
    fun onPassword(v: String) = state.update { it.copy(password = v, passwordError = null, error = null) }

    fun submit(onDone: (mustChangePassword: Boolean) -> Unit) {
        val s = state.value
        if (s.loading) return
        if (s.login.isBlank()) return state.update { it.copy(loginError = "Enter your mobile number, CNIC, username or email.") }
        if (s.password.isEmpty()) return state.update { it.copy(passwordError = "Enter your password.") }
        state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            session.signIn(state.value.school, LoginInput.clean(s.login), s.password)
                .onSuccess { outcome ->
                    when (outcome) {
                        is SignInOutcome.SignedIn -> { state.update { it.copy(loading = false, password = "") }; onDone(outcome.mustChangePassword) }
                        is SignInOutcome.ChooseSchool -> state.update { it.copy(loading = false, choices = outcome.schools) }
                    }
                }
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
fun LoginScreen(vm: LoginViewModel, onSignedIn: (Boolean) -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    LoginContent(s, s.school, vm::onLogin, vm::onPassword, { vm.submit(onSignedIn) }, vm::anySchool, onChoose = { vm.choose(it, onSignedIn) }, onDismissChoices = vm::dismissChoices)
}

/**
 * Sign-in (design handoff 2a): dark hero with the school, then a Phone / Email
 * switch with a sliding thumb. Phone takes the number after a fixed +92; the other
 * tab takes email, CNIC or username — the server accepts all of them.
 */
@Composable
fun LoginContent(
    s: LoginState,
    school: School?,
    onLogin: (String) -> Unit,
    onPassword: (String) -> Unit,
    onSubmit: () -> Unit,
    onAnySchool: () -> Unit,
    onChoose: (SchoolChoice) -> Unit = {},
    onDismissChoices: () -> Unit = {},
) {
    var show by remember { mutableStateOf(false) }
    var forgot by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(if (s.login.isBlank() || LoginInput.kind(s.login) == LoginInput.Kind.Phone) 0 else 1) }
    val passwordFocus = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    val context = LocalContext.current

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState())) {
            Hero(
                Modifier.fillMaxWidth(),
                padding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 30.dp),
                shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
            ) {
                Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars).height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 18.dp)) {
                    if (school != null && school.name.isNotBlank()) {
                        SchoolLogo(school.name, school.logoUrl, size = 44.dp)
                        Column(Modifier.weight(1f)) {
                            Text(school.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(listOfNotNull("School sign-in", school.city).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
                        }
                        Text(
                            "Any school",
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalTaleemColors.current.heroIcon,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAnySchool).padding(horizontal = 8.dp, vertical = 12.dp),
                        )
                    } else {
                        SchoolLogo("TaleemERP", null, size = 44.dp)
                        Column(Modifier.weight(1f)) {
                            Text(
                                androidx.compose.ui.text.buildAnnotatedString {
                                    append("Taleem")
                                    withStyle(androidx.compose.ui.text.SpanStyle(color = LocalTaleemColors.current.heroIcon)) { append("ERP") }
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp), color = Color.White,
                            )
                            Text("School management", style = MaterialTheme.typography.bodySmall, color = Color(0xFFCBD5E1))
                        }
                    }
                }
                HeroHeadline("Welcome ", "back", ".", Modifier.padding(top = 18.dp))
                Text(
                    if (school != null) "Sign in with the account your school gave you." else "Sign in with the account your school gave you. We open your school and the right dashboard for you.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal), color = Color(0xFFCBD5E1),
                )
            }

            Column(Modifier.padding(horizontal = 20.dp, vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SegmentedControl(listOf("Phone", "Email or ID"), tab, { if (it != tab) { tab = it; onLogin("") } })
                AnimatedContent(tab, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "loginField") { t ->
                    if (t == 0) {
                        TextInput(
                            value = s.login.filter { it.isDigit() }.trimStart('0'),
                            onValueChange = { onLogin(LoginInput.fromPhone(it)) },
                            label = "Mobile number",
                            prefix = "+92",
                            placeholder = "300 1234567",
                            error = s.loginError,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
                        )
                    } else {
                        TextInput(
                            value = s.login,
                            onValueChange = onLogin,
                            label = LoginInput.hint(s.login).let { if (LoginInput.kind(s.login) == LoginInput.Kind.Empty) "Email, CNIC or username" else it },
                            placeholder = "name@school.pk",
                            error = s.loginError,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next, autoCorrectEnabled = false),
                            keyboardActions = KeyboardActions(onNext = { passwordFocus.requestFocus() }),
                        )
                    }
                }
                TextInput(
                    value = s.password,
                    onValueChange = onPassword,
                    label = "Password",
                    labelAction = {
                        Text(
                            "Forgot?",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { forgot = true }.padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    },
                    error = s.passwordError,
                    trailing = {
                        IconButton(onClick = { show = !show }) {
                            Icon(if (show) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (show) "Hide password" else "Show password", tint = LocalTaleemColors.current.subtle)
                        }
                    },
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus(); onSubmit() }),
                    fieldModifier = Modifier.focusRequester(passwordFocus),
                )
                s.error?.let { ErrorNote(it) }
                Button(
                    onClick = { focus.clearFocus(); onSubmit() },
                    enabled = !s.loading,
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                ) {
                    if (s.loading) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Text("Log in", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(18.dp))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text("New school? ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "Register your institution",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(store.taleemerp.app.Site.base + "/register")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }.padding(vertical = 10.dp, horizontal = 2.dp),
                    )
                }
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }
    if (s.choices.isNotEmpty()) ChooseSchoolSheet(s.choices, onChoose, onDismissChoices)
    if (forgot) {
        AlertDialog(
            onDismissRequest = { forgot = false },
            title = { Text("Forgot your password?") },
            text = { Text("Ask your school office to reset it. They can set a new password for you from the TaleemERP website in a minute.") },
            confirmButton = { TextButton(onClick = { forgot = false }) { Text("OK") } },
        )
    }
}

/** "Which school?": the login and password work in more than one school (e.g. children in two schools). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ChooseSchoolSheet(choices: List<SchoolChoice>, onChoose: (SchoolChoice) -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        ChooseSchoolList(choices, onChoose)
    }
}

@Composable
fun ChooseSchoolList(choices: List<SchoolChoice>, onChoose: (SchoolChoice) -> Unit) {
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Which school?", style = MaterialTheme.typography.titleLarge)
            Text("Your login works in more than one school. Choose where to sign in — you can add the other one later from Profile.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            choices.forEach { c ->
                store.taleemerp.core.designsystem.TCard(onClick = { onChoose(c) }, padding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SchoolLogo(c.name, c.logoUrl, size = 40.dp)
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(listOfNotNull(c.roleLabel, c.city).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(androidx.compose.material.icons.Icons.AutoMirrored.Outlined.ArrowForward, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
}
