package pl.cuyer.rusthub.util

import android.content.Context
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import io.github.aakira.napier.Napier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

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
    private val applicationContext = appContext.applicationContext
    private val applicationId = AndroidEnvironmentConfigHolder.requireConfig().adMobAppId
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val hasStarted = AtomicBoolean(false)
    private val hasCompleted = AtomicBoolean(false)
    private val callbackLock = Any()
    private val completionCallbacks = mutableListOf<() -> Unit>()

    val isInitialized: Boolean
        get() = hasCompleted.get()

    fun ensureInitialized() {
        if (!hasStarted.compareAndSet(false, true)) {
            return
        }

        // Maximum time to wait for mediation adapters to initialize before
        // proceeding with first ad request. This prevents waiting indefinitely
        // for adapters that never call back. 15 seconds chosen per request.
        val maxAdapterWaitMs = 15_000L
        val t0 = System.currentTimeMillis()
        Napier.d(
            tag = TAG,
            message = "MobileAds.initialize START (next-gen, applicationId=$applicationId)",
        )
        scope.launch {
            val config = InitializationConfig.Builder(applicationId).build()
            MobileAds.initialize(applicationContext, config) { initializationStatus ->
                // If we've already triggered completion due to timeout, ignore
                // the later adapter callback to avoid double-invocation.
                if (hasCompleted.get()) {
                    Napier.d(tag = TAG, message = "MobileAds.initialize callback ignored (already completed)")
                    return@initialize
                }

                for ((adapterName, adapterStatus) in initializationStatus.adapterStatusMap) {
                    Napier.d(
                        tag = TAG,
                        message = String.format(
                            "Adapter name: %s, Status code: %s, Status string: %s, Latency: %d",
                            adapterName,
                            adapterStatus.initializationState,
                            adapterStatus.description,
                            adapterStatus.latency,
                            Locale.getDefault()
                        ),
                    )
                }

                val elapsed = System.currentTimeMillis() - t0
                Napier.d(tag = TAG, message = "MobileAds.initialize DONE in ${elapsed}ms")
                // mark completed and run callbacks
                hasCompleted.set(true)
                val callbacks = synchronized(callbackLock) {
                    completionCallbacks.toList().also { completionCallbacks.clear() }
                }
                callbacks.forEach { callback ->
                    runCatching { callback() }
                }
            }
        }

        // Start a watchdog that will fire after maxAdapterWaitMs to avoid
        // waiting indefinitely for adapters. If initialization finishes
        // before the timeout, the watchdog will be a no-op.
        scope.launch {
            delay(maxAdapterWaitMs.milliseconds)
            if (hasCompleted.get()) return@launch

            val elapsed = System.currentTimeMillis() - t0
            Napier.d(tag = TAG, message = "MobileAds.initialize TIMEOUT after ${elapsed}ms (proceeding anyway)")
            hasCompleted.set(true)
            val callbacks = synchronized(callbackLock) {
                completionCallbacks.toList().also { completionCallbacks.clear() }
            }
            callbacks.forEach { callback ->
                runCatching { callback() }
            }
        }
    }

    fun onReady(onComplete: () -> Unit) {
        ensureInitialized()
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

    /**
     * Suspends the caller until [MobileAds.initialize] has completed (or timed
     * out). Safe to call from any coroutine — if the SDK is already ready the
     * function returns immediately without suspending.
     */
    suspend fun awaitReady() {
        if (hasCompleted.get()) return
        suspendCancellableCoroutine { cont ->
            onReady { if (cont.isActive) cont.resume(Unit) }
        }
    }
}
