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
     * UI-only shortcut for "what wipes next". The backend has no such filter.
     *
     * It IS persisted like any other chip - what must not happen is it reaching
     * the API or a cache key unresolved. [ServerQuery.resolvePresets] expands it
     * to ALL + [Order.NEXT_WIPE], and every consumer that derives a cache key or
     * builds a request has to call that first. Two places do: the pager and the
     * result-count observer.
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
