package pl.cuyer.rusthub.util

data class ReviewPromptState(
    val positiveInteractionCount: Int = 0,
    val lastReviewRequestEpochMillis: Long = 0L,
    val lastReviewRequestVersionName: String = "",
)

interface ReviewPromptStorage {
    suspend fun getState(): ReviewPromptState
    suspend fun setState(state: ReviewPromptState)
}

