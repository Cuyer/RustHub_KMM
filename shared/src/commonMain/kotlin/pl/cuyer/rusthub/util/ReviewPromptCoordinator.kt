package pl.cuyer.rusthub.util

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

enum class ReviewTrigger(val weight: Int) {
    SERVER_FAVOURITED(weight = 1),
    SERVER_NOTIFICATIONS_ENABLED(weight = 1),
    RAID_CREATED(weight = 1),
    SUBSCRIPTION_PURCHASE_COMPLETED(weight = 2),
}

class ReviewPromptCoordinator(
    private val reviewRequester: ReviewRequester,
    private val reviewPromptStorage: ReviewPromptStorage,
) {
    private val mutex = Mutex()

    suspend fun onPositiveInteraction(trigger: ReviewTrigger) {
        mutex.withLock {
            val currentState = reviewPromptStorage.getState()
            val updatedCount = currentState.positiveInteractionCount + trigger.weight

            if (!shouldRequestReview(currentState, updatedCount)) {
                reviewPromptStorage.setState(
                    currentState.copy(positiveInteractionCount = updatedCount)
                )
                return
            }

            val requested = if (BuildType.isDebug) {
                reviewRequester.requestTestReview()
            } else {
                reviewRequester.requestReview()
            }

            if (!requested) {
                reviewPromptStorage.setState(
                    currentState.copy(positiveInteractionCount = updatedCount)
                )
                return
            }

            reviewPromptStorage.setState(
                currentState.copy(
                    positiveInteractionCount = 0,
                    lastReviewRequestEpochMillis = Clock.System.now().toEpochMilliseconds(),
                    lastReviewRequestVersionName = AppInfo.versionName,
                )
            )
        }
    }

    private fun shouldRequestReview(
        currentState: ReviewPromptState,
        positiveInteractionCount: Int,
    ): Boolean {
        if (positiveInteractionCount < MIN_POSITIVE_INTERACTIONS_BEFORE_PROMPT) return false
        if (currentState.lastReviewRequestVersionName == AppInfo.versionName) return false

        val lastReviewRequestEpochMillis = currentState.lastReviewRequestEpochMillis
        if (lastReviewRequestEpochMillis <= 0L) return true

        val elapsedMillis = Clock.System.now().toEpochMilliseconds() - lastReviewRequestEpochMillis
        return elapsedMillis >= REVIEW_REQUEST_COOLDOWN.inWholeMilliseconds
    }

    private companion object {
        const val MIN_POSITIVE_INTERACTIONS_BEFORE_PROMPT = 2
        val REVIEW_REQUEST_COOLDOWN = 90.days
    }
}


