package pl.cuyer.rusthub.domain.model

import kotlin.time.Duration
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

enum class DataSyncState {
    IDLE,
    SYNCING,
    DONE,
    FAILED
}

@OptIn(ExperimentalTime::class)
data class ServerQueryCacheMetadata(
    val cacheKey: String,
    val lastSuccessAt: Instant?,
    val syncState: DataSyncState,
    val activeGeneration: Long,
    val nextPage: Int,
    val endReached: Boolean
)

@OptIn(ExperimentalTime::class)
data class ItemSyncMetadata(
    val language: Language,
    val lastSuccessAt: Instant?,
    val syncState: DataSyncState
)

@OptIn(ExperimentalTime::class)
fun ServerQueryCacheMetadata.isFresh(ttl: Duration, now: Instant): Boolean {
    val lastSuccess = lastSuccessAt ?: return false
    return syncState != DataSyncState.FAILED && now - lastSuccess < ttl
}

@OptIn(ExperimentalTime::class)
fun ItemSyncMetadata.isFresh(ttl: Duration, now: Instant): Boolean {
    val lastSuccess = lastSuccessAt ?: return false
    return syncState != DataSyncState.FAILED && now - lastSuccess < ttl
}
