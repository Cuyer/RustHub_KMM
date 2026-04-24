package pl.cuyer.rusthub.util

import android.content.Context
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder

class NextGenAdsInitializer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val hasStarted = AtomicBoolean(false)
    private val hasCompleted = AtomicBoolean(false)
    private val callbackLock = Any()
    private val completionCallbacks = mutableListOf<() -> Unit>()

    val isInitialized: Boolean
        get() = hasCompleted.get()

    fun initializeIfNeeded(
        context: Context,
        onComplete: (() -> Unit)? = null,
    ) {
        if (hasCompleted.get()) {
            onComplete?.invoke()
            return
        }

        var invokeImmediately = false
        if (onComplete != null) {
            synchronized(callbackLock) {
                if (hasCompleted.get()) {
                    invokeImmediately = true
                } else {
                    completionCallbacks += onComplete
                }
            }
            if (invokeImmediately) {
                onComplete()
                return
            }
        }

        if (!hasStarted.compareAndSet(false, true)) {
            return
        }

        val initConfig = InitializationConfig.Builder(
            AndroidEnvironmentConfigHolder.requireConfig().adMobAppId,
        ).build()
        scope.launch {
            MobileAds.initialize(context.applicationContext, initConfig) {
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
}
