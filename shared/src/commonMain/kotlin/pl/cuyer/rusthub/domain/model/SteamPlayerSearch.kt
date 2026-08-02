package pl.cuyer.rusthub.domain.model

enum class SteamPlayerSearchStatus {
    FOUND,
    AMBIGUOUS,
    NOT_FOUND,
    UNAVAILABLE,
}

data class SteamPlayerQueryResult(
    val query: String,
    val status: SteamPlayerSearchStatus,
    val candidates: List<SteamUser>,
)

data class SteamPlayerSearchResponse(
    val players: List<SteamUser>,
    val results: List<SteamPlayerQueryResult>,
    val stale: Boolean,
    val refreshQueued: Boolean,
    val nextRefreshAt: Long?,
)
