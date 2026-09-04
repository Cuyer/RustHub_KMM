package pl.cuyer.rusthub.domain.model.ads

import androidx.compose.runtime.Immutable

@Immutable
data class AdsEligibilityState(
    val isInitialized: Boolean = false,
    val canRequestAds: Boolean = false,
    val isPrivacyOptionsRequired: Boolean = false,
    val isSdkReady: Boolean = false,
    /**
     * Latched once the backend says this account is subscribed: ads are off
     * for good, so the consent form is never shown and the ad SDK never
     * started. Once set, the platform coordinator stops letting stored consent
     * overwrite this state.
     */
    val isSubscriber: Boolean = false,
)
