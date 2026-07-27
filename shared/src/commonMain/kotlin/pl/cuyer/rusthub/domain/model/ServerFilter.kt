package pl.cuyer.rusthub.domain.model

import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.util.StringProvider
import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
@Immutable
enum class ServerFilter {
    ALL,
    FAVOURITES,
    SUBSCRIBED,

    /**
     * UI-only shortcut for "what wipes next". The backend has no such filter,
     * so [FilterUi.toDomain] translates it to ALL + [Order.NEXT_WIPE] before
     * the query leaves the app.
     */
    WIPING_SOON;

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
        ServerFilter.WIPING_SOON -> stringProvider.get(SharedRes.strings.wiping_soon)
    }
