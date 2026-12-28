package store.taleemerp.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.cos
import kotlinx.coroutines.currentCoroutineContext

private const val W = 136f
private const val H = 150f

private val Glow = Brush.radialGradient(0f to Color(0xBFFFD98A), 1f to Color(0x00FFB43C), center = Offset(82f, 62f), radius = 68f)
private val Shade = Brush.verticalGradient(listOf(Color(0xFFFFE7AE), Color(0xFFFFB547)), startY = 32f, endY = 76f)

private val LampAt = Offset(82f, 62f)

/**
 * The light of the lamp: it is switched on, breathes softly a few times and then stays on. It has an
 * end, so a home left open costs no battery. With animations turned off it is simply on. [lit]: it
 * was switched on before.
 */
@Stable
class LampLight(lit: Boolean = false) {
    /** Milliseconds since it was switched on. */
    private var at by mutableFloatStateOf(if (lit) ON else 0f)

    /** 1 = fully on. Read it while drawing. */
    val strength: Float get() = strengthAt(at)

    suspend fun play() {
        val slower = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
        if (slower <= 0f) { at = LENGTH; return }
        val from = at.coerceAtMost(ON)
        at = from
        val start = withFrameNanos { it }
        while (at < LENGTH) withFrameNanos { at = (from + (it - start) / 1_000_000f / slower).coerceAtMost(LENGTH) }
    }

    companion object {
        internal const val ON = 800f
        internal const val BREATH = 2_800f
        internal const val LENGTH = ON + 4 * BREATH

        internal fun strengthAt(ms: Float): Float =
            if (ms < ON) 0.2f + 0.8f * Motion.Ease.transform((ms / ON).coerceIn(0f, 1f))
            else 1f - 0.4f * (1f - cos(2 * PI.toFloat() * (ms.coerceAtMost(LENGTH) - ON) / BREATH)) / 2f
    }
}

/** The lamp on two books, for the owner's home. A picture only: it says nothing to a screen reader. Without a [light] it stands still. */
@Composable
fun Lamp(height: Dp, modifier: Modifier = Modifier, light: LampLight? = null) {
    val paths = remember {
        fun path(d: String): Path = PathParser().parsePathString(d).toPath()
        listOf(path("M64 32h36l16 44H48z"), path("M88 32h12l16 44H94z"), path("M66 118c0-10 32-10 32 0l3 8H63z"))
    }
    // A layer of its own: while the light breathes, only the lamp is drawn again.
    Canvas(modifier.size(width = height * (W / H), height = height).graphicsLayer { }) {
        val s = size.height / H
        val on = light?.strength ?: 1f
        scale(s, s, Offset.Zero) {
            scale(0.8f + 0.2f * on, LampAt) { drawCircle(Glow, 68f, LampAt, alpha = on) }
            drawPath(paths[0], Color(0xFFA9793A))
            drawPath(paths[0], Shade, alpha = on)
            drawPath(paths[1], Color(0xFFE88F1E), alpha = 0.28f)
            drawRect(Color(0xFFD9A24A), Offset(80f, 76f), Size(4f, 34f))
            drawPath(paths[2], Color(0xFFC5852B))
            drawRoundRect(Color(0xFF2FA37C), Offset(34f, 126f), Size(92f, 10f), CornerRadius(3f))
            drawRoundRect(Color(0xFFF3EBDA), Offset(40f, 136f), Size(80f, 14f), CornerRadius(3f))
        }
    }
}
