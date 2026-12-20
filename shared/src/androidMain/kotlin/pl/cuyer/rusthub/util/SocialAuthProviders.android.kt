package pl.cuyer.rusthub.util

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder

/** No Apple: [AppleAuthClient] is inert on Android. */
actual fun socialAuthProviders(): ImmutableList<AuthProvider> {
    val vk = AndroidEnvironmentConfigHolder.getConfigOrNull()?.vkAuthEnabled == true
    return listOfNotNull(AuthProvider.GOOGLE, AuthProvider.VK.takeIf { vk }).toImmutableList()
}
