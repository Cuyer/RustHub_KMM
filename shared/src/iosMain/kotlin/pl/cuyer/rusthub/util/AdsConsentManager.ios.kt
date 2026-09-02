package pl.cuyer.rusthub.util

import platform.AdSupport.ASIdentifierManager
import platform.AppTrackingTransparency.ATTrackingManager
import platform.AppTrackingTransparency.ATTrackingManagerAuthorizationStatusAuthorized

actual class AdsConsentManager {

    actual val canRequestAds: Boolean
        get() = when {
            // A screenshot or UI-automation run shows no ads unless it asked for
            // them by name (the Android AutomationFlags contract).
            AutomationFlags.isAutomatedRun() && !AutomationFlags.isAdsEnabledForAutomation() -> false
            ATTrackingManager.trackingAuthorizationStatus() ==
                ATTrackingManagerAuthorizationStatusAuthorized -> true
            else -> ASIdentifierManager.sharedManager().isAdvertisingTrackingEnabled()
        }

    actual val isPrivacyOptionsRequired: Boolean = false

    actual fun gatherConsent(activity: Any, onComplete: (String?) -> Unit) {
        if (AutomationFlags.isAutomatedRun()) {
            // No ATT sheet over an automated journey; the answer would be
            // irrelevant, since canRequestAds is already decided above.
            onComplete(null)
            return
        }
        ATTrackingManager.requestTrackingAuthorizationWithCompletionHandler { _: ULong ->
            onComplete(null)
        }
    }

    actual fun showPrivacyOptionsForm(activity: Any, onDismiss: (String?) -> Unit) {
        onDismiss(null)
    }
}

