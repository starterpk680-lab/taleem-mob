package store.taleemerp.core.util

/**
 * Helps people type their sign-in the way they know it. The server accepts
 * all of these; this only gives a friendly hint and tidies the input.
 */
object LoginInput {
    enum class Kind { Phone, Cnic, Email, Username, Empty }

    fun kind(raw: String): Kind {
        val s = raw.trim()
        if (s.isEmpty()) return Kind.Empty
        if ('@' in s) return Kind.Email
        val digits = s.filter { it.isDigit() }
        val onlyNumberChars = s.all { it.isDigit() || it in " -+()" }
        if (onlyNumberChars && digits.length == 13 && !s.startsWith("+")) return Kind.Cnic
        if (onlyNumberChars && (digits.length == 11 && digits.startsWith("03") || digits.length == 12 && digits.startsWith("92") || digits.length == 10 && digits.startsWith("3"))) return Kind.Phone
        return Kind.Username
    }

    fun hint(raw: String): String = when (kind(raw)) {
        Kind.Phone -> "Mobile number"
        Kind.Cnic -> "CNIC / B-Form number"
        Kind.Email -> "Email"
        Kind.Username -> "Username"
        Kind.Empty -> "Mobile number, CNIC, username or email"
    }

    /** Trims spaces; keeps the rest as typed (the server normalises numbers). */
    fun clean(raw: String): String = raw.trim()
}
