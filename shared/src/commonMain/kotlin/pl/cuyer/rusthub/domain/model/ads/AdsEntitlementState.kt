package pl.cuyer.rusthub.domain.model.ads

import androidx.compose.runtime.Immutable

@Immutable
data class AdsEntitlementState(
    val isResolved: Boolean = false,
    val isSubscribed: Boolean = false,
)

