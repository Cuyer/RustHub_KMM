package pl.cuyer.rusthub.util

import kotlinx.coroutines.flow.StateFlow
import pl.cuyer.rusthub.domain.model.ads.AdsEligibilityState

expect class AdsSessionCoordinator() {
    val state: StateFlow<AdsEligibilityState>

    fun gatherConsent(activity: Any, source: String)
    fun refreshStatus(source: String)
    fun showPrivacyOptionsForm(
        activity: Any,
        source: String,
        onDismiss: (String?) -> Unit,
    )
}
