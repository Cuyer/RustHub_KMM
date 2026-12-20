package pl.cuyer.rusthub.util

import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.domain.model.AuthProvider

/**
 * The social sign-in providers this platform offers, in display order: Apple and Google on iOS,
 * Apple first by App Store convention; Google on Android, and VK where the build carries a VK ID
 * client. These were Remote Config switches until 2026-12-20; this is what the console served.
 */
expect fun socialAuthProviders(): ImmutableList<AuthProvider>

fun isSocialAuthProviderEnabled(provider: AuthProvider): Boolean =
    provider in socialAuthProviders()
