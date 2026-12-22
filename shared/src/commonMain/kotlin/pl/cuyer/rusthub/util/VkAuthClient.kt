package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.VkAuthCode

expect class VkAuthClient {
    suspend fun signIn(): VkSignInResult
    suspend fun signOut()
}

/** Outcome of a [VkAuthClient.signIn] attempt; the same three as [GoogleSignInResult]. */
sealed interface VkSignInResult {
    /** The code the backend exchanges for a session. */
    data class Success(val authCode: VkAuthCode) : VkSignInResult

    /** The user backed out. Say nothing — they chose this. */
    data object Cancelled : VkSignInResult

    /** Sign-in did not complete; already reported where that was warranted. */
    data object Failed : VkSignInResult
}
