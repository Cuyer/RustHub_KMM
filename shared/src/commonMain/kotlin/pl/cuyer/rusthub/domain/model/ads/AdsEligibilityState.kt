package pl.cuyer.rusthub.domain.model.ads

import androidx.compose.runtime.Immutable

@Immutable
data class AdsEligibilityState(
    val isInitialized: Boolean = false,
    val canRequestAds: Boolean = false,
    val isPrivacyOptionsRequired: Boolean = false,
    val isSdkReady: Boolean = false,
)
