package pl.cuyer.rusthub.util

data class ReviewPromptState(
    val positiveInteractionCount: Int = 0,
    val lastPromptEpochMillis: Long = 0L,
    /**
     * True once the user rated the app or asked not to be prompted again. The
     * rating dialog is never shown again while this is set.
     */
    val optedOut: Boolean = false,
)

interface ReviewPromptStorage {
    suspend fun getState(): ReviewPromptState
    suspend fun setState(state: ReviewPromptState)
}
