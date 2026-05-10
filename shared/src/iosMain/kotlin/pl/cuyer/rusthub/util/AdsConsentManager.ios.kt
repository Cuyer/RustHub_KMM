package pl.cuyer.rusthub.util

import platform.AdSupport.ASIdentifierManager
import platform.AppTrackingTransparency.ATTrackingManager
import platform.AppTrackingTransparency.ATTrackingManagerAuthorizationStatusAuthorized

actual class AdsConsentManager {

    actual val canRequestAds: Boolean
        get() = if (
            ATTrackingManager.trackingAuthorizationStatus() ==
                ATTrackingManagerAuthorizationStatusAuthorized
        ) {
            true
        } else {
            ASIdentifierManager.sharedManager().isAdvertisingTrackingEnabled()
        }

    actual val isPrivacyOptionsRequired: Boolean = false

    actual fun gatherConsent(activity: Any, onComplete: (String?) -> Unit) {
        ATTrackingManager.requestTrackingAuthorizationWithCompletionHandler { _: ULong ->
            onComplete(null)
        }
    }

    actual fun showPrivacyOptionsForm(activity: Any, onDismiss: (String?) -> Unit) {
        onDismiss(null)
    }
}

