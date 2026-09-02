package pl.cuyer.rusthub.util

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

enum class ReviewTrigger(val weight: Int) {
    // Fired when a details screen (server/item/monument) is LEFT after its
    // content showed — the one thing virtually every user does, so the prompt
    // can actually surface. Taken on exit rather than on open (2026-09-02) so
    // the ask lands on the list behind, a natural stopping point in Apple's
    // HIG terms and Play's "after the user has completed a task", never over
    // what the reader came to read.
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
 * then hands the ask to the store's own prompt ([StoreReviewRequester]: Play's
 * In-App Review API, StoreKit's requestReview). Neither store says whether the
 * prompt appeared or what was chosen, so the ask is accounted for on the
 * request itself: the goodwill count is spent and the cooldown starts, and
 * nothing waits for an answer. Both stores also keep a quota of their own, so
 * asking more often than this buys nothing.
 *
 * The app-owned dialog this used to hand the ask to (2026-07-29 to
 * 2026-09-02) offered a permanent "No, thanks"; a user who took it is still
 * never asked ([ReviewPromptState.optedOut]).
 */
class ReviewPromptCoordinator(
    private val reviewPromptStorage: ReviewPromptStorage,
    private val analytics: AppAnalytics,
    private val storeReviewRequester: StoreReviewRequester,
) {
    private val mutex = Mutex()

    // Guarded by [mutex]; true while an ask is in flight, so a second trigger
    // arriving during the store's round trip cannot stack another one.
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

        analytics.log(AnalyticsEvent.ReviewPromptRequested(trigger.analyticsName))
        try {
            storeReviewRequester.request()
        } finally {
            mutex.withLock {
                promptPending = false
                val state = reviewPromptStorage.getState()
                reviewPromptStorage.setState(
                    state.copy(
                        // The goodwill that earned this ask is spent whatever the
                        // store did with it; the next one has to be re-earned.
                        positiveInteractionCount = 0,
                        lastPromptEpochMillis = Clock.System.now().toEpochMilliseconds(),
                    )
                )
            }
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

        // On top of re-earning the count. Apple's HIG wants "at least a week or
        // two between requests" and StoreKit caps displays at three per 365
        // days; Play keeps a quota of its own it does not publish. Sixty days
        // keeps the app's own asks rarer than either store's ceiling.
        val PROMPT_COOLDOWN = 60.days
    }
}
