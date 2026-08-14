package pl.cuyer.rusthub.presentation.features.raid

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentMapOf
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.SteamPresenceEntry
import pl.cuyer.rusthub.domain.model.SteamUser

/**
 * Outcome of one player's Steam profile lookup.
 *
 * A nullable [SteamUser] used to stand for three different things — in flight, failed, and "Steam
 * has no such profile" — so a successful-but-not-found lookup shimmered forever. Only [Loading]
 * means work is still in flight, and only it may animate.
 */
@Immutable
sealed interface SteamUserLookup {
    /** The resolved profile, or `null` while there is none to show. */
    val user: SteamUser?

    /** A lookup is in flight. The only state the UI is allowed to shimmer. */
    data object Loading : SteamUserLookup {
        override val user: SteamUser? = null
    }

    data class Resolved(override val user: SteamUser) : SteamUserLookup

    /**
     * The lookup finished without a profile — not found, offline with nothing cached, or a failed
     * request. All three render the same static placeholder: from the row's point of view there is
     * nothing left to wait for.
     */
    data object Unresolved : SteamUserLookup {
        override val user: SteamUser? = null
    }
}

@Immutable
data class RaidDetailState(
    val raid: Raid,
    val formattedRaidDateTime: String = "",
    val timeToRaidText: String = "",
    val users: ImmutableMap<String, SteamUserLookup> = persistentMapOf(),
    val presence: ImmutableMap<String, ImmutableList<SteamPresenceEntry>> = persistentMapOf(),
    val presenceWindowHours: Int = 24,
    val presenceWindowLabel: String = "",
    val presenceFromEpochSeconds: Long = 0L,
    val presenceToEpochSeconds: Long = 0L,
    /** The served rows are ones the backend already considers out of date. */
    val isPresenceStale: Boolean = false,
    /** The backend has scheduled a collection pass, so more samples arrive on their own. */
    val isPresenceRefreshQueued: Boolean = false,
    /** Epoch seconds of that pass, when the backend commits to a time. */
    val presenceNextRefreshAtEpochSeconds: Long? = null,
    /**
     * The three fields above rendered as a sentence, `null` when the backend claims full coverage.
     * Formatted in the view model like [presenceWindowLabel], so every host — including one with
     * no Compose resources — gets the same copy, and so the countdown can be re-rendered on the
     * same minute tick that drives the raid countdown.
     */
    val presenceCoverageLabel: String? = null,
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isConnected: Boolean = true,
    val isDeleting: Boolean = false,
    /**
     * The last refresh failed while online. Distinct from [isConnected]: an offline device already
     * has its own banner, whereas a 5xx or a timeout was previously indistinguishable from a
     * successful empty response.
     */
    val hasPresenceError: Boolean = false,
)
