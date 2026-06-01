package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.VkAuthCode

expect class VkAuthClient {
    suspend fun getAuthCode(): VkAuthCode?
    suspend fun signOut()
}
