package pl.cuyer.rusthub.domain.model

import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.util.StringProvider
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
@Immutable
enum class Order {
    WIPE,
    RANK,
    PLAYER_COUNT,
    NEXT_WIPE;

    companion object {
        /**
         * Orders offered in the filter sheet.
         *
         * [NEXT_WIPE] is deliberately excluded: it is only reachable through the
         * "Wiping soon" preset (`ServerQuery.resolvePresets`), which owns the
         * sort for as long as that tab is active. Picking it as a standalone
         * sort caused issues, so the constant stays for the preset and for
         * decoding filters persisted by older builds, but it is no longer
         * user-selectable.
         */
        val selectable: List<Order> = entries.filterNot { it == NEXT_WIPE }

        fun fromDisplayName(displayName: String, stringProvider: StringProvider): Order? {
            return Order.entries.firstOrNull { it.displayName(stringProvider) == displayName }
        }
    }
}

fun Order.displayName(stringProvider: StringProvider): String =
    when (this) {
        Order.WIPE -> stringProvider.get(SharedRes.strings.last_wipe)
        Order.RANK -> stringProvider.get(SharedRes.strings.ranking)
        Order.PLAYER_COUNT -> stringProvider.get(SharedRes.strings.player_count)
        Order.NEXT_WIPE -> stringProvider.get(SharedRes.strings.closest_wipe)
    }
