package pl.cuyer.rusthub.util

data class ReviewPromptState(
    val positiveInteractionCount: Int = 0,
    val lastPromptEpochMillis: Long = 0L,
    /**
     * True once the user, on the app-owned rating dialog that stood in for the
     * store prompts until 2026-09-02, rated the app or asked never to be asked
     * again. Nothing sets it any more; it is still honoured, because a "No,
     * thanks" does not expire with the dialog that offered it.
     */
    val optedOut: Boolean = false,
)

interface ReviewPromptStorage {
    suspend fun getState(): ReviewPromptState
    suspend fun setState(state: ReviewPromptState)
}
