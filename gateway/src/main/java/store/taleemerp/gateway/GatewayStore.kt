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
    }

    private val prefs = context.getSharedPreferences("gateway", Context.MODE_PRIVATE)
    private val cipher = cipherFor(context)

    /** Connected to a school. */
    val paired: Boolean get() = pairing() != null

    /** Why the website does not let this phone in at the moment, or null. */
    var hold: String?
        get() = prefs.getString("hold", null)
        set(v) = prefs.edit().putString("hold", v).apply()

    /** When Android last refused to let sending start in the background (0 = it did not). */
    var startRefusedAt: Long
        get() = prefs.getLong("start_refused_at", 0L)
        set(v) = prefs.edit().putLong("start_refused_at", v).apply()

    data class Pairing(val token: String, val school: String, val schoolName: String, val phoneName: String)

    fun pairing(): Pairing? {
        val enc = prefs.getString("token", null) ?: return null
        val token = cipher.decrypt(enc) ?: return null
        return Pairing(token, prefs.getString("school", "").orEmpty(), prefs.getString("school_name", "").orEmpty(), prefs.getString("phone_name", "").orEmpty())
    }

    /** False when the phone cannot keep the key safely (very rare); then it must be paired again after a restart. */
    fun save(p: Pairing): Boolean {
        val enc = cipher.encrypt(p.token) ?: return false
        prefs.edit().putString("token", enc).putString("school", p.school).putString("school_name", p.schoolName).putString("phone_name", p.phoneName).apply()
        return true
    }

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
            prefs.getString("push_key", null)?.let { stored -> cipher.decrypt(stored)?.let { return it } }
            val fresh = PushCrypto.newKey()
            val enc = cipher.encrypt(fresh) ?: return null
            prefs.edit().putString("push_key", enc).apply()
            return fresh
        }

    /** When the last wake-up from the website arrived (0 = never), and what happened. Shown in the app. */
    var lastWakeAt: Long
        get() = prefs.getLong("last_wake_at", 0L)
        set(v) = prefs.edit().putLong("last_wake_at", v).apply()

    var lastWakeResult: String
        get() = prefs.getString("last_wake_result", "").orEmpty()
        set(v) = prefs.edit().putString("last_wake_result", v).apply()
}

/** Encrypts what this phone keeps. Null when the phone cannot do it (right now). */
interface KeyCipher {
    fun encrypt(plain: String): String?
    fun decrypt(stored: String): String?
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

    @Suppress("DEPRECATION")
    private fun rsaKey(): KeyStore.PrivateKeyEntry? = try {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if (!ks.containsAlias(alias)) {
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
        val k = rsaKey() ?: return null
        val c = Cipher.getInstance("RSA/ECB/PKCS1Padding").apply { init(Cipher.ENCRYPT_MODE, k.certificate.publicKey) }
        Base64.encodeToString(c.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }

    private fun rsaDecrypt(enc: String): String? = try {
        val k: PrivateKey = rsaKey()?.privateKey ?: return null
        val c = Cipher.getInstance("RSA/ECB/PKCS1Padding").apply { init(Cipher.DECRYPT_MODE, k) }
        String(c.doFinal(Base64.decode(enc, Base64.NO_WRAP)), Charsets.UTF_8)
    } catch (_: Exception) {
        null
    }
}
