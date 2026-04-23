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

    fun initializeIfNeeded(context: Context) {
        if (hasCompleted.get() || !hasStarted.compareAndSet(false, true)) {
            return
        }

        val initConfig = InitializationConfig.Builder(
            AndroidEnvironmentConfigHolder.requireConfig().adMobAppId,
        ).build()
        scope.launch {
            MobileAds.initialize(context.applicationContext, initConfig) {
                hasCompleted.set(true)
            }
        }
    }
}
