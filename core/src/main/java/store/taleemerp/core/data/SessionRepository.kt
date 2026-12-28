package store.taleemerp.core.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import store.taleemerp.core.network.WebLinkRequest
import store.taleemerp.core.network.ApiClient
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.Device
import store.taleemerp.core.network.ForgotRequest
import store.taleemerp.core.network.LoginRequest
import store.taleemerp.core.network.Me
import store.taleemerp.core.network.PasswordRequest
import store.taleemerp.core.network.PushTokenRequest
import store.taleemerp.core.network.School
import store.taleemerp.core.network.TaleemApi
import store.taleemerp.core.network.apiCall

/** Device facts sent at sign-in so people can recognise their phones on the website. */
data class DeviceInfo(val name: String, val model: String, val osVersion: String, val appVersion: String)

/**
 * Sign-in, the signed-in user's profile (/me) and their devices.
 * /me is cached per account with its ETag: the app shows the saved copy
 * instantly and only downloads again when something changed.
 */
class SessionRepository(
    private val api: TaleemApi,
    private val store: AccountStore,
    private val device: DeviceInfo,
    private val snapshots: SnapshotStore? = null,
    private val drafts: SubmissionDrafts? = null,
    private val outbox: Outbox? = null,
) {
    private val _me = MutableStateFlow<Me?>(null)
    val me: StateFlow<Me?> = _me.asStateFlow()

    /** The token of the active account, read by the HTTP client for every request. */
    @Volatile
    var currentToken: String? = null
        private set

    @Volatile
    var currentBranch: Long? = null
        private set

    /** Loads the active account from storage. Returns false when nobody is signed in. */
    suspend fun restore(): Boolean {
        val a = store.active() ?: return false
        val token = store.tokenOf(a)
        if (token == null) {
            store.remove(a.key)
            return restore()
        }
        currentToken = token
        currentBranch = a.branchId
        _me.value = a.meJson?.let { withContext(Dispatchers.Default) { runCatching { ApiClient.json.decodeFromString(Me.serializer(), it) }.getOrNull() } }
        return true
    }

    suspend fun searchSchools(q: String): Result<List<School>> = apiCall { api.searchSchools(q).data }

    suspend fun school(slug: String): Result<School> = apiCall { api.school(slug).data }

    /** "Forgot?": a link by email, or the school is told. Gives the server's words, the same for every login. */
    suspend fun forgotPassword(school: School?, login: String): Result<String?> = apiCall { api.forgotPassword(ForgotRequest(login.trim(), school?.slug)).message }

    /**
     * Signs in. With [school] null the server finds the school from the login; when the
     * login works in several schools the result asks the person to choose one.
     * On success the account is saved and becomes active.
     */
    suspend fun signIn(school: School?, login: String, password: String): Result<SignInOutcome> = apiCall {
        val raw = api.login(LoginRequest(school?.slug, login.trim(), password, device.name, device.model, device.osVersion, device.appVersion))
        if (raw.chooseSchool) return@apiCall SignInOutcome.ChooseSchool(raw.schools)
        val res = SignedInReply(
            token = raw.token ?: throw ApiError.Unknown("The school did not finish signing you in. Please try again."),
            mustChangePassword = raw.mustChangePassword,
            school = raw.school ?: throw ApiError.Unknown("The school did not finish signing you in. Please try again."),
            user = raw.user ?: throw ApiError.Unknown("The school did not finish signing you in. Please try again."),
        )
        val account = Account(
            key = "${res.school.slug}:${res.user.id}",
            schoolSlug = res.school.slug,
            schoolName = res.school.name,
            schoolLogo = res.school.logoUrl ?: school?.logoUrl,
            userId = res.user.id,
            userName = res.user.name,
            roleLabel = res.user.roleLabel,
            encryptedToken = "",
        )
        if (!store.save(account, res.token)) {
            throw ApiError.Unknown("This phone could not store your sign-in securely. Please update Android or try another phone.")
        }
        currentToken = res.token
        currentBranch = null
        _me.value = null
        SignInOutcome.SignedIn(res.mustChangePassword)
    }

    private data class SignedInReply(val token: String, val mustChangePassword: Boolean, val school: store.taleemerp.core.network.LoginSchool, val user: store.taleemerp.core.network.LoginUser)

    /** A one-time link to [path] on this school's website, already signed in (screens that stay on the website). */
    suspend fun webLink(path: String?, embed: Boolean = false): Result<String> = apiCall { api.webLink(WebLinkRequest(path, embed)).url }

    /**
     * Refreshes /me. Uses the ETag so an unchanged profile costs almost no data.
     * Returns the fresh (or cached) profile.
     */
    suspend fun refreshMe(): Result<Me> = apiCall {
        val a = store.active() ?: throw ApiError.Unauthorized()
        val cached = _me.value
        val res = api.me(if (cached != null) a.meEtag else null)
        when {
            res.code() == 304 && cached != null -> cached
            res.isSuccessful && res.body() != null -> {
                val me = res.body()!!
                _me.value = me
                store.update(a.key) {
                    it.copy(
                        meJson = ApiClient.json.encodeToString(Me.serializer(), me),
                        meEtag = res.headers()["ETag"],
                        userName = me.user.name,
                        roleLabel = me.user.roleLabel,
                        schoolName = me.school.name,
                        schoolLogo = me.school.logoUrl,
                    )
                }
                me
            }
            else -> throw ApiError.fromHttp(res.code(), res.errorBody()?.string())
        }
    }

    suspend fun changePassword(current: String?, password: String, confirmation: String): Result<String> {
        val result = apiCall {
            api.changePassword(PasswordRequest(current?.takeIf { it.isNotBlank() }, password, confirmation)).message ?: "Password changed."
        }
        if (result.isSuccess) refreshMe()
        return result
    }

    suspend fun devices(): Result<List<Device>> = apiCall { api.devices().data }

    suspend fun signOutDevice(id: Long): Result<Unit> = apiCall { api.signOutDevice(id); Unit }

    /**
     * Tells every school account's server this phone's Firebase address, so
     * notifications of all the person's schools arrive. Accounts that already
     * have it are skipped; failures are tried again at the next start.
     * Returns how many accounts were updated.
     */
    suspend fun registerPush(fcmToken: String): Int {
        var n = 0
        for (a in store.all()) {
            if (a.pushToken == fcmToken) continue
            val token = store.tokenOf(a) ?: continue
            apiCall { api.pushToken("Bearer $token", PushTokenRequest(fcmToken)) }.getOrNull() ?: continue
            store.update(a.key) { it.copy(pushToken = fcmToken) }
            n++
        }
        if (n > 0 && _me.value != null) _me.value = _me.value?.let { it.copy(push = it.push.copy(registered = true)) }
        return n
    }

    /** Saves the person's reminder switches; the profile updates at once and goes back if the server refuses. */
    suspend fun setPreferences(p: store.taleemerp.core.network.Preferences): Result<store.taleemerp.core.network.Preferences> {
        val before = _me.value
        _me.value = before?.copy(preferences = p)
        val r = apiCall { api.preferences(p) }.map { it.preferences }
        r.onSuccess { saved -> _me.value = _me.value?.copy(preferences = saved) }
        if (r.isFailure) _me.value = before
        return r
    }

    /** The server no longer has this phone's address for the active account (e.g. another person signed in on it): send it again next time. */
    suspend fun markPushStale() {
        store.active()?.let { a -> if (a.pushToken != null) store.update(a.key) { it.copy(pushToken = null) } }
    }

    suspend fun switchTo(key: String) {
        store.setActive(key)
        restore()
    }

    suspend fun setBranch(id: Long) {
        store.active()?.let { a -> store.update(a.key) { it.copy(branchId = id, meEtag = null) } }
        currentBranch = id
    }

    /** Signs this phone out of the active school (server token removed when online). */
    suspend fun signOut() {
        val a = store.active() ?: return
        val token = store.tokenOf(a)
        if (token != null) apiCall { api.logout("Bearer $token") }
        forget(a.key)
    }

    /** Removes the active account locally, e.g. after the server says the token is no longer valid. */
    suspend fun forgetActive() {
        store.active()?.let { forget(it.key) }
    }

    private suspend fun forget(key: String) {
        snapshots?.clear(key)
        drafts?.clear(key)
        outbox?.clear(key)
        store.remove(key)
        currentToken = null
        currentBranch = null
        _me.value = null
        restore()
    }
}

/** What happened when signing in. */
sealed interface SignInOutcome {
    data class SignedIn(val mustChangePassword: Boolean) : SignInOutcome

    /** This login and password work in several schools; sign in again with the chosen one. */
    data class ChooseSchool(val schools: List<store.taleemerp.core.network.SchoolChoice>) : SignInOutcome
}
