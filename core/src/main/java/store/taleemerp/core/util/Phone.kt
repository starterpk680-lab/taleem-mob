package store.taleemerp.core.util

/** Pakistani mobile numbers for Call and WhatsApp buttons. */
object Phone {
    /** "0300-1234567", "+92 300 1234567", "923001234567" → "923001234567"; anything else → null. */
    fun international(raw: String?): String? {
        val d = raw?.filter { it.isDigit() } ?: return null
        val local = when {
            d.length == 12 && d.startsWith("92") -> d.substring(2)
            d.length == 11 && d.startsWith("0") -> d.substring(1)
            d.length == 10 && d.startsWith("3") -> d
            else -> return null
        }
        return if (local.startsWith("3")) "92$local" else null
    }

    /** For the phone app's dial screen (works for landlines too). */
    fun dialUri(raw: String?): String? = raw?.filter { it.isDigit() || it == '+' }?.takeIf { it.length >= 7 }?.let { "tel:$it" }

    /** WhatsApp chat link, optionally with a ready message. */
    fun whatsAppUrl(raw: String?, message: String? = null): String? = international(raw)?.let { n ->
        "https://wa.me/$n" + (message?.let { "?text=" + java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20") } ?: "")
    }
}
