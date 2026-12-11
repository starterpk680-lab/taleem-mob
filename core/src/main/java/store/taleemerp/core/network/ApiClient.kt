package store.taleemerp.core.network

import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * HTTP setup tuned for slow and unstable networks (2G/3G):
 * gzip (OkHttp does this automatically), a disk cache that honours the
 * server's ETags, generous but bounded timeouts, and automatic retry on
 * dropped connections. One client is shared by the whole app.
 */
object ApiClient {
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    fun okHttp(
        cacheDir: File,
        userAgent: String,
        token: () -> String?,
        branchId: () -> Long? = { null },
        onUnauthorized: () -> Unit = {},
        extra: List<Interceptor> = emptyList(),
    ): OkHttpClient {
        val headers = Interceptor { chain ->
            val b = chain.request().newBuilder()
                .header("Accept", "application/json")
                .header("User-Agent", userAgent)
            // A request that brings its own sign-in (the outbox sending for another school account)
            // also brings its own branch, and its 401 must not sign out the account on screen.
            val own = chain.request().header("Authorization") != null
            if (!own) {
                token()?.let { b.header("Authorization", "Bearer $it") }
                branchId()?.let { b.header("X-Branch-Id", it.toString()) }
            }
            val response = chain.proceed(b.build())
            if (!own && response.code == 401 && chain.request().url.encodedPath.startsWith("/api/v1/") && !chain.request().url.encodedPath.endsWith("/auth/login")) {
                onUnauthorized()
            }
            response
        }
        return OkHttpClient.Builder()
            .cache(Cache(File(cacheDir, "http"), 10L * 1024 * 1024))
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(headers)
            .apply { extra.forEach { addInterceptor(it) } }
            .build()
    }

    /** Untyped GETs used by the saved-copy cache (see PortalRepository). */
    fun raw(baseUrl: String, client: OkHttpClient): store.taleemerp.core.data.RawApi = Retrofit.Builder()
        .baseUrl(if (baseUrl.endsWith('/')) baseUrl else "$baseUrl/")
        .client(client)
        .build()
        .create(store.taleemerp.core.data.RawApi::class.java)

    fun api(baseUrl: String, client: OkHttpClient): TaleemApi = Retrofit.Builder()
        .baseUrl(if (baseUrl.endsWith('/')) baseUrl else "$baseUrl/")
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(TaleemApi::class.java)
}
