package store.taleemerp.app

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import store.taleemerp.app.look.TextSize
import store.taleemerp.app.look.TextSizeSheet
import store.taleemerp.app.look.TextSizes
import store.taleemerp.app.navigation.AppNavHost
import store.taleemerp.app.net.NetBar
import store.taleemerp.app.net.NetState
import store.taleemerp.app.push.OpenRequest
import store.taleemerp.app.ui.intro.Intro
import store.taleemerp.app.ui.intro.movesAllowed
import store.taleemerp.app.ui.motion.MessageWindow
import store.taleemerp.app.ui.motion.PageBehindSheets
import store.taleemerp.core.designsystem.MessageHost
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode

class MainActivity : ComponentActivity() {
    /** null while loading the saved sign-in (the splash stays up), then true/false. */
    private val signedIn = MutableStateFlow<Boolean?>(null)
    private val deepLinkSlug = MutableStateFlow<String?>(null)

    private val textSizes by lazy { TextSizes(this) }

    /** The app writes in its own size (see [TextSizes]); set here, it also holds for sheets and boxes, which have windows of their own. */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        applyOverrideConfiguration(Configuration().apply { fontScale = TextSizes(newBase).scale(newBase.resources.configuration) })
    }

    /** The phone was turned or folded open, or its display size was changed: Android starts again from the size at the start. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        textSizes.apply(this)
        super.onConfigurationChanged(newConfig)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        splash.setKeepOnScreenCondition { signedIn.value == null }

        val container = (application as TaleemApp).container
        lifecycleScope.launch { signedIn.value = container.session.restore() }
        handleLink(intent)
        // Once per start of the app; never in the way of a tapped notification or a screen Android brings back.
        val playsIntro = savedInstanceState == null && !container.opened && container.openRequests.value == null && movesAllowed(this)
        container.opened = true

        setContent {
            val theme by container.accounts.theme.collectAsStateWithLifecycle(ThemeMode.System)
            val ready by signedIn.collectAsStateWithLifecycle()
            val link by deepLinkSlug.collectAsStateWithLifecycle()
            TaleemTheme(theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MessageHost(above = { text, capsule -> MessageWindow(text, capsule) }) {
                        var intro by remember { mutableStateOf(playsIntro) }
                        val net by container.net.state.collectAsStateWithLifecycle()
                        PageBehindSheets {
                            NetBar(if (intro) NetState.Good else net, Modifier.fillMaxSize()) {
                                ready?.let { start ->
                                    AppNavHost(container = container, startSignedIn = start, deepLinkSlug = link, onDeepLinkHandled = { deepLinkSlug.value = null })
                                    if (!intro) AskTextSize()
                                }
                            }
                        }
                        if (intro && ready != null) Intro { intro = false }
                    }
                }
            }
        }
    }

    /** Once, where the phone itself is set to large letters. */
    @Composable
    private fun AskTextSize() {
        val phone = baseContext.resources.configuration
        var asking by remember { mutableStateOf(textSizes.mayAsk(phone)) }
        fun choose(size: TextSize) { asking = false; textSizes.choose(size, this) }
        TextSizeSheet(asking, TextSize.Fit, { textSizes.scale(phone, it) }, asking = true, onChoose = { choose(it) }, onClose = { choose(TextSize.Fit) })
    }

    override fun onStart() {
        super.onStart()
        (application as TaleemApp).container.apply { onScreen = true; net.watch(true) }
    }

    override fun onStop() {
        (application as TaleemApp).container.apply { onScreen = false; net.watch(false) }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        preferHighRefreshRate()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        (application as TaleemApp).container.smoothness.touched(ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun onDestroy() {
        (application as TaleemApp).container.smoothness.windowGone()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLink(intent)
    }

    /** taleemerp://school/<school-address> opens that school's sign-in page; a tapped notification opens its screen. */
    private fun handleLink(intent: Intent?) {
        OpenRequest.from(intent)?.let { (application as TaleemApp).container.openRequests.value = it }
        val data = intent?.data ?: return
        if (data.scheme == "taleemerp" && data.host == "school") {
            data.pathSegments.firstOrNull()?.takeIf { it.matches(Regex("[a-z0-9][a-z0-9-]{1,58}[a-z0-9]")) }?.let { deepLinkSlug.value = it }
        }
    }
}
