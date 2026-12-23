package store.taleemerp.app.ui.admin

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import store.taleemerp.core.designsystem.SoftButton
import store.taleemerp.core.designsystem.TkIcons
import store.taleemerp.core.util.Phone

/**
 * Call and WhatsApp buttons. Call opens the phone's dial screen (no call
 * permission needed); WhatsApp opens a chat, with an optional ready message.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContactButtons(phone: String?, whatsAppMessage: String? = null) {
    val context = LocalContext.current
    val dial = Phone.dialUri(phone)
    val wa = Phone.whatsAppUrl(phone, whatsAppMessage)
    if (dial == null && wa == null) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        dial?.let { u ->
            SoftButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }, modifier = Modifier.heightIn(min = 44.dp)) {
                Icon(TkIcons.Phone, null, Modifier.size(18.dp)); Text("  Call")
            }
        }
        wa?.let { u ->
            SoftButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }, modifier = Modifier.heightIn(min = 44.dp)) {
                Icon(TkIcons.Chat, null, Modifier.size(18.dp)); Text("  WhatsApp")
            }
        }
    }
}
