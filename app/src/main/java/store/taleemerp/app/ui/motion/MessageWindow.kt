package store.taleemerp.app.ui.motion

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCompositionContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.lifecycle.findViewTreeViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.findViewTreeSavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * A strip at the top of the phone above sheets and boxes, for the message capsule: those are windows
 * of their own and lie over the app. It takes no touches and no focus, so an open keyboard stays open.
 * A screen reader does not look into such a strip, so it is told the [text].
 */
@Composable
fun MessageWindow(text: String, content: @Composable () -> Unit) {
    val view = LocalView.current
    val parent = rememberCompositionContext()
    val now by rememberUpdatedState(content)
    var refused by remember { mutableStateOf(false) }
    DisposableEffect(view) {
        val manager = view.context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val strip = ComposeView(view.context).apply {
            id = android.R.id.message
            setViewTreeLifecycleOwner(view.findViewTreeLifecycleOwner())
            setViewTreeViewModelStoreOwner(view.findViewTreeViewModelStoreOwner())
            setViewTreeSavedStateRegistryOwner(view.findViewTreeSavedStateRegistryOwner())
            setParentCompositionContext(parent)
            setContent { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) { now() } }
        }
        // Refused while the app is just closing: then it is drawn in the app itself.
        val there = runCatching { manager.addView(strip, place()) }.isSuccess
        refused = !there
        @Suppress("DEPRECATION") // The way that is offered instead is for changes in a window that can be reached.
        if (there) view.announceForAccessibility(text)
        onDispose {
            strip.disposeComposition()
            if (there) runCatching { manager.removeViewImmediate(strip) }
        }
    }
    if (refused) content()
}

private fun place() = LayoutParams(
    LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, LayoutParams.TYPE_APPLICATION,
    LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT,
).apply {
    gravity = Gravity.TOP
    title = "Message"
    if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    if (Build.VERSION.SDK_INT >= 30) fitInsetsTypes = 0
}
