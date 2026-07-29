package pl.cuyer.rusthub.util

import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

enum class ReviewTrigger(val weight: Int) {
    // Fired when a details screen (server/item/monument) is opened — the one
    // thing virtually every user does, so the prompt can actually surface.
    CONTENT_BROWSED(weight = 1),
    SERVER_FAVOURITED(weight = 2),
    SERVER_NOTIFICATIONS_ENABLED(weight = 2),
    RAID_CREATED(weight = 2),
    SUBSCRIPTION_PURCHASE_COMPLETED(weight = 3),
}

class ReviewPromptCoordinator(
    private val reviewRequester: ReviewRequester,
    private val reviewPromptStorage: ReviewPromptStorage,
    private val analytics: AppAnalytics,
) {
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Guarded by [mutex]; true while a store review request is running in [scope].
    private var requestInFlight = false

    suspend fun onPositiveInteraction(trigger: ReviewTrigger) {
        mutex.withLock {
            val currentState = reviewPromptStorage.getState()
            val updatedCount = currentState.positiveInteractionCount + trigger.weight

            reviewPromptStorage.setState(
                currentState.copy(positiveInteractionCount = updatedCount)
            )

            if (requestInFlight || !shouldRequestReview(currentState, updatedCount)) return

            requestInFlight = true
            launchReviewRequest(trigger = trigger, consumedCount = updatedCount)
        }
    }

    // On Android launchReview suspends until the review dialog is dismissed, so
    // the request must run in the coordinator's own scope: callers fire triggers
    // inline from flows that gate screen state and navigation, and must not stay
    // suspended (nor keep [mutex] held) for the dialog's lifetime.
    private fun launchReviewRequest(trigger: ReviewTrigger, consumedCount: Int) {
        scope.launch {
            val triggerName = trigger.name.lowercase()
            analytics.log(AnalyticsEvent.ReviewPromptRequested(triggerName))

            val start = TimeSource.Monotonic.markNow()
            val requested = if (BuildType.isDebug) {
                reviewRequester.requestTestReview()
            } else {
                reviewRequester.requestReview()
            }
            val durationMs = start.elapsedNow().inWholeMilliseconds
            val likelyShown =
                durationMs >= LIKELY_SHOWN_MIN_FLOW_DURATION.inWholeMilliseconds

            if (requested) {
                analytics.log(
                    AnalyticsEvent.ReviewPromptFlowCompleted(
                        trigger = triggerName,
                        durationMs = durationMs,
                        likelyShown = likelyShown,
                    )
                )
            } else {
                analytics.log(AnalyticsEvent.ReviewPromptFlowFailed(triggerName, durationMs))
            }

            try {
                recordRequestOutcome(requested, likelyShown, consumedCount)
            } catch (e: Throwable) {
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                Napier.e("Failed to persist review request outcome", e)
            }
        }
    }

    private suspend fun recordRequestOutcome(
        requested: Boolean,
        likelyShown: Boolean,
        consumedCount: Int,
    ) {
        mutex.withLock {
            requestInFlight = false
            // The failed request keeps the already-persisted count so the next
            // interaction retries.
            if (!requested) return

            val state = reviewPromptStorage.getState()
            reviewPromptStorage.setState(
                state.copy(
                    // A suppressed request showed the user nothing, so it must
                    // not spend their goodwill: keep the count so the next
                    // interaction retries as soon as the short cooldown lapses.
                    // Otherwise consume only the interactions that triggered
                    // this request; ones that arrived while the dialog was up
                    // stay counted.
                    positiveInteractionCount = if (likelyShown) {
                        (state.positiveInteractionCount - consumedCount).coerceAtLeast(0)
                    } else {
                        state.positiveInteractionCount
                    },
                    lastReviewRequestEpochMillis = Clock.System.now().toEpochMilliseconds(),
                    lastReviewRequestVersionName = AppInfo.versionName,
                    lastReviewRequestSuppressed = !likelyShown,
                )
            )
        }
    }

    private fun shouldRequestReview(
        currentState: ReviewPromptState,
        positiveInteractionCount: Int,
    ): Boolean {
        // No once-per-version gate: requesting is cheap and the Play/App Store
        // in-app review APIs apply their own display quota, so an unlucky user
        // (dialog suppressed by the quota) gets another chance after the
        // cooldown instead of waiting for the next app release.
        if (positiveInteractionCount < MIN_POSITIVE_INTERACTIONS_BEFORE_PROMPT) return false

        val lastReviewRequestEpochMillis = currentState.lastReviewRequestEpochMillis
        if (lastReviewRequestEpochMillis <= 0L) return true

        // The long cooldown exists to not pester someone who already saw the
        // dialog. A request the store silently swallowed showed them nothing,
        // so charging them the full 30 days for it means one unlucky call can
        // cost the only realistic window to ever collect their review.
        val cooldown = if (currentState.lastReviewRequestSuppressed) {
            SUPPRESSED_REQUEST_COOLDOWN
        } else {
            REVIEW_REQUEST_COOLDOWN
        }

        val elapsedMillis = Clock.System.now().toEpochMilliseconds() - lastReviewRequestEpochMillis
        return elapsedMillis >= cooldown.inWholeMilliseconds
    }

    private companion object {
        const val MIN_POSITIVE_INTERACTIONS_BEFORE_PROMPT = 3
        val REVIEW_REQUEST_COOLDOWN = 30.days

        // Long enough that a persistently quota-blocked user is not retried on
        // every session, short enough that the prompt is not lost for a month.
        val SUPPRESSED_REQUEST_COOLDOWN = 3.days

        // The store APIs never report whether the dialog was displayed; a flow
        // finishing faster than this was almost certainly quota-suppressed
        // (or FakeReviewManager, which completes instantly and shows no UI).
        val LIKELY_SHOWN_MIN_FLOW_DURATION = 1.seconds
    }
}


