package pl.cuyer.rusthub.domain.model

import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.util.StringProvider
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * A single sort key. Requests carry a list of these ([ServerQuery.orders]) in
 * priority order; the sheet offers all of them as multi-select chips, with
 * [WIPE] and [NEXT_WIPE] mutually exclusive because they contradict each other
 * (most recently wiped first vs. wiping next first).
 *
 * The declaration order is a UI contract: the sheet's sort chips are built from
 * [entries] and reference their selection by ordinal.
 */
@Serializable
@Immutable
enum class Order {
    WIPE,
    RANK,
    PLAYER_COUNT,
    NEXT_WIPE;
}

fun Order.displayName(stringProvider: StringProvider): String =
    when (this) {
        Order.WIPE -> stringProvider.get(SharedRes.strings.last_wipe)
        Order.RANK -> stringProvider.get(SharedRes.strings.ranking)
        Order.PLAYER_COUNT -> stringProvider.get(SharedRes.strings.player_count)
        Order.NEXT_WIPE -> stringProvider.get(SharedRes.strings.closest_wipe)
    }
