package pl.cuyer.rusthub.util

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.domain.model.AuthProvider

/** No VK: [VkAuthClient] has no VK ID SDK behind it on iOS. */
actual fun socialAuthProviders(): ImmutableList<AuthProvider> =
    persistentListOf(AuthProvider.APPLE, AuthProvider.GOOGLE)
