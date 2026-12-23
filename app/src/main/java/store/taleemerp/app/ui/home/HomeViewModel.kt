package store.taleemerp.app.ui.home

import androidx.compose.runtime.Immutable
import store.taleemerp.app.ui.web.clearWebSession
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import store.taleemerp.core.data.Account
import store.taleemerp.core.data.AccountStore
import store.taleemerp.core.data.SessionRepository
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.Device
import store.taleemerp.core.util.NetworkMonitor

@Immutable
data class HomeUi(
    val refreshing: Boolean = false,
    val error: String? = null,
    val blocked: String? = null,
    val devices: List<Device>? = null,
    val devicesError: String? = null,
    val prefsError: String? = null,
)

class HomeViewModel(
    private val session: SessionRepository,
    private val store: AccountStore,
    network: NetworkMonitor,
) : ViewModel() {
    val me = session.me
    val ui = MutableStateFlow(HomeUi())
    val online: StateFlow<Boolean> = network.online.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    val theme: StateFlow<ThemeMode> = store.theme.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.System)
    val accounts: StateFlow<Pair<List<Account>, String?>> = combine(store.accounts, store.activeKeyFlow) { a, k -> a to k }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList<Account>() to null)

    init {
        refresh()
    }

    /** True while the school is preparing a signed-in website link. */
    val openingWebsite = MutableStateFlow(false)

    /**
     * Opens a website page already signed in: the school gives a one-time link that works
     * for two minutes. If that fails (offline, old server) the plain page opens instead
     * and the website asks to sign in.
     */
    fun openOnWebsite(path: String, plainUrl: String, embed: Boolean = false, open: (String) -> Unit) {
        if (openingWebsite.value) return
        openingWebsite.value = true
        viewModelScope.launch {
            val url = session.webLink(path, embed).getOrNull() ?: plainUrl
            openingWebsite.value = false
            open(url)
        }
    }

    /** Shows the saved copy first; this only updates it in the background. */
    fun refresh() {
        if (ui.value.refreshing) return
        ui.update { it.copy(refreshing = true, error = null) }
        viewModelScope.launch {
            session.refreshMe()
                .onSuccess { ui.update { it.copy(refreshing = false, blocked = null) } }
                .onFailure { e ->
                    ui.update {
                        it.copy(
                            refreshing = false,
                            error = if (e is ApiError.Unauthorized) null else e.message,
                            blocked = (e as? ApiError.Locked)?.message,
                        )
                    }
                }
        }
    }

    fun loadDevices() {
        viewModelScope.launch {
            session.devices()
                .onSuccess { list -> ui.update { it.copy(devices = list, devicesError = null) } }
                .onFailure { e -> ui.update { it.copy(devicesError = e.message) } }
        }
    }

    fun signOutDevice(id: Long) {
        viewModelScope.launch {
            session.signOutDevice(id).onSuccess { loadDevices() }.onFailure { e -> ui.update { it.copy(devicesError = e.message) } }
        }
    }

    /** Turns the evening or morning homework reminder on or off for this person (this school account). */
    fun setReminders(evening: Boolean? = null, morning: Boolean? = null) {
        val now = me.value?.preferences ?: return
        val next = now.copy(remindersEvening = evening ?: now.remindersEvening, remindersMorning = morning ?: now.remindersMorning)
        ui.update { it.copy(prefsError = null) }
        viewModelScope.launch {
            session.setPreferences(next).onFailure { e -> ui.update { it.copy(prefsError = "Not saved: ${e.message}") } }
        }
    }

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { store.setTheme(mode) }

    fun switchTo(key: String, done: () -> Unit) = viewModelScope.launch {
        clearWebSession()
        session.switchTo(key)
        ui.update { HomeUi() }
        done()
        refresh()
    }

    fun signOut(done: (anotherAccountLeft: Boolean) -> Unit) = viewModelScope.launch {
        clearWebSession()
        session.signOut()
        done(store.active() != null)
    }
}
