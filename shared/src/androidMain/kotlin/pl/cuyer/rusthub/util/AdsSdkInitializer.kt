package pl.cuyer.rusthub.util

import android.content.Context
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import io.github.aakira.napier.Napier
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder

private const val TAG = "ads_diag_sdk_init"

/**
 * Initializes the Google Mobile Ads (GMA) Next-Gen SDK.
 *
 * Uses the new [MobileAds.initialize] entry-point that takes an
 * [InitializationConfig] carrying the AdMob application ID. During this call
 * the SDK also initializes every mediation adapter that ships with the app
 * (Meta, InMobi, Liftoff/Vungle, Yandex), and reports their per-adapter
 * status via [com.google.android.libraries.ads.mobile.sdk.initialization.InitializationStatus].
 *
 * Reference:
 *  - https://developers.google.com/admob/android/next-gen/quick-start
 *  - https://developers.google.com/admob/android/next-gen/mediation
 */
class AdsSdkInitializer(appContext: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val hasCompleted = AtomicBoolean(false)
    private val callbackLock = Any()
    private val completionCallbacks = mutableListOf<() -> Unit>()

    val isInitialized: Boolean
        get() = hasCompleted.get()

    init {
        val applicationContext = appContext.applicationContext
        val applicationId = AndroidEnvironmentConfigHolder.requireConfig().adMobAppId
        val t0 = System.currentTimeMillis()
        Napier.d(
            tag = TAG,
            message = "MobileAds.initialize START (next-gen, applicationId=$applicationId)",
        )
        scope.launch {
            val config = InitializationConfig.Builder(applicationId).build()
            MobileAds.initialize(applicationContext, config) { initializationStatus ->
                for ((adapterName, adapterStatus) in initializationStatus.adapterStatusMap) {
                    Napier.d(
                        tag = TAG,
                        message = String.format(
                            "Adapter name: %s, Status code: %s, Status string: %s, Latency: %d",
                            adapterName,
                            adapterStatus.initializationState,
                            adapterStatus.description,
                            adapterStatus.latency,
                        ),
                    )
                }

                val elapsed = System.currentTimeMillis() - t0
                Napier.d(tag = TAG, message = "MobileAds.initialize DONE in ${elapsed}ms")
                hasCompleted.set(true)
                val callbacks = synchronized(callbackLock) {
                    completionCallbacks.toList().also { completionCallbacks.clear() }
                }
                callbacks.forEach { callback ->
                    runCatching { callback() }
                }
            }
        }
    }

    fun onReady(onComplete: () -> Unit) {
        if (hasCompleted.get()) {
            onComplete()
            return
        }

        var invokeImmediately = false
        synchronized(callbackLock) {
            if (hasCompleted.get()) {
                invokeImmediately = true
            } else {
                completionCallbacks += onComplete
            }
        }
        if (invokeImmediately) {
            onComplete()
        }
    }
}
