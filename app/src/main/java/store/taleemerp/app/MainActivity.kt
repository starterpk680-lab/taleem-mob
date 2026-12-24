package store.taleemerp.app

import android.content.Intent
import android.os.Bundle
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import store.taleemerp.app.navigation.AppNavHost
import store.taleemerp.app.push.OpenRequest
import store.taleemerp.app.ui.motion.MessageWindow
import store.taleemerp.app.ui.motion.PageBehindSheets
import store.taleemerp.core.designsystem.MessageHost
import store.taleemerp.core.designsystem.TaleemTheme
import store.taleemerp.core.designsystem.ThemeMode

class MainActivity : ComponentActivity() {
    /** null while loading the saved sign-in (the splash stays up), then true/false. */
    private val signedIn = MutableStateFlow<Boolean?>(null)
    private val deepLinkSlug = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        splash.setKeepOnScreenCondition { signedIn.value == null }

        val container = (application as TaleemApp).container
        lifecycleScope.launch { signedIn.value = container.session.restore() }
        handleLink(intent)

        setContent {
            val theme by container.accounts.theme.collectAsStateWithLifecycle(ThemeMode.System)
            val ready by signedIn.collectAsStateWithLifecycle()
            val link by deepLinkSlug.collectAsStateWithLifecycle()
            TaleemTheme(theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    MessageHost(above = { text, capsule -> MessageWindow(text, capsule) }) {
                        PageBehindSheets {
                            ready?.let { start ->
                                AppNavHost(container = container, startSignedIn = start, deepLinkSlug = link, onDeepLinkHandled = { deepLinkSlug.value = null })
                            }
                        }
                    }
                }
            }
        }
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
