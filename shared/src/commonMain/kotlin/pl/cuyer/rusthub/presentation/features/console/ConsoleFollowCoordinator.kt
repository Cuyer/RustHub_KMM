package pl.cuyer.rusthub.presentation.features.console

import androidx.compose.runtime.Immutable
import dev.icerock.moko.permissions.Permission
import dev.icerock.moko.permissions.PermissionsController
import dev.icerock.moko.permissions.notifications.REMOTE_NOTIFICATION
import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.console_following_detected_wipe
import pl.cuyer.rusthub.domain.exception.FavoriteLimitException
import pl.cuyer.rusthub.domain.usecase.GetUserPreferencesUseCase
import pl.cuyer.rusthub.domain.usecase.SetWipeAlertPromptShownUseCase
import pl.cuyer.rusthub.domain.usecase.ToggleConsoleFavouriteUseCase
import pl.cuyer.rusthub.error_add_favourite
import pl.cuyer.rusthub.error_remove_favourite
import pl.cuyer.rusthub.following_alerts_off
import pl.cuyer.rusthub.presentation.features.server.WipeAlertPromptResult
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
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
) {
    suspend fun toggleFollow(request: ConsoleFollowRequest): ConsoleFollowOutcome {
        val result = try {
            toggleConsoleFavouriteUseCase(request.hashId, !request.isFollowing).first()
        } catch (e: Throwable) {
            e.rethrowIfCancellation()
            Result.Error(e)
        }
        if (result is Result.Error) {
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

        if (request.isFollowing) {
            sendMessage(stringProvider.get(SharedRes.strings.unfollowed_server, request.serverName))
            return ConsoleFollowOutcome(changed = true)
        }
        if (!permissionsController.isPermissionGranted(Permission.REMOTE_NOTIFICATION)) {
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
        return when (permissionsController.resolveNotificationPermission()) {
            NotificationPermissionResult.GRANTED -> {
                sendMessage(stringProvider.get(SharedRes.strings.console_following_detected_wipe))
                WipeAlertPromptResult.Allowed()
            }
            NotificationPermissionResult.DENIED_ALWAYS -> WipeAlertPromptResult.Blocked
            NotificationPermissionResult.DENIED -> {
                sendMessage(stringProvider.get(SharedRes.strings.following_alerts_off))
                WipeAlertPromptResult.Declined
            }
        }
    }

    suspend fun dismissWipeAlertPrompt() = setWipeAlertPromptShownUseCase()

    fun openSystemSettings() = permissionsController.openAppSettings()

    private suspend fun sendMessage(message: String) {
        snackbarController.sendEvent(SnackbarEvent(message = message, duration = Duration.SHORT))
    }
}
