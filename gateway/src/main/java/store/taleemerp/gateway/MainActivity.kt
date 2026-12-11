package store.taleemerp.gateway

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import store.taleemerp.core.designsystem.TaleemTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = GatewayStore(this)
        val phone = PhoneInfo(this)
        val api = GatewayApi(BuildConfig.API_BASE_URL)
        setContent {
            TaleemTheme {
                val scope = rememberCoroutineScope()
                var pairing by remember { mutableStateOf(store.pairing()) }
                var refresh by remember { mutableIntStateOf(0) }
                val live by GatewayService.status.collectAsStateWithLifecycle()
                var perms by remember { mutableStateOf(permissions()) }
                androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
                    refresh++
                    onPauseOrDispose {}
                }
                val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms = permissions(); refresh++ }

                // The service clears the pairing when the website removes this phone.
                LaunchedEffect(live.running, live.problem) { pairing = store.pairing() }

                val p = pairing
                if (p == null) {
                    var form by remember { mutableStateOf(PairForm(school = store.lastSchool)) }
                    val sims = remember(refresh, perms) { phone.sims() }
                    PairScreen(
                        form = form,
                        device = phone.device(),
                        sims = sims,
                        perms = perms,
                        onSchool = { form = form.copy(school = it, error = null) },
                        onCode = { form = form.copy(code = it.filter(Char::isDigit).take(6), error = null) },
                        onAllow = { ask.launch(needed()) },
                        onConnect = {
                            val slug = GatewayText.schoolSlug(form.school)
                            form = when {
                                slug.length < 3 -> form.copy(error = "Type the school address shown on the website.")
                                form.code.length != 6 -> form.copy(error = "Type the 6-digit code shown on the website.")
                                !perms.sms -> form.copy(error = "Allow SMS first, so this phone can send the school's messages.")
                                else -> form.copy(busy = true, error = null)
                            }
                            if (form.busy) scope.launch {
                                try {
                                    val r = api.pair(PairRequest(slug, form.code, phone.device(), phone.simInfo()))
                                    val saved = GatewayStore.Pairing(r.token, r.school.slug, r.school.name, r.phone.name)
                                    if (!store.save(saved)) {
                                        form = form.copy(busy = false, error = "This phone cannot store the key safely. Use another phone.")
                                        runCatching { api.unpair(r.token) }
                                        return@launch
                                    }
                                    store.lastSchool = r.school.slug
                                    pairing = saved
                                    GatewayService.start(this@MainActivity)
                                } catch (e: Exception) {
                                    form = form.copy(busy = false, error = e.message ?: "Could not connect. Try again.")
                                }
                            }
                        },
                    )
                } else {
                    var confirmDisconnect by remember { mutableStateOf(false) }
                    StatusScreen(
                        pairing = p,
                        live = live,
                        sims = remember(refresh, perms) { phone.sims() },
                        perms = perms,
                        batteryFree = remember(refresh) { batteryFree() },
                        stopped = store.stopped && !live.running,
                        onStart = { if (perms.sms) GatewayService.start(this@MainActivity) else ask.launch(needed()) },
                        onStop = { GatewayService.stop(this@MainActivity); refresh++ },
                        onAllow = { ask.launch(needed()) },
                        onBattery = { askBattery() },
                        confirmDisconnect = confirmDisconnect,
                        onDisconnect = { confirmDisconnect = true },
                        onCancelDisconnect = { confirmDisconnect = false },
                        onConfirmDisconnect = {
                            confirmDisconnect = false
                            GatewayService.stop(this@MainActivity)
                            scope.launch {
                                runCatching { api.unpair(p.token) }
                                store.clear()
                                store.lastSchool = p.school
                                pairing = null
                            }
                        },
                    )
                }
                // Coming back to the app after Settings: re-check what is allowed.
                LaunchedEffect(refresh) { perms = permissions() }
            }
        }
        // Paired and not stopped on purpose: make sure sending is running.
        if (store.pairing() != null && !store.stopped && permissions().sms) GatewayService.start(this)
    }

    private fun granted(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    private fun permissions() = Perms(
        sms = granted(Manifest.permission.SEND_SMS),
        phone = granted(Manifest.permission.READ_PHONE_STATE),
        notifications = Build.VERSION.SDK_INT < 33 || granted(Manifest.permission.POST_NOTIFICATIONS),
    )

    private fun needed(): Array<String> = buildList {
        add(Manifest.permission.SEND_SMS)
        add(Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()

    private fun batteryFree(): Boolean = Build.VERSION.SDK_INT < 23 || getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName) == true

    @SuppressLint("BatteryLife")
    private fun askBattery() {
        if (Build.VERSION.SDK_INT < 23) return
        runCatching { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))) }
            .onFailure { runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
    }
}

data class Perms(val sms: Boolean, val phone: Boolean, val notifications: Boolean)

data class PairForm(val school: String = "", val code: String = "", val busy: Boolean = false, val error: String? = null)
