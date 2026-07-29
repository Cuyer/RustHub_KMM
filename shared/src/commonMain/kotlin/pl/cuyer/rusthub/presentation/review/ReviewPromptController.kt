package pl.cuyer.rusthub.presentation.review

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import pl.cuyer.rusthub.util.ReviewTrigger

/** What the user picked in the rating dialog. */
enum class ReviewPromptChoice(val analyticsName: String) {
    /** Wants to rate — the coordinator sends them to the store listing. */
    RATE("rate"),

    /** Dismissed for now, either explicitly or by tapping outside. */
    LATER("later"),

    /** Asked never to be prompted again. */
    NEVER("never"),
}

/** Ask the host to show the rating dialog. [trigger] is echoed back on answer. */
data class ReviewPromptEvent(val trigger: ReviewTrigger)

/**
 * Bridges [pl.cuyer.rusthub.util.ReviewPromptCoordinator] to whichever host is
 * currently on screen, the same way [pl.cuyer.rusthub.presentation.snackbar.SnackbarController]
 * bridges snackbars. The host renders the dialog and reports the answer back to
 * the coordinator; all of the "should we ask, and when may we ask again"
 * bookkeeping stays in the coordinator.
 */
object ReviewPromptController {
    // CONFLATED: only one rating dialog can ever be on screen, and the
    // coordinator will not emit again until the pending one is answered.
    private val _events = Channel<ReviewPromptEvent>(Channel.CONFLATED)
    val events = _events.receiveAsFlow()

    suspend fun requestPrompt(trigger: ReviewTrigger) {
        _events.send(ReviewPromptEvent(trigger))
    }
}
