package pl.cuyer.rusthub.presentation.features.console

import androidx.compose.runtime.Immutable
import dev.icerock.moko.permissions.Permission
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.notifications.REMOTE_NOTIFICATION
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.console_following_detected_wipe
import pl.cuyer.rusthub.domain.exception.FavoriteLimitException
import pl.cuyer.rusthub.domain.exception.NotFoundException
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerCacheDataSource
import pl.cuyer.rusthub.domain.usecase.GetUserPreferencesUseCase
import pl.cuyer.rusthub.domain.usecase.SetWipeAlertPromptShownUseCase
import pl.cuyer.rusthub.domain.usecase.ToggleConsoleFavouriteUseCase
import pl.cuyer.rusthub.error_add_favourite
import pl.cuyer.rusthub.error_remove_favourite
import pl.cuyer.rusthub.following_alerts_off
import pl.cuyer.rusthub.notifications_blocked_open_settings
import pl.cuyer.rusthub.presentation.features.server.WipeAlertPromptResult
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarAction
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.settings
import pl.cuyer.rusthub.unfollowed_server
import pl.cuyer.rusthub.util.NotificationPermissionResult
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.resolveNotificationPermission
import pl.cuyer.rusthub.util.rethrowIfCancellation

@Immutable
data class ConsoleFollowRequest(
    val hashId: String,
    val serverName: String,
    val isFollowing: Boolean,
)

@Immutable
data class ConsoleWipeAlertPrompt(
    val hashId: String,
    val serverName: String,
)

@Immutable
data class ConsoleFollowOutcome(
    val changed: Boolean,
    val limitReached: Boolean = false,
    val wipeAlertPrompt: ConsoleWipeAlertPrompt? = null,
    val alertsOff: Boolean = false,
)

class ConsoleFollowCoordinator(
    private val toggleConsoleFavouriteUseCase: ToggleConsoleFavouriteUseCase,
    private val permissionsController: PermissionsController,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    private val getUserPreferencesUseCase: GetUserPreferencesUseCase,
    private val setWipeAlertPromptShownUseCase: SetWipeAlertPromptShownUseCase,
    private val consoleServerCache: ConsoleServerCacheDataSource,
) {
    private val _follows = MutableStateFlow<Map<String, Boolean>>(emptyMap())

    /**
     * Follow changes committed this session, by hashId. The list and the details screen each
     * hold their own copy of a server; this is how a follow made on one reaches the other at
     * once. The offline cache gets the same change through [ConsoleServerCacheDataSource]. A
     * singleton, so it outlives both view models.
     */
    val follows: StateFlow<Map<String, Boolean>> = _follows.asStateFlow()

    suspend fun toggleFollow(request: ConsoleFollowRequest): ConsoleFollowOutcome {
        val result = try {
            toggleConsoleFavouriteUseCase(request.hashId, !request.isFollowing).first()
        } catch (e: Throwable) {
            e.rethrowIfCancellation()
            Result.Error(e)
        }
        // The backend answers 404 to an unfollow it has nothing to delete for: the follow is
        // already gone (changed on another screen or device, or a lost response). The state the
        // user asked for holds, and retrying could never succeed.
        val alreadyUnfollowed = request.isFollowing && result is Result.Error && result.exception is NotFoundException
        if (result is Result.Error && !alreadyUnfollowed) {
            if (result.exception is FavoriteLimitException) {
                return ConsoleFollowOutcome(changed = false, limitReached = true)
            }
            sendMessage(
                stringProvider.get(
                    if (request.isFollowing) {
                        SharedRes.strings.error_remove_favourite
                    } else {
                        SharedRes.strings.error_add_favourite
                    },
                ),
            )
            return ConsoleFollowOutcome(changed = false)
        }

        _follows.update { it + (request.hashId to !request.isFollowing) }
        consoleServerCache.onFollowChanged(request.hashId, following = !request.isFollowing)
        if (request.isFollowing) {
            sendMessage(stringProvider.get(SharedRes.strings.unfollowed_server, request.serverName))
            return ConsoleFollowOutcome(changed = true)
        }
        if (!notificationsGranted()) {
            if (!getUserPreferencesUseCase().first().wipeAlertPromptShown) {
                return ConsoleFollowOutcome(
                    changed = true,
                    wipeAlertPrompt = ConsoleWipeAlertPrompt(request.hashId, request.serverName),
                )
            }
            sendMessage(stringProvider.get(SharedRes.strings.following_alerts_off))
            return ConsoleFollowOutcome(changed = true, alertsOff = true)
        }
        sendMessage(stringProvider.get(SharedRes.strings.console_following_detected_wipe))
        return ConsoleFollowOutcome(changed = true)
    }

    suspend fun acceptWipeAlertPrompt(prompt: ConsoleWipeAlertPrompt): WipeAlertPromptResult {
        setWipeAlertPromptShownUseCase()
        val permission = try {
            permissionsController.resolveNotificationPermission()
        } catch (e: Throwable) {
            // No Activity bound to ask from: the follow stands, alerts stay off.
            e.rethrowIfCancellation()
            NotificationPermissionResult.DENIED
        }
        return when (permission) {
            NotificationPermissionResult.GRANTED -> {
                sendMessage(stringProvider.get(SharedRes.strings.console_following_detected_wipe))
                WipeAlertPromptResult.Allowed()
            }
            // The system will not ask again; only Settings can turn alerts on. Same copy and
            // action as the PC list.
            NotificationPermissionResult.DENIED_ALWAYS -> {
                snackbarController.sendEvent(
                    SnackbarEvent(
                        message = stringProvider.get(SharedRes.strings.notifications_blocked_open_settings),
                        action = SnackbarAction(stringProvider.get(SharedRes.strings.settings)) { openSystemSettings() },
                        duration = Duration.LONG,
                    ),
                )
                WipeAlertPromptResult.Blocked
            }
            NotificationPermissionResult.DENIED -> {
                sendMessage(stringProvider.get(SharedRes.strings.following_alerts_off))
                WipeAlertPromptResult.Declined
            }
        }
    }

    suspend fun dismissWipeAlertPrompt() = setWipeAlertPromptShownUseCase()

    fun openSystemSettings() = permissionsController.openAppSettings()

    /**
     * moko waits for a bound Activity and throws when there is none (after a configuration
     * change or process death). Unknown is treated as not granted: the follow already
     * succeeded, and the prompt or the alerts-off note is the honest answer.
     */
    private suspend fun notificationsGranted(): Boolean = try {
        permissionsController.isPermissionGranted(Permission.REMOTE_NOTIFICATION)
    } catch (e: Throwable) {
        e.rethrowIfCancellation()
        false
    }

    private suspend fun sendMessage(message: String) {
        snackbarController.sendEvent(SnackbarEvent(message = message, duration = Duration.SHORT))
    }
}
