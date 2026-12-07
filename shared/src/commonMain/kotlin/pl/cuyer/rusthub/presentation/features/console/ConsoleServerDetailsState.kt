package pl.cuyer.rusthub.presentation.features.console

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.ConsoleServer

@Immutable
data class ConsoleServerDetailsState(
    val hashId: String,
    val serverName: String,
    val server: ConsoleServer? = null,
    val isLoading: Boolean = true,
    val isUnavailable: Boolean = false,
    val hasError: Boolean = false,
    val isFollowInProgress: Boolean = false,
    val followOverride: Boolean? = null,
    val wipeAlertPrompt: ConsoleWipeAlertPrompt? = null,
    /** Display name per monument slug: the app's translated name, else one built from the slug. */
    val monumentNames: Map<String, String> = emptyMap(),
    val isConnected: Boolean = true,
    /** A pull-to-refresh over a page already on screen; [isLoading] is the first load. */
    val isRefreshing: Boolean = false,
) {
    val isFollowing: Boolean
        get() = followOverride ?: server?.isFavorite == true
}
