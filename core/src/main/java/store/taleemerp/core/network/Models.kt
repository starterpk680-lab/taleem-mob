package store.taleemerp.core.network

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class School(
    val slug: String,
    val name: String,
    val type: String? = null,
    val city: String? = null,
    @SerialName("logo_url") val logoUrl: String? = null,
)

@Immutable
@Serializable
data class DataList<T>(val data: List<T>)

@Serializable
data class DataItem<T>(val data: T)

@Serializable
data class ForgotRequest(val login: String, val school: String?)

@Serializable
data class LoginRequest(
    /** Null: the server finds the school from the login (asks to choose if there are several). */
    val school: String?,
    val login: String,
    val password: String,
    @SerialName("device_name") val deviceName: String,
    @SerialName("device_model") val deviceModel: String?,
    @SerialName("os_version") val osVersion: String?,
    @SerialName("app_version") val appVersion: String?,
)

@Serializable
data class LoginUser(
    val id: Long,
    val name: String,
    @SerialName("user_type") val userType: String,
    @SerialName("role_label") val roleLabel: String,
)

@Serializable
data class LoginSchool(val slug: String, val name: String, @SerialName("logo_url") val logoUrl: String? = null)

@Immutable
@Serializable
data class LoginResponse(
    val token: String? = null,
    @SerialName("must_change_password") val mustChangePassword: Boolean = false,
    val school: LoginSchool? = null,
    val user: LoginUser? = null,
    /** The same login and password work in several schools: the person picks one. */
    @SerialName("choose_school") val chooseSchool: Boolean = false,
    val schools: List<SchoolChoice> = emptyList(),
)

/** A school where this login and password are right (only offered after the password matched). */
@Serializable
data class SchoolChoice(
    val slug: String,
    val name: String,
    @SerialName("logo_url") val logoUrl: String? = null,
    val city: String? = null,
    @SerialName("role_label") val roleLabel: String? = null,
)

@Serializable
data class WebLinkRequest(val to: String?, val embed: Boolean = false)

@Serializable
data class WebLinkResponse(val url: String, @SerialName("expires_in") val expiresIn: Int = 120)

@Serializable
data class PasswordRequest(
    @SerialName("current_password") val currentPassword: String?,
    val password: String,
    @SerialName("password_confirmation") val confirmation: String,
)

@Serializable
data class MessageResponse(val message: String? = null)

@Immutable
@Serializable
data class Me(
    val user: MeUser,
    val school: MeSchool,
    val permissions: List<String> = emptyList(),
    val branches: Branches = Branches(),
    val subscription: Subscription = Subscription(),
    val children: List<Child> = emptyList(),
    val push: PushStatus = PushStatus(),
    val preferences: Preferences = Preferences(),
    val reminders: ReminderTimes = ReminderTimes(),
    val chat: ChatInfo = ChatInfo(),
)

/** Parent ↔ teacher chat: only shown while the school has it on and this person may use it. */
@Serializable
data class ChatInfo(
    val enabled: Boolean = false,
    @SerialName("can_monitor") val canMonitor: Boolean = false,
    val unread: Int = 0,
)

/** The person's own switches (all on by default). */
@Serializable
data class Preferences(
    @SerialName("reminders_evening") val remindersEvening: Boolean = true,
    @SerialName("reminders_morning") val remindersMorning: Boolean = true,
)

/** The school's reminder settings (Pakistan time, "HH:mm"). */
@Serializable
data class ReminderTimes(
    val evening: Boolean = false,
    @SerialName("evening_time") val eveningTime: String = "20:00",
    val morning: Boolean = false,
    @SerialName("morning_time") val morningTime: String = "06:00",
)

@Serializable
data class PreferencesResponse(val preferences: Preferences = Preferences())

/** available: the school's server can send phone notifications; registered: this sign-in has the phone's push address. */
@Serializable
data class PushStatus(val available: Boolean = false, val registered: Boolean = false)

@Serializable
data class PushTokenRequest(val token: String)

@Serializable
data class PushResponse(val push: PushStatus = PushStatus())

@Serializable
data class NotificationItem(
    val id: Long,
    val type: String,
    val title: String,
    val body: String? = null,
    val url: String? = null,
    val child: Long? = null,
    val read: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
)

@Immutable
@Serializable
data class NotificationsPage(
    val data: List<NotificationItem> = emptyList(),
    val unread: Int = 0,
    @SerialName("next_before_id") val nextBeforeId: Long? = null,
)

@Immutable
@Serializable
data class ReadRequest(val ids: List<Long>? = null)

@Serializable
data class ReadResponse(val marked: Int = 0, val unread: Int = 0)

@Serializable
data class MeUser(
    val id: Long,
    val name: String,
    @SerialName("user_type") val userType: String,
    @SerialName("is_owner") val isOwner: Boolean = false,
    @SerialName("role_label") val roleLabel: String = "",
    val phone: String? = null,
    val email: String? = null,
    val username: String? = null,
    @SerialName("must_change_password") val mustChangePassword: Boolean = false,
)

@Immutable
@Serializable
data class MeSchool(
    val slug: String,
    val name: String,
    val type: String? = null,
    val city: String? = null,
    @SerialName("logo_url") val logoUrl: String? = null,
    val modules: List<String> = emptyList(),
    @SerialName("attendance_mode") val attendanceMode: String = "daily",
    val timezone: String = "Asia/Karachi",
    @SerialName("website_url") val websiteUrl: String? = null,
)

@Immutable
@Serializable
data class Branches(@SerialName("active_id") val activeId: Long? = null, val items: List<Branch> = emptyList())

@Serializable
data class Branch(val id: Long, val name: String, @SerialName("is_main") val isMain: Boolean = false)

@Serializable
data class Subscription(
    val status: String = "active",
    val expiring: Boolean = false,
    @SerialName("days_left") val daysLeft: Int? = null,
    @SerialName("can_write") val canWrite: Boolean = true,
    @SerialName("suspended_reason") val suspendedReason: String? = null,
    val plan: String? = null,
)

@Serializable
data class Child(
    val id: Long,
    val name: String,
    @SerialName("admission_no") val admissionNo: String? = null,
    @SerialName("class") val className: String? = null,
    val status: String = "active",
    @SerialName("photo_url") val photoUrl: String? = null,
)

@Serializable
data class Device(
    val id: Long,
    val name: String,
    @SerialName("device_model") val deviceModel: String? = null,
    @SerialName("os_version") val osVersion: String? = null,
    @SerialName("app_version") val appVersion: String? = null,
    @SerialName("last_used_at") val lastUsedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    val current: Boolean = false,
    val push: Boolean = false,
)

/** Laravel error body: { message, errors: { field: [..] } }. */
@Immutable
@Serializable
data class ErrorBody(val message: String? = null, val code: String? = null, val errors: Map<String, List<String>>? = null, val subscription: JsonObject? = null)
