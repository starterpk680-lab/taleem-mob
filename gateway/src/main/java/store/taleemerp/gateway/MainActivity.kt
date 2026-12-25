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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.network.ServerAddress
import store.taleemerp.core.update.AppUpdater
import store.taleemerp.core.update.UpdateCard
import store.taleemerp.core.update.UpdateState

class MainActivity : ComponentActivity() {
    /** A code that arrived from a scanned link (phone camera → "Open with TaleemERP SMS"). */
    private val linkCode = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        linkCode.value = codeFromIntent(intent)
        val store = GatewayStore(this)
        val phone = PhoneInfo(this)
        val server = ServerAddress.get(this, BuildConfig.API_BASE_URL)
        val api = GatewayApi(BuildConfig.API_BASE_URL, address = server)
        // Updates itself from the TaleemERP website (not on Play Store): same key, installs over the old version.
        val updater = AppUpdater(applicationContext, BuildConfig.API_BASE_URL, "sms", BuildConfig.VERSION_CODE, "$packageName.files", address = server)
        setContent {
            TaleemTheme {
                val scope = rememberCoroutineScope()
                val upd by updater.state.collectAsStateWithLifecycle()
                LaunchedEffect(Unit) { if (!BuildConfig.DEBUG) updater.check() }
                val updateCard: @androidx.compose.runtime.Composable () -> Unit = {
                    UpdateCard(
                        upd,
                        onDownload = { r -> scope.launch { updater.download(r) } },
                        onInstall = { (upd as? UpdateState.Ready)?.let { runCatching { startActivity(updater.installIntent(it.file)) } } },
                        onAllow = { runCatching { startActivity(updater.permissionIntent()) } },
                        onDismiss = updater::dismiss,
                    )
                }
                var pairing by remember { mutableStateOf(store.known()) }
                var refresh by remember { mutableIntStateOf(0) }
                val live by GatewayService.status.collectAsStateWithLifecycle()
                var perms by remember { mutableStateOf(permissions()) }
                var smsDenied by rememberSaveable { mutableStateOf(false) }
                LifecycleResumeEffect(Unit) {
                    updater.recheckPermission()
                    refresh++ // back from Settings: check permissions and battery again
                    onPauseOrDispose {}
                }
                LaunchedEffect(refresh) { perms = permissions() }
                val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                    perms = permissions()
                    if (!perms.sms) smsDenied = true
                    refresh++
                }

                // The service clears the pairing when the website removes this phone.
                LaunchedEffect(live.running, live.problem) { pairing = store.known() }

                val p = pairing
                if (p == null) {
                    var form by remember { mutableStateOf(PairForm()) }
                    val connect: (String) -> Unit = connect@{ code ->
                        if (form.busy) return@connect
                        form = form.copy(code = code, busy = true, error = null)
                        scope.launch {
                            try {
                                val r = api.pair(PairRequest(code, phone.device(), phone.simInfo()))
                                val saved = GatewayStore.Pairing(r.token, r.school.slug, r.school.name, r.phone.name)
                                if (!store.save(saved)) {
                                    runCatching { api.unpair(r.token) }
                                    form = form.copy(busy = false, error = "This phone cannot keep the school's key safely. Please use another phone.")
                                    return@launch
                                }
                                store.lastSchool = r.school.slug
                                pairing = saved
                                GatewayService.start(this@MainActivity)
                                // Connected: now ask for SMS (and SIM / notifications) in one go.
                                if (!permissions().sms) ask.launch(needed())
                            } catch (e: Exception) {
                                form = form.copy(busy = false, error = e.message ?: "Could not connect. Try again.")
                            }
                        }
                    }
                    // Opened from a scanned link: connect straight away.
                    val fromLink by linkCode.collectAsStateWithLifecycle()
                    LaunchedEffect(fromLink) { fromLink?.let { linkCode.value = null; connect(it) } }

                    PairScreen(
                        form = form,
                        device = phone.device(),
                        sims = remember(refresh, perms) { phone.sims() },
                        onScan = {
                            form = form.copy(error = null)
                            scan(
                                onCode = { raw ->
                                    val code = GatewayText.codeFrom(raw)
                                    if (code == null) form = form.copy(error = "This QR code is not from TaleemERP. On the website open SMS settings → Connect a phone and scan the code shown there.")
                                    else connect(code)
                                },
                                onUnavailable = { form = form.copy(typing = true, error = "The scanner is not available on this phone. Type the 8-digit code instead.") },
                            )
                        },
                        onType = { form = form.copy(typing = true, error = null) },
                        onCode = { form = form.copy(code = it.filter(Char::isDigit).take(8), error = null) },
                        onConnect = {
                            val code = GatewayText.codeFrom(form.code)
                            if (code == null) form = form.copy(error = "Type all 8 digits of the code shown on the website.") else connect(code)
                        },
                        update = updateCard,
                    )
                } else {
                    var confirmDisconnect by remember { mutableStateOf(false) }
                    var startBlocked by rememberSaveable { mutableStateOf(false) }
                    StatusScreen(
                        pairing = p,
                        live = live,
                        sims = remember(refresh, perms) { phone.sims() },
                        perms = perms,
                        smsHelpOpen = smsDenied || startBlocked,
                        startBlocked = startBlocked && !perms.sms,
                        batteryFree = remember(refresh) { batteryFree() },
                        stopped = store.stopped && !live.running,
                        onStart = {
                            if (perms.sms) {
                                startBlocked = false
                                GatewayService.start(this@MainActivity)
                            } else {
                                startBlocked = true
                            }
                        },
                        onStop = { GatewayService.stop(this@MainActivity); refresh++ },
                        onAllow = { ask.launch(needed()) },
                        onAppInfo = { openAppInfo() },
                        onBattery = { askBattery() },
                        confirmDisconnect = confirmDisconnect,
                        onDisconnect = { confirmDisconnect = true },
                        onCancelDisconnect = { confirmDisconnect = false },
                        onConfirmDisconnect = {
                            confirmDisconnect = false
                            GatewayService.stop(this@MainActivity)
                            scope.launch {
                                (store.pairing()?.token ?: p.token).takeIf { it.isNotBlank() }?.let { t -> runCatching { api.unpair(t) } }
                                store.clear()
                                GatewayNotes.keyReadable(this@MainActivity) // solved
                                store.lastSchool = p.school
                                pairing = null
                            }
                        },
                        update = updateCard,
                        saver = remember(refresh, live) { store.saver },
                        alwaysOn = remember(refresh) { store.alwaysOn },
                        saverBlocked = remember(refresh, live) {
                            when {
                                !GatewayPush.inBuild -> "This copy of the app cannot receive wake-ups, so it stays on. Install the app from the website's download page."
                                store.pushToken.isNullOrBlank() -> "Getting ready for wake-ups (needs Google Play services and internet). Until then it stays on."
                                !store.serverCanWake -> "The website cannot wake phones yet (phone notifications are not set up there), so it stays on."
                                else -> null
                            }
                        },
                        autostartDone = remember(refresh) { store.autostartDone },
                        lockedDone = remember(refresh) { store.lockedDone },
                        onAutostart = { MakerSettings.open(this@MainActivity) },
                        onMarkAutostart = { store.autostartDone = it; refresh++ },
                        onMarkLocked = { store.lockedDone = it; refresh++ },
                        trouble = remember(refresh, live) {
                            when {
                                store.pairing() == null -> GatewayText.keyProblem(store.unreadableMs)
                                store.hold != null -> store.hold
                                else -> null
                            }
                        },
                        lastWake = GatewayText.lastWake(store.lastWakeAt, store.lastWakeResult),
                        backgroundData = remember(refresh, live) { NetworkWait.backgroundDataAllowed(this@MainActivity) },
                        onBackgroundData = { openBackgroundData() },
                        schoolPaused = remember(refresh, live) { store.holdCode == "school_paused" },
                        startRefused = remember(refresh, live) { store.startRefusedAt > 0L && !live.running },
                        wakeOk = remember(refresh, live) { store.wakeOk },
                        wakeOkAt = remember(refresh, live) { store.wakeOkAt },
                        lastContact = remember(refresh, live) { store.lastContactAt.takeIf { it > 0L }?.let { GatewayText.time(it) } },
                        charging = remember(refresh, live) { phone.battery().second == true },
                        modeAsked = remember(refresh) { store.modeAsked },
                        onModeAsked = { store.modeAsked = true; refresh++ },
                        screenLock = remember(refresh) { phone.screenLock() },
                        unlockNoted = remember(refresh) { store.unlockNoted },
                        onMarkUnlock = { store.unlockNoted = it; refresh++ },
                        forceStopped = remember(refresh) { ForceStop.at(this@MainActivity, store.forceStopSeen)?.let { GatewayText.time(it) } },
                        onForceStopSettings = { MakerSettings.open(this@MainActivity) },
                        onForceStopSeen = { store.forceStopSeen = System.currentTimeMillis(); refresh++ },
                        events = remember(refresh, live) { store.log.all() },
                        onShareLog = { shareLog(store.log.share(phone.device())) },
                        onAlwaysOn = { on ->
                            store.alwaysOn = on
                            store.modeAsked = true
                            refresh++
                            // Tell the website the new mode; always on starts the service (battery saver lets it stop by itself).
                            if (!store.stopped && perms.sms) GatewayService.start(this@MainActivity)
                        },
                    )
                }
            }
        }
        // Paired and not stopped on purpose: make sure it is running (it waits safely if SMS is not allowed yet).
        if (store.paired && !store.stopped) GatewayService.start(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        codeFromIntent(intent)?.let { linkCode.value = it }
    }

    private fun codeFromIntent(i: Intent?): String? = i?.data?.takeIf { it.path == "/sms-pair" }?.toString()?.let(GatewayText::codeFrom)

    /** Google's scanner: no camera permission, the scanning screen is supplied by Play services. */
    private fun scan(onCode: (String) -> Unit, onUnavailable: () -> Unit) {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        try {
            GmsBarcodeScanning.getClient(this, options).startScan()
                .addOnSuccessListener { b -> b.rawValue?.let(onCode) }
                .addOnFailureListener { onUnavailable() }
        } catch (_: Exception) {
            onUnavailable()
        }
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

    private fun shareLog(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, "TaleemERP SMS log").putExtra(Intent.EXTRA_TEXT, text)
        runCatching { startActivity(Intent.createChooser(send, "Share log")) }
    }

    private fun openAppInfo() {
        runCatching { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))) }
    }

    /** Data Saver exception ("Unrestricted data") for this app; App info if that screen is missing. */
    private fun openBackgroundData() {
        val pkg = Uri.parse("package:$packageName")
        val tries = buildList {
            if (Build.VERSION.SDK_INT >= 24) add(Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS, pkg))
            add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg))
        }
        tries.firstOrNull { runCatching { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
    }

    private fun batteryFree(): Boolean = Build.VERSION.SDK_INT < 23 || getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(packageName) == true

    @SuppressLint("BatteryLife")
    private fun askBattery() {
        if (Build.VERSION.SDK_INT < 23) return
        runCatching { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))) }
            .onFailure { runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
    }
}

data class Perms(val sms: Boolean, val phone: Boolean, val notifications: Boolean)

data class PairForm(val code: String = "", val typing: Boolean = false, val busy: Boolean = false, val error: String? = null)
