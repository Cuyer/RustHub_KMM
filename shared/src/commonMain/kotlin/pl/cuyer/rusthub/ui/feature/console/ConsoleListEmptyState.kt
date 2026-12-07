package pl.cuyer.rusthub.ui.feature.console

import androidx.compose.runtime.Composable
import dev.icerock.moko.resources.compose.stringResource
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.browse_all_servers
import pl.cuyer.rusthub.console_no_favourites
import pl.cuyer.rusthub.domain.model.ConsoleListTab
import pl.cuyer.rusthub.no_servers_available
import pl.cuyer.rusthub.no_servers_available_offline
import pl.cuyer.rusthub.refresh
import pl.cuyer.rusthub.ui.designsystem.ListStateMessage

/** Which message an empty console list shows. */
enum class ConsoleListEmpty { NO_FOLLOWS, OFFLINE, NO_RESULTS }

/**
 * Offline comes first: with no connection an empty tab only says the cache has no rows for
 * it, not that the player follows nothing. An empty Favourites tab online is not a failure
 * to load, so it points at the catalogue instead of offering a refresh, as on PC.
 */
fun consoleListEmpty(tab: ConsoleListTab, isConnected: Boolean): ConsoleListEmpty = when {
    !isConnected -> ConsoleListEmpty.OFFLINE
    tab == ConsoleListTab.FAVOURITES -> ConsoleListEmpty.NO_FOLLOWS
    else -> ConsoleListEmpty.NO_RESULTS
}

@Composable
internal fun ConsoleListEmptyMessage(
    kind: ConsoleListEmpty,
    onRefresh: () -> Unit,
    onBrowseAll: () -> Unit,
) {
    when (kind) {
        // Console's own copy, not PC's no_followed_servers: that one promises an alert
        // before a wipe, which a console server's listing cannot give.
        ConsoleListEmpty.NO_FOLLOWS -> ListStateMessage(
            icon = "(♥‿♥)",
            message = stringResource(SharedRes.strings.console_no_favourites),
            actionLabel = stringResource(SharedRes.strings.browse_all_servers),
            onAction = onBrowseAll,
        )
        ConsoleListEmpty.OFFLINE -> ListStateMessage(
            icon = "( •_•)?",
            message = stringResource(SharedRes.strings.no_servers_available_offline),
            actionLabel = stringResource(SharedRes.strings.refresh),
            onAction = onRefresh,
        )
        ConsoleListEmpty.NO_RESULTS -> ListStateMessage(
            icon = "( •_•)?",
            message = stringResource(SharedRes.strings.no_servers_available),
            actionLabel = stringResource(SharedRes.strings.refresh),
            onAction = onRefresh,
        )
    }
}
