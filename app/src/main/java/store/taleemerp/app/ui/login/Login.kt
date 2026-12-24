package store.taleemerp.app.ui.login

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import store.taleemerp.app.ui.motion.AppSheet
import store.taleemerp.core.data.SessionRepository
import store.taleemerp.core.data.SignInOutcome
import store.taleemerp.core.designsystem.BarButton
import store.taleemerp.core.designsystem.Button
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.Dimens
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.Motion
import store.taleemerp.core.designsystem.SchoolLogo
import store.taleemerp.core.designsystem.Selector
import store.taleemerp.core.designsystem.SheetShape
import store.taleemerp.core.designsystem.TextInput
import store.taleemerp.core.designsystem.Tk
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.designsystem.WhiteStatusIcons
import store.taleemerp.core.designsystem.heroGradient
import store.taleemerp.core.designsystem.titleScaled
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.School
import store.taleemerp.core.network.SchoolChoice
import store.taleemerp.core.util.LoginInput

@Immutable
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
fun LoginScreen(vm: LoginViewModel, onBack: (() -> Unit)? = null, onSignedIn: (Boolean) -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    LoginContent(s, s.school, vm::onLogin, vm::onPassword, { vm.submit(onSignedIn) }, vm::anySchool, onChoose = { vm.choose(it, onSignedIn) }, onDismissChoices = vm::dismissChoices, onBack = onBack)
}

private val SheetOver = 28.dp

/** Moved up over what stands above it, without leaving a gap behind. */
private fun Modifier.liesOver(by: Dp) = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val up = by.roundToPx()
    layout(p.width, p.height - up) { p.place(0, -up) }
}

/**
 * Sign-in: a dark header with the school, over it a rounded sheet with a Phone / Email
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
    onBack: (() -> Unit)? = null,
) {
    var show by remember { mutableStateOf(false) }
    var forgot by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(if (s.login.isBlank() || LoginInput.kind(s.login) == LoginInput.Kind.Phone) 0 else 1) }
    val passwordFocus = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    val context = LocalContext.current

    val page = MaterialTheme.colorScheme.background
    WhiteStatusIcons()
    Box(Modifier.fillMaxSize().background(page).imePadding()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            LoginHeader(school, onAnySchool, onBack)
            Box(Modifier.liesOver(SheetOver).fillMaxWidth().clip(SheetShape).background(page), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Selector(listOf("Phone", "Email or ID"), tab, { if (it != tab) { tab = it; onLogin("") } })
                    AnimatedContent(tab, transitionSpec = { (fadeIn(Motion.quick()) togetherWith fadeOut(Motion.quick())).using(null) }, label = "loginField") { t ->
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
                                color = LocalTaleemColors.current.link,
                                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { forgot = true }.padding(horizontal = 4.dp, vertical = 4.dp),
                            )
                        },
                        error = s.passwordError,
                        trailing = {
                            IconButton(onClick = { show = !show }) {
                                Icon(if (show) TkIcons.EyeOff else TkIcons.Eye, if (show) "Hide password" else "Show password", tint = LocalTaleemColors.current.subtle)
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
                        modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.Button),
                    ) {
                        if (s.loading) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Text("Log in", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.width(8.dp))
                            Icon(TkIcons.Arrow, null, Modifier.size(18.dp))
                        }
                    }
                    FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically) {
                        Text("New school? ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "Register your institution",
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalTaleemColors.current.link,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(store.taleemerp.app.Site.base + "/register")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            }.padding(vertical = 10.dp, horizontal = 2.dp),
                        )
                    }
                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
        }
    }
    ChooseSchoolSheet(s.choices.takeIf { it.isNotEmpty() }, onChoose, onDismissChoices)
    if (forgot) {
        ConfirmBox("Forgot your password?", "Ask your school office to reset it. They can set a new password for you from the TaleemERP website in a minute.", "OK", onConfirm = { forgot = false }, onDismiss = { forgot = false }, danger = false, cancel = null)
    }
}

/** The dark header goes up behind the clock; the sheet with the fields lies over its end. */
@Composable
private fun LoginHeader(school: School?, onAnySchool: () -> Unit, onBack: (() -> Unit)?) = Box(Modifier.fillMaxWidth().heroGradient(), contentAlignment = Alignment.TopCenter) {
    Column(
        Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .widthIn(max = 520.dp).fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = SheetOver + 26.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (onBack != null) BarButton(TkIcons.Back, "Back", onBack, dark = true)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 10.dp)) {
            if (school != null && school.name.isNotBlank()) {
                SchoolLogo(school.name, school.logoUrl, size = 44.dp)
                Column(Modifier.weight(1f)) {
                    Text(school.name, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull("School sign-in", school.city).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted)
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
                        style = MaterialTheme.typography.titleLarge, color = Color.White,
                    )
                    Text("School management", style = MaterialTheme.typography.bodySmall, color = Tk.HeroMuted)
                }
            }
        }
        Text("Welcome back", style = MaterialTheme.typography.headlineLarge.titleScaled(), color = Color.White, modifier = Modifier.padding(top = 18.dp))
        Text(
            // Short with very large text, so the fields are not pushed off the screen.
            if (school != null || LocalDensity.current.fontScale > 1.4f) "Sign in with the account your school gave you." else "Sign in with the account your school gave you. We open your school and the right dashboard for you.",
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal), color = Tk.HeroMuted,
        )
    }
}

/** "Which school?": the login and password work in more than one school (e.g. children in two schools). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ChooseSchoolSheet(choices: List<SchoolChoice>?, onChoose: (SchoolChoice) -> Unit, onDismiss: () -> Unit) {
    AppSheet(choices, onDismiss, color = MaterialTheme.colorScheme.surface) {
        ChooseSchoolList(it, onChoose)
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
                        Icon(TkIcons.Arrow, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
}
