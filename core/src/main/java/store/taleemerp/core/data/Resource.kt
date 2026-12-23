package store.taleemerp.core.data

import androidx.compose.runtime.Immutable

/**
 * What a screen shows: the data (saved or fresh), whether a refresh is
 * running, the last error, and when the data was last confirmed by the server.
 */
@Immutable
data class Resource<T>(
    val data: T? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val savedAt: Long? = null,
    val fromCache: Boolean = false,
)
