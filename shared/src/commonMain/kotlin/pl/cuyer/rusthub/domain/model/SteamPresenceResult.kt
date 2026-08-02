package pl.cuyer.rusthub.domain.model

/**
 * Presence rows plus the backend's own coverage signal, shaped after
 * [SteamPlayerSearchResponse].
 *
 * The wire has always carried these three fields and the client parsed then dropped them, which
 * left "this window has not been collected yet" indistinguishable from "this player was genuinely
 * never seen" — the screen could only say the misleading "No activity data yet".
 */
data class SteamPresenceResult(
    val entries: List<SteamPresenceEntry>,
    /** The rows served are ones the backend already considers out of date. */
    val stale: Boolean,
    /** A collection pass is scheduled, so more rows arrive without any user action. */
    val refreshQueued: Boolean,
    /** Epoch seconds of that pass, when the backend commits to a time. */
    val nextRefreshAt: Long?,
)
