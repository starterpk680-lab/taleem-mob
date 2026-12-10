package store.taleemerp.app.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import store.taleemerp.app.TaleemApp

/**
 * Receives pushes. With the app closed, Android shows the notification by
 * itself (in the right channel) and this is not called; with the app open
 * this shows it, so the person still sees it at once.
 */
class TaleemMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        (application as? TaleemApp)?.container?.push?.onNewToken(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val title = message.notification?.title ?: data["title"] ?: return
        val body = message.notification?.body ?: data["body"]
        val id = data["push_id"]?.toIntOrNull() ?: (System.currentTimeMillis() and 0x7fffffff).toInt()
        Notifier.show(this, id, title, body, data)
        // Fresh numbers next time a screen opens.
        (application as? TaleemApp)?.container?.pushArrived?.tryEmit(data["type"] ?: "")
    }
}
