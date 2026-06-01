package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.VkAuthCode

actual class VkAuthClient {
    actual suspend fun getAuthCode(): VkAuthCode? = null
    actual suspend fun signOut() {}
}
