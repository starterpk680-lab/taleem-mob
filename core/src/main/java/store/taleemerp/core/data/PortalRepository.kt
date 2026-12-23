package store.taleemerp.core.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.KSerializer
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Url
import store.taleemerp.core.network.ApiClient
import store.taleemerp.core.network.ApiError
import store.taleemerp.core.network.AttendanceMonth
import store.taleemerp.core.network.DiaryPage
import store.taleemerp.core.network.ExamResult
import store.taleemerp.core.network.FeesPage
import store.taleemerp.core.network.HomeworkPage
import store.taleemerp.core.network.ListOf
import store.taleemerp.core.network.NoticeItem
import store.taleemerp.core.network.Period
import store.taleemerp.core.network.PortalSummary

/** Raw GET with ETag, so any screen can be cached the same way. */
interface RawApi {
    @GET
    suspend fun get(@Url url: String, @Header("If-None-Match") etag: String?): Response<ResponseBody>
}

/**
 * Parent / student data with "saved copy first, then refresh":
 * every load emits the saved copy immediately (if any), then asks the server
 * with the saved ETag. Unchanged → 304, almost no data used on 2G.
 *
 * Reading the saved copy and turning JSON into data happens on [work], never on the main
 * thread: a big class list takes long enough to parse on a cheap phone to make the app stutter.
 */
class PortalRepository(
    private val raw: RawApi,
    private val snapshots: SnapshotStore,
    private val work: CoroutineDispatcher = Dispatchers.IO,
    private val accountKey: suspend () -> String?,
) {

    /** Any screen's data: saved copy first, then the server (ETag). Used by the teacher screens too. */
    fun <T> load(path: String, serializer: KSerializer<T>, refresh: Boolean = true): Flow<Resource<T>> = flow<Resource<T>> {
        val account = accountKey() ?: run {
            emit(Resource(error = ApiError.Unauthorized().message))
            return@flow
        }
        val saved = snapshots.read(account, path)
        val cached = saved?.let { runCatching { ApiClient.json.decodeFromString(serializer, it.body) }.getOrNull() }
        emit(Resource(data = cached, loading = refresh, savedAt = saved?.savedAt, fromCache = cached != null))
        if (!refresh) return@flow
        try {
            val res = raw.get(path, if (cached != null) saved?.etag else null)
            when {
                res.code() == 304 && cached != null && saved != null -> {
                    val now = System.currentTimeMillis()
                    snapshots.write(account, path, saved.copy(savedAt = now))
                    emit(Resource(data = cached, savedAt = now))
                }
                res.isSuccessful -> {
                    val body = res.body()?.string().orEmpty()
                    val fresh = ApiClient.json.decodeFromString(serializer, body)
                    val now = System.currentTimeMillis()
                    snapshots.write(account, path, SnapshotStore.Snapshot(res.headers()["ETag"], now, body))
                    emit(Resource(data = fresh, savedAt = now))
                }
                else -> throw ApiError.fromHttp(res.code(), res.errorBody()?.string())
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (t: Throwable) {
            emit(Resource(data = cached, error = ApiError.from(t).message, savedAt = saved?.savedAt, fromCache = cached != null))
        }
    }.flowOn(work)

    fun summary(child: Long) = load("api/v1/portal/children/$child/summary", PortalSummary.serializer())
    fun diary(child: Long, before: String? = null) = load("api/v1/portal/children/$child/diary" + (before?.let { "?before=$it" } ?: ""), DiaryPage.serializer())
    fun homework(child: Long) = load("api/v1/portal/children/$child/homework", HomeworkPage.serializer())
    fun attendance(child: Long, month: String) = load("api/v1/portal/children/$child/attendance?month=$month", AttendanceMonth.serializer())
    fun results(child: Long) = load("api/v1/portal/children/$child/results", ListOf.serializer(ExamResult.serializer()))
    fun fees(child: Long) = load("api/v1/portal/children/$child/fees", FeesPage.serializer())
    fun timetable(child: Long) = load("api/v1/portal/children/$child/timetable", ListOf.serializer(Period.serializer()))
    fun notices() = load("api/v1/portal/notices", ListOf.serializer(NoticeItem.serializer()))
    fun notifications(beforeId: Long? = null) = load("api/v1/notifications" + (beforeId?.let { "?before_id=$it" } ?: ""), store.taleemerp.core.network.NotificationsPage.serializer())
}
