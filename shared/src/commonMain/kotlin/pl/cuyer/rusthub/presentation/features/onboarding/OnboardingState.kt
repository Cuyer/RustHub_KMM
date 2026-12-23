package pl.cuyer.rusthub.presentation.features.onboarding

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.domain.model.AuthProvider

@Immutable
data class OnboardingState(
    val email: String = "",
    val emailError: String? = null,
    val availableSocialAuthProviders: ImmutableList<AuthProvider> = persistentListOf(),
    /**
     * The one sign-in under way, null while there is none. [AuthProvider.ANONYMOUS] is entering
     * without an account and [AuthProvider.LOCAL] the look-up of a typed e-mail.
     */
    val signingInWith: AuthProvider? = null,
    /** A sign-in call has waited long enough to say it is verifying the device. */
    val isVerifyingDevice: Boolean = false,
    /** Why the last sign-in did not work; gone as soon as another one starts. */
    val error: OnboardingError? = null,
    /** What the "I already have an account" sheet shows; null while it is closed. */
    val signInSheet: SignInSheet? = null,
) {
    val isEntering: Boolean get() = signingInWith == AuthProvider.ANONYMOUS
}

@Immutable
sealed interface SignInSheet {
    /** The providers and the e-mail field. */
    @Immutable
    data object Methods : SignInSheet

    /** [email] has an account whose only sign-in, [provider], this platform does not offer. */
    @Immutable
    data class OtherPlatformAccount(val email: String, val provider: AuthProvider) : SignInSheet
}

/** A failed sign-in in the player's words. [title] is null when [message] says it all. */
@Immutable
data class OnboardingError(val kind: Kind, val title: String?, val message: String) {
    enum class Kind { OFFLINE, DEVICE, OTHER }
}
