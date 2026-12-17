package store.taleemerp.core.network

import android.content.Context
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient

/**
 * Lets an installed app follow the website when it moves to a new domain, with no app update.
 *
 * The app is built with one address (BuildConfig.API_BASE_URL). After a move, the server keeps
 * answering on the old domain for a while and adds the header `X-Taleem-Base-Url: https://new-domain/`.
 * The app remembers it, and from then on every request meant for the built-in address goes to
 * the new one: the API, photos, file uploads, the SMS phone and app updates alike.
 *
 * Safety: the new address is only learned from an HTTPS answer that came from our own server
 * (the built-in address or the one already learned), and it must itself be https.
 */
class ServerAddress(builtIn: String, private val store: Store) {
    interface Store {
        fun load(): String?
        fun save(value: String?)
    }

    private val builtIn: HttpUrl = requireNotNull(normalise(builtIn)?.toHttpUrlOrNull()) { "Bad base address: $builtIn" }

    @Volatile
    private var learned: HttpUrl? = store.load()?.let { normalise(it)?.toHttpUrlOrNull() }?.takeIf { it.isHttps && !sameServer(it, this.builtIn) }

    /** The address the app talks to now. */
    val current: String get() = (learned ?: builtIn).toString()

    /** True after the app has followed a move. */
    val moved: Boolean get() = learned != null

    /** Where a request should really go: requests for the built-in server go to the learned one. */
    fun rewrite(url: HttpUrl): HttpUrl {
        val to = learned ?: return url
        if (!sameServer(url, builtIn)) return url
        return url.newBuilder().scheme(to.scheme).host(to.host).port(to.port).build()
    }

    /**
     * Called with each answer. [from] is the address the answer came from (after any rewrite);
     * [header] is the X-Taleem-Base-Url value, if any. Returns true when the address changed.
     */
    fun learn(from: HttpUrl, header: String?): Boolean {
        if (header.isNullOrBlank() || !from.isHttps) return false
        val ours = sameServer(from, builtIn) || learned?.let { sameServer(from, it) } == true
        if (!ours) return false
        val next = normalise(header.trim())?.toHttpUrlOrNull() ?: return false
        if (!next.isHttps) return false
        val target = if (sameServer(next, builtIn)) null else next // moved back to the built-in address
        if (target?.toString() == learned?.toString()) return false
        learned = target
        store.save(target?.toString())
        return true
    }

    fun interceptor(): Interceptor = Interceptor { chain ->
        val original = chain.request()
        val url = rewrite(original.url)
        val request = if (url == original.url) original else original.newBuilder().url(url).build()
        val response = chain.proceed(request)
        learn(response.request.url, response.header(HEADER))
        response
    }

    /** Adds the interceptor to a client so it follows moves too. */
    fun client(base: OkHttpClient): OkHttpClient = base.newBuilder().addInterceptor(interceptor()).build()

    companion object {
        const val HEADER = "X-Taleem-Base-Url"

        @Volatile
        private var shared: ServerAddress? = null

        /** One per app process, kept in the app's private settings. */
        fun get(context: Context, builtIn: String): ServerAddress = shared ?: synchronized(this) {
            shared ?: run {
                val prefs = context.applicationContext.getSharedPreferences("server", Context.MODE_PRIVATE)
                ServerAddress(
                    builtIn,
                    object : Store {
                        override fun load(): String? = prefs.getString("base_url", null)
                        override fun save(value: String?) {
                            prefs.edit().apply { if (value == null) remove("base_url") else putString("base_url", value) }.apply()
                        }
                    },
                ).also { shared = it }
            }
        }

        private fun normalise(url: String): String? = url.takeIf { it.isNotBlank() }?.let { if (it.endsWith('/')) it else "$it/" }

        /** Same server: same scheme, host (ignoring "www.") and port. */
        private fun sameServer(a: HttpUrl, b: HttpUrl): Boolean =
            a.scheme == b.scheme && a.port == b.port && a.host.removePrefix("www.") == b.host.removePrefix("www.")
    }
}
