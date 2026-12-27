package store.taleemerp.gateway

import android.content.Context
import android.os.Build
import android.security.KeyPairGeneratorSpec
import android.util.Base64
import store.taleemerp.core.data.TokenCipher
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.util.Calendar
import javax.crypto.Cipher
import javax.security.auth.x500.X500Principal

/**
 * What this phone remembers: the school it sends for and its key. The key is
 * encrypted with a key held in the Android Keystore (never stored readable),
 * and app backups are switched off so it cannot be copied to another phone.
 */
class GatewayStore(private val context: Context) {
    companion object {
        /** The phone's Keystore; tests put their own here. */
        internal var cipherFor: (Context) -> KeyCipher = ::GatewayCipher

        private const val MINUTE = 60_000L
        private const val HOUR = 60 * MINUTE
    }

    private val prefs = context.getSharedPreferences("gateway", Context.MODE_PRIVATE)
    private val cipher = cipherFor(context)

    /**
     * Connected to a school. Stays true while the phone cannot read the key: [pairing] is then null,
     * but that is a problem of the moment, not "never connected".
     */
    val paired: Boolean get() = prefs.contains("token")

    /** The school as shown on the screen; its key is empty while the phone cannot read it. */
    fun known(): Pairing? = if (!paired) null else pairing() ?: named("")

    /**
     * The website did not let this phone in. The school is forgotten only when the website says
     * "removed" twice, at least 10 minutes apart; when it is not certain who said so, only after
     * 24 hours of nothing else. Returns true when it was forgotten; otherwise [hold] says why.
     */
    fun refused(e: GatewayError, now: Long): Boolean {
        if (e is GatewayError.Disconnected) {
            val gone = lasting(if (e.sure) "removed" else "maybe_removed", now) >= if (e.sure) 10 * MINUTE else 24 * HOUR
            if (gone) {
                clear()
                return true
            }
            hold = "The website does not recognise this phone. It checks again by itself before it disconnects."
            holdCode = null
        } else if (e is GatewayError.NotLetIn) {
            if (e.code == "school_paused") forgetLasting("removed", "maybe_removed") // it does know this phone
            hold = e.message + " It asks again every 15 minutes."
            holdCode = e.code
        }
        return false
    }

    /** The website let this phone in: earlier doubts are over. */
    fun letIn() {
        if (hold != null) {
            hold = null
            holdCode = null
        }
        forgetLasting("removed", "maybe_removed")
    }

    /** The key could not be read again; returns for how long that has been so. */
    fun unreadable(now: Long): Long = lasting("unreadable", now, 6 * HOUR) // Android may leave 5 hours between two tries

    /** The same, without counting a new try. */
    val unreadableMs: Long get() = prefs.getLong("unreadable_ms", 0L)

    fun readable() = forgetLasting("unreadable")

    /**
     * How long [what] has been going on. Adds up the time between two sightings, at most [most]
     * each, so a clock that jumps (1970 after a restart) or a long sleep does not count as proof.
     */
    private fun lasting(what: String, now: Long, most: Long = HOUR): Long {
        val last = prefs.getLong("${what}_last", 0L)
        val total = prefs.getLong("${what}_ms", 0L) + if (last == 0L) 0L else (now - last).coerceIn(0L, most)
        prefs.edit().putLong("${what}_last", now).putLong("${what}_ms", total).apply()
        return total
    }

    private fun forgetLasting(vararg what: String) {
        val seen = what.filter { prefs.contains("${it}_last") }
        if (seen.isEmpty()) return
        prefs.edit().apply { seen.forEach { remove("${it}_last"); remove("${it}_ms") } }.apply()
    }

    /** When this phone last tried to ask the school (service or check-in). */
    var lastCheckAt: Long
        get() = prefs.getLong("last_check_at", 0L)
        set(v) = prefs.edit().putLong("last_check_at", v).apply()

    /** When Firebase was last asked for this phone's address, and when a dead one may be replaced again. */
    var addressAt: Long
        get() = prefs.getLong("address_at", 0L)
        set(v) = prefs.edit().putLong("address_at", v).apply()

    var nextReplaceAt: Long
        get() = prefs.getLong("next_replace_at", 0L)
        set(v) = prefs.edit().putLong("next_replace_at", v).apply()

    /** Why the website does not let this phone in at the moment, or null. */
    var hold: String?
        get() = prefs.getString("hold", null)
        set(v) = prefs.edit().putString("hold", v).apply()

    /** "school_paused" while the school's account is paused. */
    var holdCode: String?
        get() = prefs.getString("hold_code", null)
        set(v) = prefs.edit().putString("hold_code", v).apply()

    /** The website answered: what it said about waking this phone, and that there was contact. */
    fun heard(s: GatewayState, now: Long = System.currentTimeMillis()) {
        letIn()
        answered(now)
        val gap = now - lastContactAt
        if (lastContactAt == 0L || gap !in 0..10 * MINUTE) log.add("Contact with the school", if (lastContactAt > 0L && gap > 0) "after ${gap / MINUTE} minutes" else "")
        prefs.edit().putBoolean("server_can_wake", s.canWake).putLong("last_contact_at", now)
            .putString("wake_ok", s.wakeOk?.toString()).putString("wake_ok_at", s.wakeOkAt).apply()
    }

    val log by lazy { EventLog(context) }

    val lastContactAt: Long get() = prefs.getLong("last_contact_at", 0L)

    /** The last wake-up was answered in time; null when the website never woke this phone (or does not say). */
    val wakeOk: Boolean? get() = prefs.getString("wake_ok", null)?.toBooleanStrictOrNull()
    val wakeOkAt: String? get() = prefs.getString("wake_ok_at", null)

    /** The self-test that woke this phone and still has to be named to the website (0 = none). */
    var wakeCheck: Long
        get() = prefs.getLong("wake_check", 0L)
        set(v) = prefs.edit().putLong("wake_check", v).apply()

    /** The website got this heartbeat: the self-test in it is done. */
    fun told(h: Heartbeat) {
        if (h.wakeCheck != null && h.wakeCheck == wakeCheck) wakeCheck = 0L
    }

    /** The person chose how the app runs, or closed the advice about it. */
    var modeAsked: Boolean
        get() = prefs.getBoolean("mode_asked", false)
        set(v) = prefs.edit().putBoolean("mode_asked", v).apply()

    /** The person knows that this phone must be unlocked once after a restart. */
    var unlockNoted: Boolean
        get() = prefs.getBoolean("unlock_noted", false)
        set(v) = prefs.edit().putBoolean("unlock_noted", v).apply()

    /** The newest "stopped completely" (ForceStop) the person has seen. */
    var forceStopSeen: Long
        get() = prefs.getLong("force_stop_seen", 0L)
        set(v) = prefs.edit().putLong("force_stop_seen", v).apply()

    /** When Android last refused to let sending start in the background (0 = it did not). */
    var startRefusedAt: Long
        get() = prefs.getLong("start_refused_at", 0L)
        set(v) = prefs.edit().putLong("start_refused_at", v).apply()

    data class Pairing(val token: String, val school: String, val schoolName: String, val phoneName: String)

    /** The school and its key. Null when never connected, or when the key cannot be read right now ([paired] tells which). */
    fun pairing(): Pairing? {
        val enc = prefs.getString("token", null) ?: return null
        return cipher.decrypt(enc)?.let(::named)
    }

    private fun named(token: String): Pairing {
        return Pairing(token, prefs.getString("school", "").orEmpty(), prefs.getString("school_name", "").orEmpty(), prefs.getString("phone_name", "").orEmpty())
    }

    /** False when the phone cannot keep the key safely (very rare); then it must be paired again after a restart. */
    fun save(p: Pairing): Boolean {
        // A Keystore key that went bad would refuse every new connection too: replace it. Nothing else needs the old one now.
        val enc = kept(p.token) ?: run {
            cipher.reset()
            kept(p.token)
        } ?: return false
        letIn()
        readable()
        // Connected again after the phone lost its keys: the old key for pushed SMS is lost too.
        prefs.getString("push_key", null)?.let { if (cipher.decrypt(it) == null) prefs.edit().remove("push_key").apply() }
        prefs.edit().putString("token", enc).putString("school", p.school).putString("school_name", p.schoolName).putString("phone_name", p.phoneName).apply()
        return true
    }

    /** Encrypted, and checked that it can be read back. */
    private fun kept(token: String): String? = cipher.encrypt(token)?.takeIf { cipher.decrypt(it) == token }

    /** Forgets the school but keeps the phone's Firebase address and the chosen mode. */
    fun clear() {
        val push = pushToken
        val on = alwaysOn
        prefs.edit().clear().apply()
        pushToken = push
        alwaysOn = on
    }

    /** The person switched sending off on this phone (kept across restarts). */
    var stopped: Boolean
        get() = prefs.getBoolean("stopped", false)
        set(v) = prefs.edit().putBoolean("stopped", v).apply()

    /** Firebase address of this phone, so the website can wake it. */
    var pushToken: String?
        get() = prefs.getString("push_token", null)
        set(v) = prefs.edit().putString("push_token", v).apply()

    /** Stay awake all day instead of sleeping until the school sends SMS. */
    var alwaysOn: Boolean
        get() = prefs.getBoolean("always_on", false)
        set(v) = prefs.edit().putBoolean("always_on", v).apply()

    /** The website said it can wake this phone (Firebase is set up there). */
    var serverCanWake: Boolean
        get() = prefs.getBoolean("server_can_wake", false)
        set(v) = prefs.edit().putBoolean("server_can_wake", v).apply()

    /** Battery saver is in effect: chosen, and both sides can do wake-ups. Otherwise the app stays on. */
    /** The person ticked "auto-start on" / "locked in recent apps" (Android cannot check these). */
    var autostartDone: Boolean
        get() = prefs.getBoolean("autostart_done", false)
        set(v) = prefs.edit().putBoolean("autostart_done", v).apply()

    var lockedDone: Boolean
        get() = prefs.getBoolean("locked_done", false)
        set(v) = prefs.edit().putBoolean("locked_done", v).apply()

    val saver: Boolean get() = !alwaysOn && !pushToken.isNullOrBlank() && serverCanWake

    var lastSchool: String
        get() = prefs.getString("last_school", "").orEmpty()
        set(v) = prefs.edit().putString("last_school", v).apply()

    /**
     * This phone's own key for SMS that come inside the wake-up (PushCrypto). Made once, kept
     * encrypted with the Keystore, sent to the website over HTTPS. Null if it cannot be kept safely
     * (then the website keeps using plain wake-ups).
     */
    val pushKey: String?
        get() {
            // Kept but not readable right now: never replace it, the website still encrypts with it.
            prefs.getString("push_key", null)?.let { return cipher.decrypt(it) }
            val fresh = PushCrypto.newKey()
            val enc = cipher.encrypt(fresh) ?: return null
            prefs.edit().putString("push_key", enc).apply()
            return fresh
        }

    /** When the last wake-up from the website arrived (0 = never), and what happened. Shown in the app. */
    var lastWakeAt: Long
        get() = prefs.getLong("last_wake_at", 0L)
        set(v) = prefs.edit().putLong("last_wake_at", v).apply()

    /** Seconds from the last wake-up to the first contact with the school after it, by the service or the check-in; until [now] when there was none. */
    fun answeredIn(now: Long): Long {
        val wake = lastWakeAt
        val at = if (prefs.getLong("answered_wake", 0L) == wake) prefs.getLong("answered_at", now) else now
        return ((at - wake) / 1000).coerceAtLeast(0)
    }

    private fun answered(now: Long) {
        val wake = lastWakeAt
        if (wake > 0L && prefs.getLong("answered_wake", 0L) != wake) prefs.edit().putLong("answered_wake", wake).putLong("answered_at", now).apply()
    }

    var lastWakeResult: String
        get() = prefs.getString("last_wake_result", "").orEmpty()
        set(v) = prefs.edit().putString("last_wake_result", v).apply()
}

/** Encrypts what this phone keeps. Null when the phone cannot do it (right now). */
interface KeyCipher {
    fun encrypt(plain: String): String?
    fun decrypt(stored: String): String?

    /** Throws the Keystore key away; the next [encrypt] makes a new one. */
    fun reset() {}
}

/** AES in the Keystore on Android 6+, RSA in the Keystore on Android 5 (AES keys need Android 6). */
class GatewayCipher(private val context: Context) : KeyCipher {
    private val aes = TokenCipher()
    private val alias = "taleem_gateway_rsa"

    override fun encrypt(plain: String): String? =
        if (Build.VERSION.SDK_INT >= 23) aes.encrypt(plain)?.let { "a:$it" } else rsaEncrypt(plain)?.let { "r:$it" }

    override fun decrypt(stored: String): String? = when {
        stored.startsWith("a:") -> aes.decrypt(stored.substring(2))
        stored.startsWith("r:") -> rsaDecrypt(stored.substring(2))
        else -> null
    }

    override fun reset() {
        if (Build.VERSION.SDK_INT >= 23) aes.reset() else runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(alias) }
    }

    @Suppress("DEPRECATION")
    private fun rsaKey(create: Boolean): KeyStore.PrivateKeyEntry? = try {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (create && !ks.containsAlias(alias)) {
            val start = Calendar.getInstance()
            val end = Calendar.getInstance().apply { add(Calendar.YEAR, 30) }
            val spec = KeyPairGeneratorSpec.Builder(context).setAlias(alias).setSubject(X500Principal("CN=$alias"))
                .setSerialNumber(BigInteger.ONE).setStartDate(start.time).setEndDate(end.time).build()
            KeyPairGenerator.getInstance("RSA", "AndroidKeyStore").apply { initialize(spec) }.generateKeyPair()
        }
        ks.getEntry(alias, null) as? KeyStore.PrivateKeyEntry
    } catch (_: Exception) {
        null
    }

    private fun rsaEncrypt(plain: String): String? = try {
        val k = rsaKey(create = true) ?: return null
        val c = Cipher.getInstance("RSA/ECB/PKCS1Padding").apply { init(Cipher.ENCRYPT_MODE, k.certificate.publicKey) }
        Base64.encodeToString(c.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }

    private fun rsaDecrypt(enc: String): String? = try {
        val k: PrivateKey = rsaKey(create = false)?.privateKey ?: return null
        val c = Cipher.getInstance("RSA/ECB/PKCS1Padding").apply { init(Cipher.DECRYPT_MODE, k) }
        String(c.doFinal(Base64.decode(enc, Base64.NO_WRAP)), Charsets.UTF_8)
    } catch (_: Exception) {
        null
    }
}
