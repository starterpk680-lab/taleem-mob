package store.taleemerp.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Name of the filled part inside each icon. */
private const val FILL = "fill"

private fun icon(name: String, line: String, fill: String? = null, mirror: Boolean = false): Lazy<ImageVector> = lazy(LazyThreadSafetyMode.PUBLICATION) {
    val ink = SolidColor(Color.Black)
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror).apply {
        if (fill != null) addPath(addPathNodes(fill), name = FILL, fill = ink, fillAlpha = 0.2f)
        addPath(addPathNodes(line), stroke = ink, strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
    }.build()
}

/**
 * The app's own icons: 1.8 dp rounded lines with one filled part.
 *
 * With `Icon(TkIcons.Home, …)` the whole icon takes one colour and the filled part shows at 20%
 * (tab bar, buttons, back). In an [IconTile] the filled part gets a colour with a meaning.
 */
object TkIcons {
    // From the approved prototype.
    val Home: ImageVector by icon("Home", "M4 11l8 -7 8 7v9h-5v-6H9v6H4z", "M4 11l8 -7 8 7v9H4z")
    val Students: ImageVector by icon("Students", "M2 9l10 -5 10 5 -10 5zM6 11.5v5c3 2.5 9 2.5 12 0v-5M22 9v6", "M2 9l10 -5 10 5 -10 5z")
    val Cash: ImageVector by icon("Cash", "M6 6h12a3 3 0 0 1 3 3v7a3 3 0 0 1 -3 3h-12a3 3 0 0 1 -3 -3v-7a3 3 0 0 1 3 -3zM9.5 12.5a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0z", "M6 6h12a3 3 0 0 1 3 3v7a3 3 0 0 1 -3 3h-12a3 3 0 0 1 -3 -3v-7a3 3 0 0 1 3 -3z")
    val Wallet: ImageVector by icon("Wallet", "M18 8V5H6a2 2 0 0 0 0 4h14v10H6a2 2 0 0 1 -2 -2V7M16 14h0.01", "M4 8h16v11H4z")
    val Chat: ImageVector by icon("Chat", "M6 5h12a2 2 0 0 1 2 2v7a2 2 0 0 1 -2 2h-8l-4 4v-4a2 2 0 0 1 -2 -2V7a2 2 0 0 1 2 -2zM9 10.5h6", "M4 5h16v11H10l-4 4v-4H4z")
    val Attendance: ImageVector by icon("Attendance", "M8 4h8a3 3 0 0 1 3 3v11a3 3 0 0 1 -3 3h-8a3 3 0 0 1 -3 -3v-11a3 3 0 0 1 3 -3zM9 13l2 2 4 -4M9.5 4h5", "M8 4h8a3 3 0 0 1 3 3v11a3 3 0 0 1 -3 3h-8a3 3 0 0 1 -3 -3v-11a3 3 0 0 1 3 -3z")
    val Grid: ImageVector by icon("Grid", "M6 4h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2zM16 4h2a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-2a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2zM6 14h3a2 2 0 0 1 2 2v2a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-2a2 2 0 0 1 2 -2zM16 14h2a2 2 0 0 1 2 2v2a2 2 0 0 1 -2 2h-2a2 2 0 0 1 -2 -2v-2a2 2 0 0 1 2 -2z", "M6 4h3a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-3a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2z")
    val Bell: ImageVector by icon("Bell", "M6 9a6 6 0 0 1 12 0c0 6 2 7 2 7H4s2 -1 2 -7M10 20h4", "M6 9a6 6 0 0 1 12 0c0 6 2 7 2 7H4s2 -1 2 -7")
    val Back: ImageVector by icon("Back", "M15 5l-7 7 7 7", mirror = true)
    val Forward: ImageVector by icon("Forward", "M9 6l6 6 -6 6", mirror = true)
    val Search: ImageVector by icon("Search", "M4.5 11a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0zM20 20l-4 -4")
    val Plus: ImageVector by icon("Plus", "M12 5v14M5 12h14")
    val Eye: ImageVector by icon("Eye", "M2 12s4 -7 10 -7 10 7 10 7 -4 7 -10 7S2 12 2 12zM9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0z")
    val AddPerson: ImageVector by icon("AddPerson", "M6 8a4 4 0 1 0 8 0a4 4 0 1 0 -8 0zM3 20c0 -4 3 -6 7 -6s7 2 7 6M19 6v6M16 9h6", "M6 8a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z")
    val Person: ImageVector by icon("Person", "M8 8a4 4 0 1 0 8 0a4 4 0 1 0 -8 0zM4 20c0 -4 3 -6 8 -6s8 2 8 6", "M8 8a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z")
    val People: ImageVector by icon("People", "M5 8a4 4 0 1 0 8 0a4 4 0 1 0 -8 0zM2 20c0 -4 3 -6 7 -6s7 2 7 6M16 4.5a4 4 0 0 1 0 7M18 14.5c3 0.5 4 2.5 4 5.5", "M5 8a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z")
    val Calendar: ImageVector by icon("Calendar", "M7 5h10a3 3 0 0 1 3 3v9a3 3 0 0 1 -3 3h-10a3 3 0 0 1 -3 -3v-9a3 3 0 0 1 3 -3zM4 10h16M8 3v4M16 3v4", "M4 10h16v10H4z")
    val Document: ImageVector by icon("Document", "M6 3h8l4 4v14H6zM9 12h6M9 16h6", "M6 3h8l4 4v14H6z")
    val Pen: ImageVector by icon("Pen", "M4 20l1 -4L16 5l3 3L8 19zM14 7l3 3", "M4 20l1 -4L16 5l3 3L8 19z")
    val Megaphone: ImageVector by icon("Megaphone", "M4 10v4h4l8 5V5L8 10zM19 9.5c1.5 1.5 1.5 3.5 0 5M8 14v5h3", "M4 10v4h4l8 5V5L8 10z")
    val Bars: ImageVector by icon("Bars", "M4 20h16M6 20v-7M12 20V5M18 20v-10", "M10 5h4v15h-4z")
    val Star: ImageVector by icon("Star", "M12 3l2.7 5.7 6.3 0.9 -4.5 4.4 1 6.2L12 17.3 6.5 20.2l1 -6.2L3 9.6l6.3 -0.9z", "M12 3l2.7 5.7 6.3 0.9 -4.5 4.4 1 6.2L12 17.3 6.5 20.2l1 -6.2L3 9.6l6.3 -0.9z")
    val Book: ImageVector by icon("Book", "M12 6c-2 -2 -5 -2 -9 -2v14c4 0 7 0 9 2 2 -2 5 -2 9 -2V4c-4 0 -7 0 -9 2zM12 6v14", "M12 6C10 4 7 4 3 4v14c4 0 7 0 9 2z")
    val Building: ImageVector by icon("Building", "M3 9l9 -5 9 5zM5 9v9M10 9v9M14 9v9M19 9v9M3 20h18", "M3 9l9 -5 9 5z")
    val Phone: ImageVector by icon("Phone", "M6 3h4l1.5 5L9 10c1 2.5 2.5 4 5 5l2 -2.5 5 1.5v4c0 2 -2 3 -4 3C10 20 4 14 3 7c0 -2 1 -4 3 -4z", "M6 3h4l1.5 5L9 10c1 2.5 2.5 4 5 5l2 -2.5 5 1.5v4c0 2 -2 3 -4 3C10 20 4 14 3 7c0 -2 1 -4 3 -4z")
    val Send: ImageVector by icon("Send", "M21 3L3 10l7 3 3 7 8 -17zM10 13l5 -5", mirror = true)
    val Share: ImageVector by icon("Share", "M12 15V4M8 8l4 -4 4 4M5 13v7h14v-7")
    val Tick: ImageVector by icon("Tick", "M5 13l4 4L19 7")
    val Moon: ImageVector by icon("Moon", "M20 14A8 8 0 0 1 10 4a8 8 0 1 0 10 10z", "M20 14A8 8 0 0 1 10 4a8 8 0 1 0 10 10z")
    val Lock: ImageVector by icon("Lock", "M8 11h8a3 3 0 0 1 3 3v3a3 3 0 0 1 -3 3h-8a3 3 0 0 1 -3 -3v-3a3 3 0 0 1 3 -3zM8 11V8a4 4 0 0 1 8 0v3", "M8 11h8a3 3 0 0 1 3 3v3a3 3 0 0 1 -3 3h-8a3 3 0 0 1 -3 -3v-3a3 3 0 0 1 3 -3z")
    val Letters: ImageVector by icon("Letters", "M3 19L8.5 5l5.5 14M5 14.5h7M16 16.2a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0zM21.2 13.4v5.6", "M8.5 5l5.5 14H3z")
    val LogOut: ImageVector by icon("LogOut", "M14 4h5v16h-5M10 8l-4 4 4 4M6 12h9", mirror = true)
    val Backspace: ImageVector by icon("Backspace", "M9 5h11v14H9l-6 -7zM12 9.5l5 5M17 9.5l-5 5")
    val Swap: ImageVector by icon("Swap", "M4 9h14l-4 -4M20 15H6l4 4")
    val Bus: ImageVector by icon("Bus", "M7 5h10a3 3 0 0 1 3 3v6a3 3 0 0 1 -3 3h-10a3 3 0 0 1 -3 -3v-6a3 3 0 0 1 3 -3zM4 12h16M7 17v2M17 17v2", "M7 5h10a3 3 0 0 1 3 3v6a3 3 0 0 1 -3 3h-10a3 3 0 0 1 -3 -3v-6a3 3 0 0 1 3 -3z")

    // Drawn in the same style for things the prototype does not show.
    val Close: ImageVector by icon("Close", "M6 6l12 12M18 6L6 18")
    val Arrow: ImageVector by icon("Arrow", "M5 12h14M13 6l6 6 -6 6", mirror = true)
    val Down: ImageVector by icon("Down", "M6 9l6 6 6 -6")
    val Done: ImageVector by icon("Done", "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0zM8.3 12.4l2.6 2.6 4.8 -5.2", "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0z")
    val Ring: ImageVector by icon("Ring", "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0z")
    val Clock: ImageVector by icon("Clock", "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0zM12 7.3V12l3.2 2", "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0z")
    val Camera: ImageVector by icon("Camera", "M8.4 7l1.3 -2h4.6l1.3 2H18a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2H6a2 2 0 0 1 -2 -2V9a2 2 0 0 1 2 -2zM8.8 13a3.2 3.2 0 1 0 6.4 0a3.2 3.2 0 1 0 -6.4 0z", "M4 9h16v10H4z")
    val Photo: ImageVector by icon("Photo", "M7 5h10a3 3 0 0 1 3 3v8a3 3 0 0 1 -3 3h-10a3 3 0 0 1 -3 -3v-8a3 3 0 0 1 3 -3zM4.5 17L9 12l4.5 4.5L16 14l3.7 3.7M14.3 9.3a1.2 1.2 0 1 0 2.4 0a1.2 1.2 0 1 0 -2.4 0z", "M4 17l5 -5 4.5 4.5L16 14l4 4v1H4z")
    val BellOff: ImageVector by icon("BellOff", "M6 9a6 6 0 0 1 12 0c0 6 2 7 2 7H4s2 -1 2 -7M10 20h4M4 4l16 16", "M6 9a6 6 0 0 1 12 0c0 6 2 7 2 7H4s2 -1 2 -7")
    val Alert: ImageVector by icon("Alert", "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0zM12 7.5v5.2M12 16.2h0.01", "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0z")
    val Warning: ImageVector by icon("Warning", "M12 4l9 16H3zM12 10v4.6M12 17.2h0.01", "M12 4l9 16H3z")
    val Info: ImageVector by icon("Info", "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0zM12 11.3v5M12 7.9h0.01", "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0z")
    val CloudOff: ImageVector by icon("CloudOff", "M7 18a4 4 0 0 1 -0.5 -8A5.5 5.5 0 0 1 17 9.2a4.4 4.4 0 0 1 0.4 8.8zM4 4l16 16", "M7 18a4 4 0 0 1 -0.5 -8A5.5 5.5 0 0 1 17 9.2a4.4 4.4 0 0 1 0.4 8.8z")
    val EyeOff: ImageVector by icon("EyeOff", "M2 12s4 -7 10 -7 10 7 10 7 -4 7 -10 7S2 12 2 12zM9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0zM4 4l16 16")
    val Pause: ImageVector by icon("Pause", "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0zM10 9v6M14 9v6", "M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0z")
    val Key: ImageVector by icon("Key", "M4 15.5a4 4 0 1 0 8 0a4 4 0 1 0 -8 0zM11 12.5L19.5 4M16.5 7l2.5 2.5M13.8 9.7l1.9 1.9", "M4 15.5a4 4 0 1 0 8 0a4 4 0 1 0 -8 0z")
    val Box: ImageVector by icon("Box", "M5 8h14v10a2 2 0 0 1 -2 2H7a2 2 0 0 1 -2 -2zM3.5 4h17v4h-17zM10 12h4", "M5 8h14v12H5z")
    val Leave: ImageVector by icon("Leave", "M7 5h10a3 3 0 0 1 3 3v9a3 3 0 0 1 -3 3h-10a3 3 0 0 1 -3 -3v-9a3 3 0 0 1 3 -3zM4 10h16M8 3v4M16 3v4M10.2 13.3l3.6 3.6M13.8 13.3l-3.6 3.6", "M4 10h16v10H4z")
    val Spark: ImageVector by icon("Spark", "M11 4l1.9 5.1L18 11l-5.1 1.9L11 18l-1.9 -5.1L4 11l5.1 -1.9zM18.5 15.5v4M16.5 17.5h4", "M11 4l1.9 5.1L18 11l-5.1 1.9L11 18l-1.9 -5.1L4 11l5.1 -1.9z")
    val Clip: ImageVector by icon("Clip", "M19 11.2l-7.2 7.2a4.4 4.4 0 0 1 -6.2 -6.2l7.6 -7.6a3 3 0 0 1 4.2 4.2l-7.5 7.5a1.5 1.5 0 0 1 -2.1 -2.1l6.7 -6.7")
    val Certificate: ImageVector by icon("Certificate", "M8.6 13.8L7 21l5 -2.6L17 21l-1.6 -7.2M6.2 9a5.8 5.8 0 1 0 11.6 0a5.8 5.8 0 1 0 -11.6 0zM9.8 9.1l1.6 1.6L14.3 7.6", "M6.2 9a5.8 5.8 0 1 0 11.6 0a5.8 5.8 0 1 0 -11.6 0z")
    val Download: ImageVector by icon("Download", "M12 4v11M8 11l4 4 4 -4M5 16v4h14v-4")
    val Mobile: ImageVector by icon("Mobile", "M9.5 3h5a2.5 2.5 0 0 1 2.5 2.5v13a2.5 2.5 0 0 1 -2.5 2.5h-5a2.5 2.5 0 0 1 -2.5 -2.5v-13a2.5 2.5 0 0 1 2.5 -2.5zM11 17.8h2", "M9.5 3h5a2.5 2.5 0 0 1 2.5 2.5v13a2.5 2.5 0 0 1 -2.5 2.5h-5a2.5 2.5 0 0 1 -2.5 -2.5v-13a2.5 2.5 0 0 1 2.5 -2.5z")
    val Sim: ImageVector by icon("Sim", "M8 3h6l4 4v12a2 2 0 0 1 -2 2H8a2 2 0 0 1 -2 -2V5a2 2 0 0 1 2 -2zM10.2 11.5h3.6a1.2 1.2 0 0 1 1.2 1.2v3.1a1.2 1.2 0 0 1 -1.2 1.2h-3.6a1.2 1.2 0 0 1 -1.2 -1.2v-3.1a1.2 1.2 0 0 1 1.2 -1.2z", "M6 3h8l4 4v14H6z")
    val Settings: ImageVector by icon("Settings", "M4 8h8.2M17.8 8H20M4 16h2.2M11.8 16H20M12.2 8a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0zM6.2 16a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0z", "M12.2 8a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0zM6.2 16a2.8 2.8 0 1 0 5.6 0a2.8 2.8 0 1 0 -5.6 0z")
    val Scan: ImageVector by icon("Scan", "M10 8.5h4a1.5 1.5 0 0 1 1.5 1.5v4a1.5 1.5 0 0 1 -1.5 1.5h-4a1.5 1.5 0 0 1 -1.5 -1.5v-4a1.5 1.5 0 0 1 1.5 -1.5zM4 8V6a2 2 0 0 1 2 -2h2M16 4h2a2 2 0 0 1 2 2v2M20 16v2a2 2 0 0 1 -2 2h-2M8 20H6a2 2 0 0 1 -2 -2v-2", "M10 8.5h4a1.5 1.5 0 0 1 1.5 1.5v4a1.5 1.5 0 0 1 -1.5 1.5h-4a1.5 1.5 0 0 1 -1.5 -1.5v-4a1.5 1.5 0 0 1 1.5 -1.5z")
    val Pin: ImageVector by icon("Pin", "M8.5 4h7l-1 6 3 3.5h-11l3 -3.5zM12 13.5V20.5", "M8.5 4h7l-1 6 3 3.5h-11l3 -3.5z")
    val Keyboard: ImageVector by icon("Keyboard", "M6 6h12a3 3 0 0 1 3 3v6a3 3 0 0 1 -3 3h-12a3 3 0 0 1 -3 -3v-6a3 3 0 0 1 3 -3zM7 10h0.01M10.3 10h0.01M13.7 10h0.01M17 10h0.01M8.5 14h7", "M6 6h12a3 3 0 0 1 3 3v6a3 3 0 0 1 -3 3h-12a3 3 0 0 1 -3 -3v-6a3 3 0 0 1 3 -3z")
    val OpenOutside: ImageVector by icon("OpenOutside", "M13.5 4.5h6v6M19.5 4.5L11 13M10 6H7a2 2 0 0 0 -2 2v9a2 2 0 0 0 2 2h9a2 2 0 0 0 2 -2v-3", mirror = true)
    val Library: ImageVector by icon("Library", "M4 5h4v15H4zM8 8h4v12H8zM13.3 8.3l3.7 -1.1 3.6 11.8 -3.7 1.1z", "M4 5h4v15H4z")
    val Diary: ImageVector by icon("Diary", "M8 4h9a2 2 0 0 1 2 2v12a2 2 0 0 1 -2 2H8a2 2 0 0 1 -2 -2V6a2 2 0 0 1 2 -2zM4 8h4M4 12h4M4 16h4M12 9h3.5", "M6 4h13v16H6z")
}

/** What the coloured part of an icon says: green is normal, gold needs attention, red is a problem. */
enum class Accent { Green, Gold, Red }

@Composable
fun Accent.color(): Color = LocalTaleemColors.current.let { c -> when (this) { Accent.Green -> c.fillGreen; Accent.Gold -> c.fillGold; Accent.Red -> c.fillRed } }

/** This icon in two colours: lines in [ink], the filled part in [fill] and moved a little to the lower right. */
internal fun ImageVector.twoTone(ink: Color, fill: Color): ImageVector {
    val out = ImageVector.Builder("$name.two", defaultWidth, defaultHeight, viewportWidth, viewportHeight, autoMirror = autoMirror)
    val shift = viewportWidth * SHIFT
    fun copy(group: VectorGroup) {
        for (node in group) when (node) {
            is VectorGroup -> copy(node)
            is VectorPath -> if (node.name == FILL) {
                out.addGroup(translationX = shift, translationY = shift)
                out.addPath(node.pathData, node.pathFillType, fill = SolidColor(fill))
                out.clearGroup()
            } else {
                out.addPath(
                    node.pathData, node.pathFillType,
                    fill = node.fill?.let { SolidColor(ink) }, stroke = node.stroke?.let { SolidColor(ink) },
                    strokeLineWidth = node.strokeLineWidth, strokeLineCap = node.strokeLineCap, strokeLineJoin = node.strokeLineJoin,
                )
            }
        }
    }
    copy(root)
    return out.build()
}

/** 1.4 of 24: how far the filled part is moved. */
private const val SHIFT = 1.4f / 24f

internal val ImageVector.hasFilledPart: Boolean get() = root.any { it is VectorPath && it.name == FILL }

/** An icon in two colours without a tile. Icons that are only lines (tick, arrow) take the green of links. */
@Composable
fun TwoToneIcon(icon: ImageVector, modifier: Modifier = Modifier, accent: Accent = Accent.Green, size: Dp = 23.dp) {
    val fill = accent.color()
    val ink = if (icon.hasFilledPart) MaterialTheme.colorScheme.onSurface else LocalTaleemColors.current.link
    val vector = remember(icon, ink, fill) { icon.twoTone(ink, fill) }
    Icon(vector, null, tint = Color.Unspecified, modifier = modifier.size(size))
}

/** An icon on its quiet square, 46 dp in lists. */
@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accent: Accent = Accent.Green,
    size: Dp = 46.dp,
    color: Color = LocalTaleemColors.current.tile,
    shape: Shape = RoundedCornerShape(size * 0.33f),
) {
    Box(modifier.size(size).clip(shape).background(color), contentAlignment = Alignment.Center) {
        TwoToneIcon(icon, accent = accent, size = size * 0.5f)
    }
}
