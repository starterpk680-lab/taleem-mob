package store.taleemerp.app.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import store.taleemerp.app.MainActivity
import store.taleemerp.app.R

/** What a tapped notification should open. */
data class OpenRequest(val school: String?, val type: String?, val child: Long?, val thread: Long? = null, val url: String? = null) {
    /** The app screen for this kind of notification. */
    val screen: String get() = screenFor(type)

    companion object {
        fun screenFor(type: String?) = when (type) {
            "diary" -> "diary"
            "homework" -> "homework"
            "notice" -> "notices"
            "result" -> "results"
            "fees" -> "fees"
            "attendance" -> "attendance"
            "reminder" -> "homework"
            "chat" -> "messages"
            else -> "notifications"
        }

        fun from(intent: Intent?): OpenRequest? {
            val extras = intent?.extras ?: return null
            val school = extras.getString("school")
            val type = extras.getString("type")
            if (school == null && type == null) return null
            val child = extras.getString("child")?.toLongOrNull() ?: extras.getLong("child", 0L).takeIf { it > 0 }
            val thread = extras.getString("thread")?.toLongOrNull()
            return OpenRequest(school?.takeIf { it.matches(Regex("[a-z0-9][a-z0-9-]{1,58}[a-z0-9]")) }, type?.take(30), child, thread, extras.getString("url")?.take(300))
        }
    }
}

/**
 * Notification channels (people can mute e.g. Notices but keep Homework) and
 * showing a notification while the app is open. When the app is closed,
 * Android shows the server's notification itself in the same channels.
 */
object Notifier {
    private data class Channel(val id: String, val name: String, val about: String, val importance: Int)

    private val channels = listOf(
        Channel("homework", "Homework", "New homework and checked or returned work", NotificationManager.IMPORTANCE_HIGH),
        Channel("diary", "Diary", "What was done in class today", NotificationManager.IMPORTANCE_HIGH),
        Channel("notices", "Notices", "School announcements", NotificationManager.IMPORTANCE_HIGH),
        Channel("results", "Results", "Published exam results", NotificationManager.IMPORTANCE_HIGH),
        Channel("fees", "Fees", "Fee vouchers and payments", NotificationManager.IMPORTANCE_HIGH),
        Channel("attendance", "Attendance", "Absent or late marks", NotificationManager.IMPORTANCE_HIGH),
        Channel("chat", "Messages", "Messages from teachers or parents", NotificationManager.IMPORTANCE_HIGH),
        Channel("reminder_alerts", "Reminders", "Evening and morning homework reminders", NotificationManager.IMPORTANCE_HIGH),
        Channel("outbox", "Sent when back online", "Saves made without internet that were sent later", NotificationManager.IMPORTANCE_LOW),
        Channel("school_alerts", "Other", "Everything else from the school", NotificationManager.IMPORTANCE_HIGH),
        Channel("app_update", "App updates", "A new version of TaleemERP", NotificationManager.IMPORTANCE_HIGH),
    )

    /**
     * These two made no banner over other apps, and an app cannot raise a channel later. So they were
     * replaced; what the server still sends to them arrives in "school_alerts" (the default in the manifest).
     */
    internal val OLD = listOf("general", "reminders")

    internal fun bannerChannels() = channels.filter { it.importance == NotificationManager.IMPORTANCE_HIGH }.map { it.id }

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannels(channels.map { c -> NotificationChannel(c.id, c.name, c.importance).apply { description = c.about; lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE } })
        OLD.forEach { nm.deleteNotificationChannel(it) }
    }

    fun channelFor(type: String?): String = when (type) {
        "homework" -> "homework"
        "diary" -> "diary"
        "notice" -> "notices"
        "result" -> "results"
        "fees" -> "fees"
        "attendance" -> "attendance"
        "reminder" -> "reminder_alerts"
        "chat" -> "chat"
        else -> "school_alerts"
    }

    /** Quiet note that work saved offline has now been sent (or could not be). */
    fun outbox(context: Context, title: String, body: String) {
        if (!allowed(context)) return
        val intent = Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP; putExtra("type", "outbox") }
        val tap = PendingIntent.getActivity(context, 7300, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, "outbox")
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.brand_primary))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build()
        try {
            NotificationManagerCompat.from(context).notify("outbox", 1, n)
        } catch (_: SecurityException) {
        }
    }

    /** A new version, or one that is ready to install. The app is opened; its floating card does the rest. */
    fun update(context: Context, title: String, body: String) {
        if (!allowed(context)) return
        val intent = Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP; putExtra("type", "update") }
        val tap = PendingIntent.getActivity(context, 7301, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, "app_update")
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.brand_primary))
            .setContentTitle(title)
            .setContentText(body.lineSequence().first())
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build()
        try {
            NotificationManagerCompat.from(context).notify("update", 1, n)
        } catch (_: SecurityException) {
        }
    }

    /**
     * Phones of these makers keep banners over other apps switched off until the person switches them on;
     * an app can neither do that nor see it. So the profile says where.
     */
    fun hidesBanners(maker: String): Boolean = maker.lowercase() in setOf("vivo", "iqoo", "oppo", "realme", "oneplus", "xiaomi", "redmi", "poco", "huawei", "honor", "infinix", "tecno", "itel")

    fun allowed(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    fun show(context: Context, id: Int, title: String, body: String?, data: Map<String, String>) {
        if (!allowed(context)) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            data.forEach { (k, v) -> putExtra(k, v) }
        }
        val tap = PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, channelFor(data["type"]))
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(context, R.color.brand_primary))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(tap)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL) // before Android 8 only a notification with sound makes a banner
            .setCategory(if (data["type"] == "chat") NotificationCompat.CATEGORY_MESSAGE else NotificationCompat.CATEGORY_STATUS)
            .setGroup(data["school"] ?: "taleem")
            .build()
        try {
            NotificationManagerCompat.from(context).notify(data["type"] ?: "n", id, n)
        } catch (_: SecurityException) {
            // Permission removed meanwhile: nothing to show.
        }
    }
}
