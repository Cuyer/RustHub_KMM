package pl.cuyer.rusthub.util

import android.app.Activity
import android.os.StrictMode
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder

actual class AdsConsentManager private constructor(
    private val activityProvider: ActivityProvider
) {
    private val consentInformation: ConsentInformation?
        get() = activityProvider.currentActivity()?.let {
            getConsentInformation(it)
        }

    actual val canRequestAds: Boolean
        get() {
            // Benchmark builds explicitly disallow ad requests so AdMob
            // mediation doesn't get warmed up during the cold-start trace.
            if (AndroidEnvironmentConfigHolder.requireConfig().skipUmpForBenchmark) return false
            return consentInformation?.canRequestAds() ?: false
        }

    actual val isPrivacyOptionsRequired: Boolean
        get() = consentInformation?.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    actual fun gatherConsent(activity: Any, onComplete: (String?) -> Unit) {
        val act = activity as? Activity ?: run {
            onComplete("Invalid activity")
            return
        }
        val paramsBuilder = ConsentRequestParameters.Builder()
        val debugTestDeviceIds = AndroidEnvironmentConfigHolder.requireConfig().adMobTestDeviceIds
        if (debugTestDeviceIds.isNotEmpty()) {
            val debugSettings = ConsentDebugSettings.Builder(act)
                .apply {
                    debugTestDeviceIds.forEach(::addTestDeviceHashedId)
                }
                .build()
            paramsBuilder.setConsentDebugSettings(debugSettings)
        }
        val params = paramsBuilder.build()

        getConsentInformation(act).requestConsentInfoUpdate(
            act,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(act) { formError ->
                    onComplete(formError?.message)
                }
            },
            { requestError ->
                onComplete(requestError.message)
            }
        )
    }

    actual fun showPrivacyOptionsForm(activity: Any, onDismiss: (String?) -> Unit) {
        val act = activity as? Activity ?: run {
            onDismiss("Invalid activity")
            return
        }
        UserMessagingPlatform.showPrivacyOptionsForm(act) { formError ->
            onDismiss(formError?.message)
        }
    }

    private fun getConsentInformation(activity: Activity): ConsentInformation {
        return allowThreadDiskReads {
            UserMessagingPlatform.getConsentInformation(activity)
        }
    }

    private inline fun <T> allowThreadDiskReads(block: () -> T): T {
        val previousPolicy = StrictMode.allowThreadDiskReads()
        return try {
            block()
        } finally {
            StrictMode.setThreadPolicy(previousPolicy)
        }
    }

    companion object {
        private var instance: AdsConsentManager? = null

        fun getInstance(activityProvider: ActivityProvider): AdsConsentManager =
            instance ?: synchronized(this) {
                instance ?: AdsConsentManager(activityProvider).also { instance = it }
            }
    }
}
