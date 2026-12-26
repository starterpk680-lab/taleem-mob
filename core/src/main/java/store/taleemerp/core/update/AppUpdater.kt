package store.taleemerp.core.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import store.taleemerp.core.network.ApiClient
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** What the website says the newest version is (made by the app build, uploaded with the APK). */
@Serializable
data class Release(
    @SerialName("version_code") val versionCode: Int,
    @SerialName("version_name") val versionName: String = "",
    val url: String,
    val sha256: String = "",
    val size: Long = 0,
    val notes: String = "",
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val progress: Float) : UpdateState
    /** Downloaded and checked; Android's install screen is next (one tap by the person). */
    data class Ready(val release: Release, val file: File) : UpdateState
    /** Android needs "Install unknown apps" switched on for this app once. */
    data class NeedsPermission(val release: Release, val file: File) : UpdateState
    data class Failed(val message: String, val release: Release? = null) : UpdateState
}

/**
 * Keeps the app up to date without Play Store:
 * 1. asks the website for the newest version (`/api/v1/app/latest?app=…`);
 * 2. asks once more when "Update" is tapped, downloads the newest and checks its SHA-256, so a
 *    broken or changed file is never installed;
 * 3. opens Android's install screen. The new version replaces the old one in place
 *    (same app id and signing key), keeping sign-in and data.
 * Android never allows installing silently from outside Play Store, so the last step is one tap.
 */
class AppUpdater(
    private val context: Context,
    private val baseUrl: String,
    private val app: String,
    private val currentVersion: Int,
    private val authority: String,
    client: OkHttpClient? = null,
    address: store.taleemerp.core.network.ServerAddress? = null,
) {
    private val http = (client ?: OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build())
        .let { c -> address?.client(c) ?: c }
    private val prefs = context.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private val dir get() = File(context.cacheDir, "updates").apply { mkdirs() }

    /** At most once an hour unless [force] (the "Check for updates" button). The check is one tiny request. */
    suspend fun check(force: Boolean = false) {
        if (!force && System.currentTimeMillis() - prefs.getLong("checked", 0) < 3600_000L) {
            withContext(Dispatchers.IO) { prefs.getString("release", null)?.let { cached -> runCatching { ApiClient.json.decodeFromString(Release.serializer(), cached) }.getOrNull() } }
                ?.takeIf { it.versionCode > currentVersion }?.let { _state.value = UpdateState.Available(it) }
            return
        }
        _state.value = UpdateState.Checking
        _state.value = withContext(Dispatchers.IO) {
            try {
                latest().use { res ->
                    when {
                        res.code == 404 -> UpdateState.UpToDate
                        !res.isSuccessful -> UpdateState.Failed("Could not check for updates (code ${res.code}).")
                        else -> {
                            val r = read(res.body?.string().orEmpty())
                            if (r.versionCode > currentVersion) UpdateState.Available(r) else UpdateState.UpToDate.also { cleanup() }
                        }
                    }
                }
            } catch (e: Exception) {
                UpdateState.Failed("No internet. The app will check again later.")
            }
        }
    }

    /**
     * [known] can be an hour old, and the website keeps only the newest file: a version uploaded since
     * then would not match the old checksum and look damaged, also after "Try again". So the website is
     * asked again first. When it cannot say, [known] is used.
     */
    suspend fun download(known: Release) {
        _state.value = UpdateState.Downloading(known, 0f)
        val r = withContext(Dispatchers.IO) { newest() } ?: known
        if (r.versionCode <= currentVersion) {
            _state.value = UpdateState.UpToDate
            return
        }
        _state.value = withContext(Dispatchers.IO) {
            val out = File(dir, "${app}-${r.versionCode}.apk")
            try {
                if (!(out.exists() && UpdateCheck.sha256(out).equals(r.sha256, ignoreCase = true))) {
                    val tmp = File(dir, "download.part")
                    http.newCall(Request.Builder().url(r.url).build()).execute().use { res ->
                        if (!res.isSuccessful) return@withContext UpdateState.Failed("Download failed (code ${res.code}). Try again.", r)
                        val body = res.body ?: return@withContext UpdateState.Failed("Download failed. Try again.", r)
                        val total = body.contentLength().takeIf { it > 0 } ?: r.size
                        body.byteStream().use { input ->
                            tmp.outputStream().use { output ->
                                val buf = ByteArray(64 * 1024)
                                var done = 0L
                                var lastShown = 0f
                                while (true) {
                                    val n = input.read(buf)
                                    if (n < 0) break
                                    output.write(buf, 0, n)
                                    done += n
                                    val p = if (total > 0) (done.toFloat() / total).coerceAtMost(1f) else 0f
                                    if (p - lastShown >= 0.02f) { lastShown = p; _state.value = UpdateState.Downloading(r, p) }
                                }
                            }
                        }
                    }
                    if (r.sha256.isNotBlank() && !UpdateCheck.sha256(tmp).equals(r.sha256, ignoreCase = true)) {
                        tmp.delete()
                        return@withContext UpdateState.Failed("The downloaded file was damaged, so it was not installed. Try again.", r)
                    }
                    out.delete()
                    tmp.renameTo(out)
                }
                if (canInstall()) UpdateState.Ready(r, out) else UpdateState.NeedsPermission(r, out)
            } catch (e: Exception) {
                UpdateState.Failed("Download stopped — check the internet and try again.", r)
            }
        }
    }

    private fun newest(): Release? = runCatching {
        latest().use { res -> if (res.isSuccessful) read(res.body?.string().orEmpty()) else null }
    }.getOrNull()

    private fun latest() = http.newCall(Request.Builder().url(baseUrl.trimEnd('/') + "/api/v1/app/latest?app=$app").header("Accept", "application/json").build()).execute()

    /** Also remembers it for the next hour. */
    private fun read(body: String): Release = ApiClient.json.decodeFromString(Release.serializer(), body)
        .also { prefs.edit().putLong("checked", System.currentTimeMillis()).putString("release", body).apply() }

    fun canInstall(): Boolean = Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    /** Settings page where the person allows this app to install its own updates (Android 8+). */
    fun permissionIntent(): Intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Android's own install screen for the checked file. */
    fun installIntent(file: File): Intent {
        val uri = FileProvider.getUriForFile(context, authority, file)
        return Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** After permission was granted in Settings. */
    fun recheckPermission() {
        val s = _state.value
        if (s is UpdateState.NeedsPermission && canInstall()) _state.value = UpdateState.Ready(s.release, s.file)
    }

    fun dismiss() {
        val s = _state.value
        if (s is UpdateState.Available || s is UpdateState.Failed || s is UpdateState.UpToDate) _state.value = UpdateState.Idle
    }

    private fun cleanup() = dir.listFiles()?.forEach { it.delete() }
}

object UpdateCheck {
    fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
