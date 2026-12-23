package store.taleemerp.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import store.taleemerp.core.designsystem.ThemeMode
import store.taleemerp.core.network.ApiClient

private val Context.store: DataStore<Preferences> by preferencesDataStore(name = "taleem")

/**
 * One saved sign-in per school. A parent with children in two schools keeps
 * both here and switches between them; the server never links them.
 * The token is stored encrypted; the last /me answer is kept so the app can
 * show the home screen instantly, even offline.
 */
@Serializable
data class Account(
    val key: String,                // "<school-slug>:<user-id>"
    val schoolSlug: String,
    val schoolName: String,
    val schoolLogo: String? = null,
    val userId: Long,
    val userName: String,
    val roleLabel: String,
    val encryptedToken: String,
    val meJson: String? = null,
    val meEtag: String? = null,
    val branchId: Long? = null,
    /** The phone's Firebase address last saved on the server for this account. */
    val pushToken: String? = null,
)

/**
 * The saved accounts (each with the whole /me answer) are JSON, and tokens are encrypted by the
 * phone's secure hardware, which can take a tenth of a second or more. So everything here runs on
 * [work]: the main thread never waits for it, also not when the app starts.
 */
class AccountStore(
    private val context: Context,
    private val cipher: TokenCipher = TokenCipher(),
    private val work: CoroutineDispatcher = Dispatchers.IO,
) {
    private val accountsKey = stringPreferencesKey("accounts")
    private val activeKey = stringPreferencesKey("active_account")
    private val themeKey = stringPreferencesKey("theme")
    private val lastSchoolKey = stringPreferencesKey("last_school")
    private val listSerializer = ListSerializer(Account.serializer())

    private fun decode(raw: String?): List<Account> =
        raw?.let { runCatching { ApiClient.json.decodeFromString(listSerializer, it) }.getOrNull() } ?: emptyList()

    val accounts: Flow<List<Account>> = context.store.data.map { decode(it[accountsKey]) }.flowOn(work)
    val activeKeyFlow: Flow<String?> = context.store.data.map { it[activeKey] }
    val theme: Flow<ThemeMode> = context.store.data.map { p -> runCatching { ThemeMode.valueOf(p[themeKey] ?: "System") }.getOrDefault(ThemeMode.System) }

    suspend fun all(): List<Account> = accounts.first()

    suspend fun active(): Account? = withContext(work) {
        val p = context.store.data.first()
        val list = decode(p[accountsKey])
        list.firstOrNull { it.key == p[activeKey] } ?: list.firstOrNull()
    }

    suspend fun tokenOf(a: Account): String? = withContext(work) { cipher.decrypt(a.encryptedToken) }

    /** Saves (or replaces) an account and makes it the active one. Returns false if the token could not be stored securely. */
    suspend fun save(a: Account, plainToken: String): Boolean = withContext(work) {
        val enc = cipher.encrypt(plainToken) ?: return@withContext false
        val stored = a.copy(encryptedToken = enc)
        context.store.edit { p ->
            val list = decode(p[accountsKey]).filterNot { it.key == stored.key } + stored
            p[accountsKey] = ApiClient.json.encodeToString(listSerializer, list)
            p[activeKey] = stored.key
        }
        true
    }

    suspend fun update(key: String, change: (Account) -> Account): Unit = withContext(work) {
        context.store.edit { p ->
            val list = decode(p[accountsKey]).map { if (it.key == key) change(it) else it }
            p[accountsKey] = ApiClient.json.encodeToString(listSerializer, list)
        }
    }

    suspend fun setActive(key: String) {
        context.store.edit { it[activeKey] = key }
    }

    suspend fun remove(key: String): Unit = withContext(work) {
        context.store.edit { p ->
            val list = decode(p[accountsKey]).filterNot { it.key == key }
            p[accountsKey] = ApiClient.json.encodeToString(listSerializer, list)
            if (p[activeKey] == key) {
                list.firstOrNull()?.let { p[activeKey] = it.key } ?: p.remove(activeKey)
            }
        }
    }

    suspend fun setTheme(mode: ThemeMode) {
        context.store.edit { it[themeKey] = mode.name }
    }

    /** The school chosen on the finder screen, so it is remembered if the app is closed mid-sign-in. */
    suspend fun setLastSchool(json: String?) {
        context.store.edit { if (json == null) it.remove(lastSchoolKey) else it[lastSchoolKey] = json }
    }

    suspend fun lastSchool(): String? = context.store.data.first()[lastSchoolKey]

    /** The child last chosen by a parent with several children (per school account). */
    fun selectedChild(accountKey: String): Flow<Long?> = context.store.data.map { it[stringPreferencesKey("child:$accountKey")]?.toLongOrNull() }

    suspend fun setSelectedChild(accountKey: String, childId: Long) {
        context.store.edit { it[stringPreferencesKey("child:$accountKey")] = childId.toString() }
    }
}
