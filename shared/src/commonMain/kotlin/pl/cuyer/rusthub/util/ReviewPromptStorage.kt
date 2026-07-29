package pl.cuyer.rusthub.util

data class ReviewPromptState(
    val positiveInteractionCount: Int = 0,
    val lastReviewRequestEpochMillis: Long = 0L,
    val lastReviewRequestVersionName: String = "",
    /**
     * True when the last request completed without the store displaying
     * anything. Only ever set from positive evidence, so state written before
     * this field existed reads as false and keeps the full cooldown.
     */
    val lastReviewRequestSuppressed: Boolean = false,
)

interface ReviewPromptStorage {
    suspend fun getState(): ReviewPromptState
    suspend fun setState(state: ReviewPromptState)
}

