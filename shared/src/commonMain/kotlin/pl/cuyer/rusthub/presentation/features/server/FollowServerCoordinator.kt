package pl.cuyer.rusthub.presentation.features.server

import androidx.compose.runtime.Immutable
import dev.icerock.moko.permissions.PermissionsController
import kotlinx.coroutines.flow.collectLatest
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.exception.FavoriteLimitException
import pl.cuyer.rusthub.domain.exception.SubscriptionLimitException
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.usecase.ToggleActionResult
import pl.cuyer.rusthub.domain.usecase.ToggleFavouriteUseCase
import pl.cuyer.rusthub.domain.usecase.ToggleSubscriptionUseCase
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarEvent
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.NotificationPermissionResult
import pl.cuyer.rusthub.util.ReviewPromptCoordinator
import pl.cuyer.rusthub.util.ReviewTrigger
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.catchAndLog
import pl.cuyer.rusthub.util.resolveNotificationPermission

/**
 * What the caller knows about a server when the follow control is used.
 *
 * [isSubscribed] and [hasWipeSchedule] are nullable because the two entry
 * points know different amounts: the detail screen has the whole server, a list
 * row has only what the paged UI model carries. Unknown is deliberately *not*
 * treated as a reason to go and fetch the rest — see [FollowServerCoordinator].
 */
@Immutable
data class FollowRequest(
    val serverId: Long,
    val serverName: String,
    /** Current state of the control, i.e. whether this is an unfollow. */
    val isFollowing: Boolean,
    /** Whether the wipe alert is already armed; null when the caller cannot tell. */
    val isSubscribed: Boolean?,
    /** Whether a wipe schedule is known; null when the caller cannot tell. */
    val hasWipeSchedule: Boolean?,
)

/**
 * What the caller still has to do after the policy has run.
 *
 * Everything the two screens say identically is already said by the
 * coordinator; what is left here is what only the host can do — refresh its own
 * state, put up a dialog, or offer an upsell that navigates somewhere
 * screen-specific.
 */
@Immutable
data class FollowOutcome(
    /** The bookmark half landed, so any cached view of it is now stale. */
    val changed: Boolean,
    /** A free-tier ceiling the user ran into; the caller owns the upsell snackbar. */
    val limitReached: AnalyticsEvent.Limit? = null,
    /** The caller should put up the notification-info dialog. */
    val needsNotificationInfo: Boolean = false,
)

/** Result of one half of the control on its own. */
@Immutable
sealed interface ToggleOutcome {
    @Immutable
    data object Succeeded : ToggleOutcome

    /** Refused; the reason has already been shown. */
    @Immutable
    data object Failed : ToggleOutcome

    @Immutable
    data class LimitReached(val limit: AnalyticsEvent.Limit) : ToggleOutcome
}

/**
 * The merged bookmark-and-alert policy, in exactly one place.
 *
 * Favouriting used to notify nobody and the wipe alert was a second, separate
 * opt-in; one control now means both. Two screens drive that control — the row
 * in the server list and the detail screen's overflow — and they must not
 * drift, so neither of them owns the rules:
 *
 * 1. Following must never fail outright. The favourite is the source of truth
 *    for the concept and is stored first; the alert is layered on top as best
 *    effort, and nothing else runs if the favourite did not land.
 * 2. The alert is only armed for a server with a known wipe schedule, because
 *    there is nothing to alert about otherwise.
 * 3. A server with no known schedule - most of the catalogue, and *every* list
 *    row, whose UI model carries no `nextWipe` - is followed just the same
 *    rather than refused, and picks up its alert once a schedule is detected.
 *    An unknown schedule is therefore treated as an absent one: guessing wrong
 *    the other way would demand notification permission for nothing.
 * 4. Unfollowing drops the alert along with the bookmark.
 */
class FollowServerCoordinator(
    private val toggleFavouriteUseCase: ToggleFavouriteUseCase,
    private val toggleSubscriptionUseCase: ToggleSubscriptionUseCase,
    private val permissionsController: PermissionsController,
    private val snackbarController: SnackbarController,
    private val stringProvider: StringProvider,
    private val reviewPromptCoordinator: ReviewPromptCoordinator,
    private val analytics: AppAnalytics,
) {

    /** The merged control: follow (and try to arm the alert) or unfollow. */
    suspend fun toggleFollow(request: FollowRequest): FollowOutcome {
        // The follow control owns every message on this path, so both halves
        // stay silent and the vocabulary stays "follow", never "favourite".
        val bookmark = runFavouriteToggle(
            id = request.serverId,
            serverName = request.serverName,
            add = !request.isFollowing,
            announce = false,
        )
        if (bookmark !is ToggleOutcome.Succeeded) {
            return FollowOutcome(
                changed = false,
                limitReached = (bookmark as? ToggleOutcome.LimitReached)?.limit,
            )
        }

        if (request.isFollowing) {
            // Unfollowing drops the alert along with the bookmark. A caller
            // that cannot tell whether the alert was armed still asks for it to
            // go, quietly: the unfollow itself has already succeeded and is
            // what the user asked for, so a failure here is not worth a message.
            when (request.isSubscribed) {
                true -> runSubscriptionToggle(request.serverId, subscribed = false, announce = false)
                null -> runSubscriptionToggle(
                    id = request.serverId,
                    subscribed = false,
                    announce = false,
                    reportErrors = false,
                )
                false -> Unit
            }
            sendMessage(
                stringProvider.get(SharedRes.strings.unfollowed_server, request.serverName)
            )
            return FollowOutcome(changed = true)
        }

        if (request.hasWipeSchedule != true) {
            sendMessage(stringProvider.get(SharedRes.strings.following_watching_for_schedule))
            return FollowOutcome(changed = true)
        }

        return when (permissionsController.resolveNotificationPermission()) {
            NotificationPermissionResult.GRANTED -> {
                val alert = if (request.isSubscribed == true) {
                    ToggleOutcome.Succeeded
                } else {
                    runSubscriptionToggle(request.serverId, subscribed = true, announce = false)
                }
                // Only promise the alert once it is actually on: a refused
                // subscription (a hit limit, say) has already said why, and the
                // follow itself stands either way.
                if (alert is ToggleOutcome.Succeeded) {
                    sendMessage(stringProvider.get(SharedRes.strings.following_with_alerts))
                }
                FollowOutcome(
                    changed = true,
                    limitReached = (alert as? ToggleOutcome.LimitReached)?.limit,
                )
            }

            NotificationPermissionResult.DENIED_ALWAYS -> {
                permissionsController.openAppSettings()
                FollowOutcome(changed = true)
            }

            NotificationPermissionResult.DENIED ->
                FollowOutcome(changed = true, needsNotificationInfo = true)
        }
    }

    /**
     * Arms the alert on its own, in subscription vocabulary.
     *
     * The one caller is the notification-info dialog's confirm button, which is
     * reached from [toggleFollow] having asked for permission and been told
     * "not now".
     */
    suspend fun armAlert(serverId: Long, hasWipeSchedule: Boolean?): FollowOutcome {
        if (hasWipeSchedule != true) {
            sendMessage(stringProvider.get(SharedRes.strings.no_wipe_for_subscription))
            return FollowOutcome(changed = false)
        }
        return when (permissionsController.resolveNotificationPermission()) {
            NotificationPermissionResult.GRANTED -> {
                val alert = runSubscriptionToggle(serverId, subscribed = true, announce = true)
                FollowOutcome(
                    changed = alert is ToggleOutcome.Succeeded,
                    limitReached = (alert as? ToggleOutcome.LimitReached)?.limit,
                )
            }

            NotificationPermissionResult.DENIED_ALWAYS -> {
                permissionsController.openAppSettings()
                FollowOutcome(changed = false)
            }

            NotificationPermissionResult.DENIED ->
                FollowOutcome(changed = false, needsNotificationInfo = true)
        }
    }

    /** The bookmark half on its own, in favourite vocabulary. */
    suspend fun setFavourite(serverId: Long, serverName: String, add: Boolean): ToggleOutcome =
        runFavouriteToggle(id = serverId, serverName = serverName, add = add, announce = true)

    /**
     * Runs the favourite toggle to completion and reports how it went.
     *
     * The follow control needs both halves of that: it may only arm the alert
     * once the bookmark is actually stored, and it replaces the per-half
     * snackbars with a single message - hence [announce].
     */
    private suspend fun runFavouriteToggle(
        id: Long,
        serverName: String,
        add: Boolean,
        announce: Boolean,
    ): ToggleOutcome {
        var outcome: ToggleOutcome = ToggleOutcome.Failed
        toggleFavouriteUseCase(id, add)
            .catchAndLog { sendMessage(favouriteErrorMessage(add)) }
            .collectLatest { result ->
                when (result) {
                    is ToggleActionResult.Success, is ToggleActionResult.Queued -> {
                        outcome = ToggleOutcome.Succeeded
                        if (announce) {
                            sendMessage(
                                if (add) {
                                    stringProvider.get(
                                        SharedRes.strings.added_to_favourites,
                                        serverName
                                    )
                                } else {
                                    stringProvider.get(
                                        SharedRes.strings.removed_from_favourites,
                                        serverName
                                    )
                                }
                            )
                        }
                        if (result is ToggleActionResult.Success && add) {
                            analytics.log(AnalyticsEvent.FavouriteAdded(id))
                            reviewPromptCoordinator.onPositiveInteraction(
                                ReviewTrigger.SERVER_FAVOURITED
                            )
                        }
                        if (result is ToggleActionResult.Queued) {
                            sendMessage(stringProvider.get(SharedRes.strings.will_sync_when_online))
                        }
                    }

                    is ToggleActionResult.Error -> outcome = when (result.exception) {
                        is FavoriteLimitException ->
                            ToggleOutcome.LimitReached(AnalyticsEvent.Limit.FAVOURITE)

                        else -> {
                            sendMessage(favouriteErrorMessage(add))
                            ToggleOutcome.Failed
                        }
                    }
                }
            }
        return outcome
    }

    /**
     * @see runFavouriteToggle - same split, for the alert half of following.
     * @param reportErrors false on a best-effort teardown, where the user has
     * already got what they asked for and an error would only confuse.
     */
    private suspend fun runSubscriptionToggle(
        id: Long,
        subscribed: Boolean,
        announce: Boolean,
        reportErrors: Boolean = true,
    ): ToggleOutcome {
        var outcome: ToggleOutcome = ToggleOutcome.Failed
        toggleSubscriptionUseCase(id, subscribed)
            .catchAndLog { if (reportErrors) sendMessage(subscriptionErrorMessage(subscribed)) }
            .collectLatest { result ->
                when (result) {
                    is ToggleActionResult.Success, is ToggleActionResult.Queued -> {
                        outcome = ToggleOutcome.Succeeded
                        if (announce) {
                            sendMessage(
                                if (subscribed) {
                                    stringProvider.get(SharedRes.strings.subscribed_to_notifications)
                                } else {
                                    stringProvider.get(SharedRes.strings.unsubscribed_from_notifications)
                                }
                            )
                        }
                        if (result is ToggleActionResult.Success && subscribed) {
                            analytics.log(AnalyticsEvent.NotificationSubscribed(id))
                            reviewPromptCoordinator.onPositiveInteraction(
                                ReviewTrigger.SERVER_NOTIFICATIONS_ENABLED
                            )
                        }
                        if (result is ToggleActionResult.Queued && reportErrors) {
                            sendMessage(stringProvider.get(SharedRes.strings.will_sync_when_online))
                        }
                    }

                    is ToggleActionResult.Error -> outcome = when (result.exception) {
                        is SubscriptionLimitException ->
                            ToggleOutcome.LimitReached(AnalyticsEvent.Limit.NOTIFICATION)

                        else -> {
                            if (reportErrors) sendMessage(subscriptionErrorMessage(subscribed))
                            ToggleOutcome.Failed
                        }
                    }
                }
            }
        return outcome
    }

    private fun favouriteErrorMessage(add: Boolean): String = stringProvider.get(
        if (add) SharedRes.strings.error_add_favourite
        else SharedRes.strings.error_remove_favourite
    )

    private fun subscriptionErrorMessage(subscribed: Boolean): String = stringProvider.get(
        if (subscribed) SharedRes.strings.error_subscribe_notifications
        else SharedRes.strings.error_unsubscribe_notifications
    )

    private suspend fun sendMessage(message: String) {
        snackbarController.sendEvent(
            SnackbarEvent(message = message, duration = Duration.SHORT)
        )
    }
}
