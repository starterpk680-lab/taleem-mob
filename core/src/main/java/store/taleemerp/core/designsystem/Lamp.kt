package store.taleemerp.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp

private const val W = 136f
private const val H = 150f

private val Glow = Brush.radialGradient(0f to Color(0xBFFFD98A), 1f to Color(0x00FFB43C), center = Offset(82f, 62f), radius = 68f)
private val Shade = Brush.verticalGradient(listOf(Color(0xFFFFE7AE), Color(0xFFFFB547)), startY = 32f, endY = 76f)

/** The lamp on two books, for the owner's home. A picture only: it stands still and says nothing to a screen reader. */
@Composable
fun Lamp(height: Dp, modifier: Modifier = Modifier) {
    val paths = remember {
        fun path(d: String): Path = PathParser().parsePathString(d).toPath()
        listOf(path("M64 32h36l16 44H48z"), path("M88 32h12l16 44H94z"), path("M66 118c0-10 32-10 32 0l3 8H63z"))
    }
    Canvas(modifier.size(width = height * (W / H), height = height)) {
        val s = size.height / H
        scale(s, s, Offset.Zero) {
            drawCircle(Glow, 68f, Offset(82f, 62f))
            drawPath(paths[0], Shade)
            drawPath(paths[1], Color(0xFFE88F1E), alpha = 0.28f)
            drawRect(Color(0xFFD9A24A), Offset(80f, 76f), Size(4f, 34f))
            drawPath(paths[2], Color(0xFFC5852B))
            drawRoundRect(Color(0xFF2FA37C), Offset(34f, 126f), Size(92f, 10f), CornerRadius(3f))
            drawRoundRect(Color(0xFFF3EBDA), Offset(40f, 136f), Size(80f, 14f), CornerRadius(3f))
        }
    }
}
