package pl.cuyer.rusthub.util

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.presentation.review.ReviewPromptChoice
import pl.cuyer.rusthub.presentation.review.ReviewPromptController
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

enum class ReviewTrigger(val weight: Int) {
    // Fired when a details screen (server/item/monument) is LEFT after its
    // content showed — the one thing virtually every user does, so the prompt
    // can actually surface. Taken on exit rather than on open (2026-09-02) so
    // the ask lands on the list behind, a natural stopping point in Apple's
    // HIG terms, never over what the reader came to read.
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
 * then hands the ask on.
 *
 * Where the platform provides a prompt the app must use
 * ([StoreReviewRequester.available]: iOS, whose App Store Review Guideline
 * 5.6.1 disallows custom review prompts) the ask goes to StoreKit, and the
 * answer is unobservable by design. Otherwise (Android) it goes to
 * [ReviewPromptController] so the host can show the app-owned dialog, and the
 * store listing is only ever opened after an explicit
 * [ReviewPromptChoice.RATE], which is what keeps this compliant with both
 * stores' anti-review-gating rules: the dialog asks whether the user *wants* to
 * rate, it does not filter who gets to.
 */
class ReviewPromptCoordinator(
    private val reviewPromptStorage: ReviewPromptStorage,
    private val reviewPromptController: ReviewPromptController,
    private val storeNavigator: StoreNavigator,
    private val analytics: AppAnalytics,
    private val storeReviewRequester: StoreReviewRequester,
) {
    private val mutex = Mutex()

    // Guarded by [mutex]; true between emitting a prompt and its answer, so a
    // second trigger arriving while the dialog is up cannot stack another one.
    private var promptPending = false

    // App-lifetime scope for [noteInteraction]: the coordinator is a Koin
    // single, so this outlives every screen. Failures go where BaseViewModel's
    // do rather than crashing a process that was only rating itself.
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, throwable ->
            CrashReporter.recordException(throwable)
        }
    )

    /**
     * [onPositiveInteraction] for a caller with no live scope of its own: a
     * ViewModel's `onCleared`, where `viewModelScope` is already cancelled,
     * which is exactly where [ReviewTrigger.CONTENT_BROWSED] is reported from.
     * Fire-and-forget by design; nothing may depend on the ask.
     */
    fun noteInteraction(trigger: ReviewTrigger) {
        scope.launch { onPositiveInteraction(trigger) }
    }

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

        if (storeReviewRequester.available) {
            requestStorePrompt(trigger)
            return
        }
        analytics.log(AnalyticsEvent.ReviewPromptShown(trigger.analyticsName))
        reviewPromptController.requestPrompt(trigger)
    }

    /**
     * The platform's own prompt. Requested and accounted for as an ask at
     * once: StoreKit never says whether the sheet appeared or what was chosen,
     * so the goodwill is spent and the cooldown starts on the request itself,
     * and there is no answer to wait for. [ReviewPromptState.optedOut] is left
     * alone; the platform enforces its own cap, and a permanent opt-out is
     * only something the dialog can offer.
     */
    private suspend fun requestStorePrompt(trigger: ReviewTrigger) {
        analytics.log(AnalyticsEvent.ReviewPromptRequested(trigger.analyticsName))
        storeReviewRequester.request()
        mutex.withLock {
            promptPending = false
            val state = reviewPromptStorage.getState()
            reviewPromptStorage.setState(
                state.copy(
                    positiveInteractionCount = 0,
                    lastPromptEpochMillis = Clock.System.now().toEpochMilliseconds(),
                )
            )
        }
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
        // replaced on Android — it always displays, where the store applied a
        // quota — so "maybe later" buys a long silence on top of re-earning the
        // count. The same 60 days space StoreKit asks on iOS: Apple's HIG wants
        // "at least a week or two between requests", and StoreKit caps displays
        // at three per 365 days regardless of how often it is asked.
        val PROMPT_COOLDOWN = 60.days
    }
}
