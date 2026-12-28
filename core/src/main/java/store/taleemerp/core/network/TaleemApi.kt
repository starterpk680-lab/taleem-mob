package store.taleemerp.core.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/** TaleemERP API v1 (see the backend's routes/api.php). */
interface TaleemApi {
    @GET("api/v1/schools")
    suspend fun searchSchools(@Query("q") query: String): DataList<School>

    @GET("api/v1/schools/{slug}")
    suspend fun school(@Path("slug") slug: String): DataItem<School>

    @POST("api/v1/auth/login")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    /** "Forgot password": the answer never says whether the login exists. */
    @POST("api/v1/auth/forgot")
    suspend fun forgotPassword(@Body body: ForgotRequest): MessageResponse

    /** One-time link that opens a page of the school's website, signed in. */
    @POST("api/v1/web-link")
    suspend fun webLink(@Body body: WebLinkRequest): WebLinkResponse

    @POST("api/v1/auth/logout")
    suspend fun logout(@Header("Authorization") bearer: String): MessageResponse

    @POST("api/v1/auth/password")
    suspend fun changePassword(@Body body: PasswordRequest): MessageResponse

    /** Returns 304 with no body when nothing changed since [etag]. */
    @GET("api/v1/me")
    suspend fun me(@Header("If-None-Match") etag: String?): Response<Me>

    @GET("api/v1/devices")
    suspend fun devices(): DataList<Device>

    @DELETE("api/v1/devices/{id}")
    suspend fun signOutDevice(@Path("id") id: Long): MessageResponse

    /** Saves this phone's Firebase address on the sign-in whose token is given (each school account has its own). */
    @PUT("api/v1/devices/current/push-token")
    suspend fun pushToken(@Header("Authorization") bearer: String, @Body body: PushTokenRequest): PushResponse

    @DELETE("api/v1/devices/current/push-token")
    suspend fun forgetPushToken(): PushResponse

    @POST("api/v1/notifications/read")
    suspend fun markRead(@Body body: ReadRequest): ReadResponse

    @PUT("api/v1/me/preferences")
    suspend fun preferences(@Body body: Preferences): PreferencesResponse
}
