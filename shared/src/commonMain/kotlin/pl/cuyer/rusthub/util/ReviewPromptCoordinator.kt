package pl.cuyer.rusthub.util

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.presentation.review.ReviewPromptChoice
import pl.cuyer.rusthub.presentation.review.ReviewPromptController
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

enum class ReviewTrigger(val weight: Int) {
    // Fired when a details screen (server/item/monument) is opened — the one
    // thing virtually every user does, so the prompt can actually surface.
    CONTENT_BROWSED(weight = 1),
    SERVER_FAVOURITED(weight = 2),
    SERVER_NOTIFICATIONS_ENABLED(weight = 2),
    RAID_CREATED(weight = 2),
    SUBSCRIPTION_PURCHASE_COMPLETED(weight = 3),
    ;

    val analyticsName: String get() = name.lowercase()
}

/**
 * Decides when the user has earned enough goodwill to be asked for a rating,
 * then hands the ask to [ReviewPromptController] so the host can show the
 * dialog. The store listing is only ever opened after an explicit
 * [ReviewPromptChoice.RATE], which is what keeps this compliant with both
 * stores' anti-review-gating rules: the dialog asks whether the user *wants* to
 * rate, it does not filter who gets to.
 */
class ReviewPromptCoordinator(
    private val reviewPromptStorage: ReviewPromptStorage,
    private val reviewPromptController: ReviewPromptController,
    private val storeNavigator: StoreNavigator,
    private val analytics: AppAnalytics,
) {
    private val mutex = Mutex()

    // Guarded by [mutex]; true between emitting a prompt and its answer, so a
    // second trigger arriving while the dialog is up cannot stack another one.
    private var promptPending = false

    suspend fun onPositiveInteraction(trigger: ReviewTrigger) {
        val promptNow = mutex.withLock {
            if (promptPending) return

            val currentState = reviewPromptStorage.getState()
            if (currentState.optedOut) return

            val updatedCount = currentState.positiveInteractionCount + trigger.weight
            reviewPromptStorage.setState(
                currentState.copy(positiveInteractionCount = updatedCount)
            )

            shouldPrompt(currentState, updatedCount).also { promptPending = it }
        }

        if (!promptNow) return

        analytics.log(AnalyticsEvent.ReviewPromptShown(trigger.analyticsName))
        reviewPromptController.requestPrompt(trigger)
    }

    /**
     * Reports what the user picked. Dismissing the dialog any other way — back
     * press, tapping outside — counts as [ReviewPromptChoice.LATER], so the
     * pending prompt is always resolved and the cooldown always recorded.
     */
    suspend fun onPromptAnswered(trigger: ReviewTrigger, choice: ReviewPromptChoice) {
        analytics.log(
            AnalyticsEvent.ReviewPromptAnswered(
                trigger = trigger.analyticsName,
                choice = choice.analyticsName,
            )
        )

        mutex.withLock {
            promptPending = false
            val state = reviewPromptStorage.getState()
            reviewPromptStorage.setState(
                state.copy(
                    // The goodwill that earned this prompt is spent either way;
                    // "later" has to be re-earned, not just waited out.
                    positiveInteractionCount = 0,
                    lastPromptEpochMillis = Clock.System.now().toEpochMilliseconds(),
                    // Someone who rated has nothing left to be asked for, and
                    // someone who declined for good must never see it again.
                    optedOut = choice != ReviewPromptChoice.LATER,
                )
            )
        }

        if (choice == ReviewPromptChoice.RATE) {
            storeNavigator.openStore()
        }
    }

    private fun shouldPrompt(
        currentState: ReviewPromptState,
        positiveInteractionCount: Int,
    ): Boolean {
        if (positiveInteractionCount < MIN_POSITIVE_INTERACTIONS_BEFORE_PROMPT) return false

        val lastPromptEpochMillis = currentState.lastPromptEpochMillis
        if (lastPromptEpochMillis <= 0L) return true

        val elapsedMillis = Clock.System.now().toEpochMilliseconds() - lastPromptEpochMillis
        return elapsedMillis >= PROMPT_COOLDOWN.inWholeMilliseconds
    }

    private companion object {
        const val MIN_POSITIVE_INTERACTIONS_BEFORE_PROMPT = 3

        // Our own dialog is more intrusive than the store-hosted sheet it
        // replaced — it always displays, where the store applied a quota — so
        // "maybe later" buys a long silence on top of re-earning the count.
        val PROMPT_COOLDOWN = 60.days
    }
}
