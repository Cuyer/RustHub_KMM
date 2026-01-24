package pl.cuyer.rusthub.presentation.di

import android.annotation.SuppressLint
import android.app.Application
import android.os.Build
import android.os.StrictMode
import androidx.work.Configuration
import androidx.work.WorkManager
import com.appmattus.certificatetransparency.BasicAndroidCTLogger
import com.appmattus.certificatetransparency.installCertificateTransparencyProvider
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.dsl.module
import pl.cuyer.rusthub.config.AppConfiguration
import pl.cuyer.rusthub.config.AppConfigurationHolder
import pl.cuyer.rusthub.data.local.DatabasePassphraseProvider
import pl.cuyer.rusthub.util.ActivityProvider
import pl.cuyer.rusthub.util.NotificationPresenter
import pl.cuyer.rusthub.work.CustomWorkerFactory
import pl.cuyer.rusthub.domain.usecase.ads.ClearAllNativeAdsUseCase

private fun needCtProvider(): Boolean {
    return Build.VERSION.SDK_INT < 36
}

open class RustHubApplication : Application(), Configuration.Provider {

    val koinReady = CompletableDeferred<Unit>()
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var workConfig: Configuration
    private lateinit var activityProvider: ActivityProvider

    protected open fun provideAppConfiguration(): AppConfiguration {
        error("AppConfiguration must be provided by the Android app module.")
    }

    @SuppressLint("MissingPermission")
    override fun onCreate() {
        super.onCreate()
        val appConfiguration = provideAppConfiguration()
        AppConfigurationHolder.configuration = appConfiguration
        if (appConfiguration.debuggable) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectAll()
                    .penaltyLog()
                    .build(),
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectAll()
                    .penaltyLog()
                    .build(),
            )
        }
        if (needCtProvider()) {
            installCertificateTransparencyProvider {
                logger = BasicAndroidCTLogger(appConfiguration.debuggable)
            }
        }
        val factory = if (appConfiguration.debuggable) {
            DebugAppCheckProviderFactory.getInstance()
        } else {
            PlayIntegrityAppCheckProviderFactory.getInstance()
        }
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(factory)

        activityProvider = ActivityProvider(this)
        applicationScope.launch {
            val passphrase = DatabasePassphraseProvider(this@RustHubApplication).loadPassphrase()
            initKoin(passphrase) {
                androidContext(this@RustHubApplication)
                if (appConfiguration.debuggable) {
                    androidLogger()
                }
                modules(
                    module {
                        single { activityProvider }
                        single<AppConfiguration> { appConfiguration }
                    }
                )
            }

            workConfig = Configuration.Builder()
                .setWorkerFactory(
                    CustomWorkerFactory(
                        favouriteRepository = get(),
                        favouriteSyncDataSource = get(),
                        subscriptionRepository = get(),
                        subscriptionSyncDataSource = get(),
                        serverDataSource = get(),
                        tokenManager = get(),
                        monumentRepository = get(),
                        monumentDataSource = get(),
                        monumentSyncDataSource = get(),
                        purchaseRepository = get(),
                        purchaseSyncDataSource = get(),
                        userRepository = get(),
                        authDataSource = get(),
                    ),
                )
                .build()

            NotificationPresenter(this@RustHubApplication).createDefaultChannels()
            try {
                WorkManager.getInstance(this@RustHubApplication)
            } catch (e: IllegalStateException) {
                WorkManager.initialize(this@RustHubApplication, workManagerConfiguration)
            }
            koinReady.complete(Unit)
        }
    }

    override val workManagerConfiguration: Configuration
        get() = if (::workConfig.isInitialized) {
            workConfig
        } else {
            Configuration.Builder().build()
        }
}
