package pl.cuyer.rusthub.presentation.di

import android.annotation.SuppressLint
import android.app.Application
import android.os.StrictMode
import androidx.work.Configuration
import androidx.work.WorkManager
import com.vk.id.VKID
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.dsl.module
import pl.cuyer.rusthub.util.ActivityProvider
import pl.cuyer.rusthub.util.NotificationPresenter
import pl.cuyer.rusthub.work.CustomWorkerFactory


abstract class RustHubApplication : Application() {
    abstract val environmentConfig: EnvironmentConfig

    val koinReady = CompletableDeferred<Unit>()
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var activityProvider: ActivityProvider
    private val workManagerConfiguration: Configuration by lazy {
        Configuration.Builder()
            .setWorkerFactory(
                CustomWorkerFactory {
                    runBlocking { koinReady.await() }
                    CustomWorkerFactory.Dependencies(
                        favouriteRepository = get(),
                        favouriteSyncDataSource = get(),
                        subscriptionRepository = get(),
                        subscriptionSyncDataSource = get(),
                        serverDataSource = get(),
                        cacheDataSource = get(),
                        tokenManager = get(),
                        monumentRepository = get(),
                        monumentDataSource = get(),
                        monumentSyncDataSource = get(),
                        purchaseRepository = get(),
                        purchaseSyncDataSource = get(),
                        userRepository = get(),
                        authDataSource = get(),
                    )
                },
            )
            .build()
    }

    @SuppressLint("MissingPermission")
    override fun onCreate() {
        super.onCreate()
        val config = environmentConfig
        AndroidEnvironmentConfigHolder.initialize(config)

        if (config.isDebug) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectAll()
                    .penaltyDeath()
                    .build(),
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectAll()
                    // VM violations are currently surfaced by third-party SDK
                    // startup paths as well; keep visibility in debug without
                    // crashing the whole app on asynchronous library internals.
                    .penaltyLog()
                    .build(),
            )
        }
        val factory = if (config.isDebug) {
            DebugAppCheckProviderFactory.getInstance()
        } else {
            PlayIntegrityAppCheckProviderFactory.getInstance()
        }
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(factory)
        if (config.vkAuthEnabled) {
            VKID.init(this)
        }

        activityProvider = ActivityProvider(this)
        applicationScope.launch {
            initKoin {
                androidContext(this@RustHubApplication)
                if (config.isDebug) {
                    androidLogger()
                }
                modules(module { single { activityProvider } })
            }

            NotificationPresenter(this@RustHubApplication).createDefaultChannels()
            koinReady.complete(Unit)
            try {
                WorkManager.getInstance(this@RustHubApplication)
            } catch (_: IllegalStateException) {
                WorkManager.initialize(this@RustHubApplication, resolvedWorkManagerConfiguration)
            }
        }
    }

    protected open val resolvedWorkManagerConfiguration: Configuration
        get() = workManagerConfiguration
}
