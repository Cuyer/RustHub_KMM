package pl.cuyer.rusthub.domain.model

import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.all
import pl.cuyer.rusthub.favourites
import pl.cuyer.rusthub.subscribed
import pl.cuyer.rusthub.util.StringProvider
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * The server list tabs, one-to-one with what the backend's `filter` param
 * accepts.
 *
 * "Wiping soon" is deliberately absent. It reads like a fourth tab but it is a
 * sort, not a list: it is carried by [Order.NEXT_WIPE] alone, so there is no
 * value here that a request would have to translate on its way out.
 */
@Serializable
@Immutable
enum class ServerFilter {
    ALL,
    FAVOURITES,
    SUBSCRIBED;

    companion object {
        fun fromDisplayName(displayName: String, stringProvider: StringProvider): ServerFilter? {
            return entries.firstOrNull { it.displayName(stringProvider) == displayName }
        }
    }
}

fun ServerFilter.displayName(stringProvider: StringProvider): String =
    when (this) {
        ServerFilter.ALL -> stringProvider.get(SharedRes.strings.all)
        ServerFilter.FAVOURITES -> stringProvider.get(SharedRes.strings.favourites)
        ServerFilter.SUBSCRIBED -> stringProvider.get(SharedRes.strings.subscribed)
    }
