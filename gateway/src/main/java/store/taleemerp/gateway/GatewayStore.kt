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
    private val prefs = context.getSharedPreferences("gateway", Context.MODE_PRIVATE)
    private val cipher = GatewayCipher(context)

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

    fun clear() = prefs.edit().clear().apply()

    /** The person switched sending off on this phone (kept across restarts). */
    var stopped: Boolean
        get() = prefs.getBoolean("stopped", false)
        set(v) = prefs.edit().putBoolean("stopped", v).apply()

    var lastSchool: String
        get() = prefs.getString("last_school", "").orEmpty()
        set(v) = prefs.edit().putString("last_school", v).apply()
}

/** AES in the Keystore on Android 6+, RSA in the Keystore on Android 5 (AES keys need Android 6). */
class GatewayCipher(private val context: Context) {
    private val aes = TokenCipher()
    private val alias = "taleem_gateway_rsa"

    fun encrypt(plain: String): String? =
        if (Build.VERSION.SDK_INT >= 23) aes.encrypt(plain)?.let { "a:$it" } else rsaEncrypt(plain)?.let { "r:$it" }

    fun decrypt(stored: String): String? = when {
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
