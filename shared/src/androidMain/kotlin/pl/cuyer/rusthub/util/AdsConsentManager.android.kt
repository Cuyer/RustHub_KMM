package pl.cuyer.rusthub.util

import android.app.Activity
import android.os.StrictMode
import android.provider.Settings
import android.util.Log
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
        get() = consentInformation?.canRequestAds() ?: false

    actual val isPrivacyOptionsRequired: Boolean
        get() = consentInformation?.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    actual fun gatherConsent(activity: Any, onComplete: (String?) -> Unit) {
        val act = activity as? Activity ?: run {
            onComplete("Invalid activity")
            return
        }
        val skipForBenchmark = isBenchmarkSkipFlagSet(act)
        if (skipForBenchmark) {
            // Reset any cached consent state from a previous run so the
            // baseline-profile run starts in a known clean state. Without
            // this, a NOT_REQUIRED result from a previous session would
            // remain cached and the macrobenchmark numbers could vary
            // across iterations.
            runCatching { getConsentInformation(act).reset() }
                .onFailure {
                    Log.w(TAG, "consentInformation.reset() failed under benchmark flag", it)
                }
            Log.d(TAG, "Benchmark flag active — skipping UMP form load (NOT_EEA forced)")
        }

        val paramsBuilder = ConsentRequestParameters.Builder()
        val debugTestDeviceIds = AndroidEnvironmentConfigHolder.requireConfig().adMobTestDeviceIds
        if (debugTestDeviceIds.isNotEmpty() || skipForBenchmark) {
            val debugSettings = ConsentDebugSettings.Builder(act)
                .apply {
                    debugTestDeviceIds.forEach(::addTestDeviceHashedId)
                    if (skipForBenchmark) {
                        // Force an unregulated geography so the SDK reports
                        // consent as not required and
                        // `loadAndShowConsentFormIfRequired` becomes a no-op.
                        // This is the AdMob-recommended path for automated
                        // testing — see "force a geography" in the UMP docs.
                        // OTHER replaces the deprecated NOT_EEA constant.
                        setDebugGeography(
                            ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_OTHER,
                        )
                    }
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

    /**
     * Read the macrobenchmark / baseline-profile bypass flag from
     * `Settings.System` (set by the test before launching the activity).
     * The same flag also gates installation of the debug App Check provider
     * in [pl.cuyer.rusthub.presentation.di.RustHubApplication] — keeping the
     * two hooks unified means a single `adb shell settings put` from the
     * test bench enables both bypasses.
     */
    private fun isBenchmarkSkipFlagSet(activity: Activity): Boolean = runCatching {
        Settings.System.getString(
            activity.contentResolver,
            SETTINGS_KEY_SKIP_CONSENT,
        ) == "1"
    }.getOrElse { false }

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
        private const val TAG = "rusthub_ump"
        private const val SETTINGS_KEY_SKIP_CONSENT = "rusthub_skip_consent"
        private var instance: AdsConsentManager? = null

        fun getInstance(activityProvider: ActivityProvider): AdsConsentManager =
            instance ?: synchronized(this) {
                instance ?: AdsConsentManager(activityProvider).also { instance = it }
            }
    }
}
