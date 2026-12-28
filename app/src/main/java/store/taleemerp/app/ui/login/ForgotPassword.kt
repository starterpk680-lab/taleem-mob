package store.taleemerp.app.ui.login

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import store.taleemerp.core.data.ApiWriter
import store.taleemerp.core.designsystem.ConfirmBox
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.MessageResponse
import store.taleemerp.core.network.School
import store.taleemerp.core.util.LoginInput

/** The "Forgot?" box: the question, then the answer in its place. */
@Immutable
data class Forgot(val login: String, val sending: Boolean = false, val answer: String? = null, val error: String? = null)

/**
 * "Forgot?": asks for a new password for the login already typed. An account with an email gets a
 * link; everyone else's school is told and gives a new password. What the server says is shown as
 * it is: it never tells whether the login exists.
 */
class ForgotPassword(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<LoginState>,
    private val ask: suspend (School?, String) -> Result<String?>,
) {
    fun open() = state.update {
        if (it.login.isBlank()) it.copy(loginError = "Type your login here first, then tap “Forgot?”.") else it.copy(loginError = null, forgot = Forgot(LoginInput.clean(it.login)))
    }

    fun close() = state.update { if (it.forgot?.sending == true) it else it.copy(forgot = null) }

    fun send() {
        val now = state.value.forgot ?: return
        if (now.sending || now.answer != null) return
        state.update { it.copy(forgot = now.copy(sending = true, error = null)) }
        scope.launch {
            ask(state.value.school, now.login)
                .onSuccess { words -> state.update { it.copy(forgot = Forgot(now.login, answer = words?.ifBlank { null } ?: AskOffice)) } }
                .onFailure { e ->
                    when (e) {
                        // Something about the login itself (needs the school's code): say it at the field.
                        is ApiError.Validation -> state.update { it.copy(forgot = null, loginError = e.message) }
                        // A website without this page yet.
                        is ApiError.NotFound -> state.update { it.copy(forgot = Forgot(now.login, answer = AskOffice)) }
                        else -> state.update { it.copy(forgot = Forgot(now.login, error = e.message)) }
                    }
                }
        }
    }

    companion object {
        const val AskOffice = "Please ask your school office. They can set a new password for you in a minute."
    }
}

/** Sends it to the website, which gives the words to show. */
suspend fun ApiWriter.askForPassword(school: School?, login: String): Result<String?> =
    json("POST", "api/v1/auth/forgot", buildJsonObject { put("login", login); if (school != null) put("school", school.slug) }, MessageResponse.serializer()).map { it.message }

@Composable
fun ForgotBox(f: Forgot, actions: ForgotPassword?) {
    val close = { actions?.close(); Unit }
    if (f.answer != null) {
        ConfirmBox(if (f.answer == ForgotPassword.AskOffice) "Forgot your password?" else "Request sent", f.answer, "OK", onConfirm = close, onDismiss = close, danger = false, cancel = null)
    } else {
        val problem: (@Composable ColumnScope.() -> Unit)? = if (f.error == null) null else ({ ErrorNote(f.error) })
        ConfirmBox(
            "Ask for a new password?",
            "For ${f.login}. If your account has an email, a link comes there. If not, your school gives you a new password.",
            "Ask", onConfirm = { actions?.send() }, onDismiss = close, danger = false, busy = f.sending,
            content = problem,
        )
    }
}
