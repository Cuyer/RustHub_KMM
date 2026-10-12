package pl.cuyer.rusthub.domain.model

import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.closest_wipe
import pl.cuyer.rusthub.last_wipe
import pl.cuyer.rusthub.player_count
import pl.cuyer.rusthub.ranking
import pl.cuyer.rusthub.util.StringProvider
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * A single sort key. Requests carry a list of these ([ServerQuery.orders]) in
 * priority order; an empty list means the backend default ([WIPE], most
 * recently wiped first).
 */
@Serializable
@Immutable
enum class Order {
    WIPE,
    RANK,
    PLAYER_COUNT,
    NEXT_WIPE;

    companion object {
        /**
         * Orders offered as sort chips, in display order. [WIPE] is absent on
         * purpose: it is what the backend falls back to when no sort is sent,
         * so a chip for it would only be a second way to spell "no selection".
         * The sheet references chips by index into this list.
         */
        val selectable: List<Order> = entries.filterNot { it == WIPE }
    }
}

fun Order.displayName(stringProvider: StringProvider): String =
    when (this) {
        Order.WIPE -> stringProvider.get(SharedRes.strings.last_wipe)
        Order.RANK -> stringProvider.get(SharedRes.strings.ranking)
        Order.PLAYER_COUNT -> stringProvider.get(SharedRes.strings.player_count)
        Order.NEXT_WIPE -> stringProvider.get(SharedRes.strings.closest_wipe)
    }
