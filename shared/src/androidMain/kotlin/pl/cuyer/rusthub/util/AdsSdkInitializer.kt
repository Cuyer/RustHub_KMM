package pl.cuyer.rusthub.util

import android.content.Context
import com.google.android.gms.ads.MobileAds
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AdsSdkInitializer {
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

        scope.launch {
            MobileAds.initialize(context.applicationContext) {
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
