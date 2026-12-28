package store.taleemerp.app

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import store.taleemerp.app.push.OpenRequest
import store.taleemerp.app.push.PushManager
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import okhttp3.OkHttpClient
import store.taleemerp.core.data.AccountStore
import store.taleemerp.core.data.DeviceInfo
import store.taleemerp.core.data.PortalRepository
import store.taleemerp.core.data.SnapshotStore
import store.taleemerp.core.data.SessionRepository
import store.taleemerp.core.data.SubmissionDrafts
import store.taleemerp.core.data.SubmissionUploader
import store.taleemerp.core.network.ApiClient
import store.taleemerp.core.util.NetworkMonitor

/**
 * Application-wide objects, created once (simple manual wiring keeps start-up
 * fast — no reflection-based dependency injection).
 */
class TaleemApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.push.start()
        container.startOutbox()
        container.startNet()
        if (container.updater != null) container.scope.launch { store.taleemerp.app.update.UpdateWorker.schedule(this@TaleemApp) }
    }

    /** Images (school logos, student photos) share the API client, so the sign-in token is sent and the cache is reused. */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient(container.http)
        .diskCache { DiskCache.Builder().directory(cacheDir.resolve("images")).maxSizeBytes(30L * 1024 * 1024).build() }
        .respectCacheHeaders(false)
        .crossfade(true)
        .build()
}

class AppContainer(app: Application) {
    private val context: android.content.Context = app
    val scope = CoroutineScope(SupervisorJob())

    /** The opening picture was there already since the app was started. */
    var opened = false
    val accounts = AccountStore(app)
    val network = NetworkMonitor(app)

    private val device = DeviceInfo(
        name = listOf(Build.MANUFACTURER.replaceFirstChar { it.uppercase() }, Build.MODEL).distinct().joinToString(" ").take(100),
        model = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".take(100),
        osVersion = "Android ${Build.VERSION.RELEASE}",
        appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
    )

    private val _signedOut = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Fires when the server says the saved sign-in is no longer valid (password changed elsewhere, phone signed out on the website). */
    val signedOut: SharedFlow<Unit> = _signedOut.asSharedFlow()

    private lateinit var sessionRef: SessionRepository

    /** The website's address; follows the site if it moves to a new domain (see ServerAddress). */
    val server = store.taleemerp.core.network.ServerAddress.get(app, BuildConfig.API_BASE_URL).also { Site.address = it }

    /** Can the internet really be reached? For the bar at the top. */
    val net = store.taleemerp.app.net.NetHealth(scope, probe = store.taleemerp.app.net.NetHealth.asks { server.current })

    /** The app is on the screen: what is new is said there, not as a notification. */
    @Volatile var onScreen = false

    val http: OkHttpClient = ApiClient.okHttp(
        cacheDir = app.cacheDir,
        userAgent = "TaleemERP-Android/${BuildConfig.VERSION_NAME} (${device.model}; ${device.osVersion})",
        token = { if (::sessionRef.isInitialized) sessionRef.currentToken else null },
        branchId = { if (::sessionRef.isInitialized) sessionRef.currentBranch else null },
        onUnauthorized = { _signedOut.tryEmit(Unit) },
        extra = listOf(server.interceptor(), net.interceptor()),
    )

    val api = ApiClient.api(BuildConfig.API_BASE_URL, http)

    /** Saved copy of each screen (instant start, works offline). */
    val snapshots = SnapshotStore(app.filesDir.resolve("snapshots"))

    /** Homework hand-ins not sent yet (kept until they reach the school). */
    val drafts = SubmissionDrafts(app.filesDir.resolve("handins"))

    /** Saves made without signal, sent later by [store.taleemerp.app.outbox.OutboxWorker] (even with the app closed). */
    val outbox = store.taleemerp.core.data.Outbox(app.filesDir.resolve("outbox"))

    val saver = store.taleemerp.core.data.OfflineSaver(
        outbox,
        current = { accounts.active()?.let { it.key to it.branchId } },
        schedule = { store.taleemerp.app.outbox.OutboxWorker.schedule(app) },
    )

    val session: SessionRepository = SessionRepository(api, accounts, device, snapshots, drafts, outbox).also { sessionRef = it }

    val portal = PortalRepository(ApiClient.raw(BuildConfig.API_BASE_URL, http), snapshots) { accounts.active()?.key }

    val attachments = AttachmentOpener(app, http)

    /** Uploads get longer timeouts than normal screens (photos on 2G). */
    val uploader = SubmissionUploader(
        http.newBuilder().writeTimeout(120, java.util.concurrent.TimeUnit.SECONDS).callTimeout(300, java.util.concurrent.TimeUnit.SECONDS).build(),
        BuildConfig.API_BASE_URL,
    )

    val handInFiles = HandInFiles(app, drafts)

    /** Teacher screens: same saved-copy reading as parents, saving with safe retries. */
    val teacher = store.taleemerp.core.data.TeacherRepository(
        portal,
        store.taleemerp.core.data.ApiWriter(http.newBuilder().writeTimeout(90, java.util.concurrent.TimeUnit.SECONDS).callTimeout(180, java.util.concurrent.TimeUnit.SECONDS).build(), BuildConfig.API_BASE_URL),
    )
    val teacherFiles = TeacherFiles(app)

    /** Owner / admin screens. */
    val admin = store.taleemerp.core.data.AdminRepository(portal, store.taleemerp.core.data.ApiWriter(http, BuildConfig.API_BASE_URL))

    /** Marks, period attendance, leave, calendar, library, owner views. */
    val school = store.taleemerp.core.data.SchoolRepository(portal, store.taleemerp.core.data.ApiWriter(http, BuildConfig.API_BASE_URL))

    /** Parent ↔ teacher chat (live; no saved copy). */
    /** Small things sent before anyone is signed in ("Forgot?"). */
    val writer = store.taleemerp.core.data.ApiWriter(http, BuildConfig.API_BASE_URL)
    val chat = store.taleemerp.core.data.ChatRepository(store.taleemerp.core.data.ApiWriter(http, BuildConfig.API_BASE_URL))

    /** Updates itself from the TaleemERP website (not on Play Store). */
    // Test builds (".debug") are a separate app and never update themselves to the release.
    /** The check behind the version number in the profile. */
    val smoothness = store.taleemerp.app.smooth.SmoothnessMeter()

    val updater: store.taleemerp.core.update.AppUpdater? =
        if (BuildConfig.DEBUG) null else store.taleemerp.core.update.AppUpdater(app, BuildConfig.API_BASE_URL, "main", BuildConfig.VERSION_CODE, "${app.packageName}.files", address = server)

    /** Instant notifications (Firebase). */
    val push = PushManager(app, session, scope)

    /** A notification was tapped: which school, screen and child to open. */
    val openRequests = MutableStateFlow<OpenRequest?>(null)

    /** Long timeouts: photos may be going out on 2G. */
    val outboxSender = store.taleemerp.core.data.OutboxSender(
        outbox,
        http.newBuilder().writeTimeout(120, java.util.concurrent.TimeUnit.SECONDS).callTimeout(300, java.util.concurrent.TimeUnit.SECONDS).build(),
        BuildConfig.API_BASE_URL,
        tokenFor = { key -> accounts.all().firstOrNull { it.key == key }?.let { accounts.tokenOf(it) } },
    )

    fun startNet() { scope.launch { network.online.collect { net.phone(it) } } }

    /** Goes on when the screen that asked for it is gone; ready while the app is in the background: a notification. */
    fun downloadUpdate(r: store.taleemerp.core.update.Release) {
        val u = updater ?: return
        scope.launch {
            u.download(r)
            if (!onScreen && u.state.value is store.taleemerp.core.update.UpdateState.Ready) store.taleemerp.app.push.Notifier.update(context, "The update is ready", "Tap to install it.")
        }
    }

    /** Loads what is waiting and, if anything is, asks Android to send it when there is a connection. */
    fun startOutbox() {
        scope.launch {
            outbox.load()
            if (outbox.items.value.any { !it.refused }) saver.kick()
        }
    }

    /** Saved items just reached the school (open screens refresh). */
    val outboxSent = MutableSharedFlow<Int>(extraBufferCapacity = 4)

    /** A push arrived while the app was open (screens refresh quietly). */
    val pushArrived = MutableSharedFlow<String>(extraBufferCapacity = 4)
}

/** The website address for links (register page, website pages); follows a domain move. */
object Site {
    @Volatile
    var address: store.taleemerp.core.network.ServerAddress? = null

    val base: String get() = (address?.current ?: BuildConfig.API_BASE_URL).trimEnd('/')
}
