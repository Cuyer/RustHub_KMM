package pl.cuyer.rusthub.presentation.di

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.os.StrictMode
import android.util.Log
import androidx.work.Configuration
import androidx.work.WorkManager
import com.vk.id.VKID
import com.google.firebase.FirebaseApp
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
                    .penaltyLog()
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
        // App Check provider selection:
        //  - Benchmark builds carry a static `appCheckDebugToken` populated
        //    from a developer-scoped gradle property / env var. The Firebase
        //    Android SDK has no public "static debug token" API, so we
        //    pre-seed the SharedPreferences entry that
        //    `DebugAppCheckProvider.determineDebugSecret(...)` reads. The
        //    SDK then re-uses our token instead of generating a fresh UUID
        //    after every install — which is the bit that previously forced
        //    a manual paste into the Firebase Console after every reinstall.
        //  - Regular debug builds keep the no-arg behavior (logs a fresh
        //    UUID that the developer can paste manually if they want).
        //  - Release builds use Play Integrity unchanged.
        if (config.appCheckDebugToken.isNotEmpty()) {
            seedAppCheckDebugSecret(config.appCheckDebugToken)
        }
        val factory = if (config.isDebug || config.appCheckDebugToken.isNotEmpty()) {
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

    /**
     * Pre-seeds the SharedPreferences file the Firebase App Check debug
     * provider reads its persisted secret from, so that the SDK re-uses our
     * caller-supplied [token] instead of minting a fresh UUID per install.
     *
     * Storage layout (verified against firebase-android-sdk
     * `appcheck/firebase-appcheck-debug/.../StorageHelper.java`):
     * - file:  `com.google.firebase.appcheck.debug.store.<persistenceKey>`
     * - key:   `com.google.firebase.appcheck.debug.DEBUG_SECRET`
     *
     * [FirebaseApp.getPersistenceKey] is part of the SDK-internal surface
     * (`@KeepForSdk`) but has been stable for years and is the only way for
     * external code to compute the same per-app prefix the App Check SDK uses.
     * If Firebase ever changes this layout, the catch block below logs a
     * warning and we fall back to per-install UUIDs — i.e. the existing
     * pre-seed behavior, no crash.
     *
     * Must be called BEFORE
     * [FirebaseAppCheck.installAppCheckProviderFactory] so the provider sees
     * the value on its first lookup.
     */
    private fun seedAppCheckDebugSecret(token: String) {
        try {
            val firebaseApp = FirebaseApp.getInstance()
            val prefsName =
                "com.google.firebase.appcheck.debug.store.${firebaseApp.persistenceKey}"
            getSharedPreferences(prefsName, Context.MODE_PRIVATE)
                .edit()
                .putString("com.google.firebase.appcheck.debug.DEBUG_SECRET", token)
                .apply()
            // Confirmation log at INFO so it's visible under default logcat
            // filters (the SDK's own debug-level "Enter this debug secret"
            // line is frequently invisible on isDebuggable=false builds, so
            // we don't rely on it). The token itself is intentionally NOT
            // logged — register the value you put in gradle.properties.
            Log.i(APP_CHECK_TAG, "Seeded App Check debug secret for benchmark build (len=${token.length})")
        } catch (t: Throwable) {
            Log.w(
                APP_CHECK_TAG,
                "Failed to seed static App Check debug secret; SDK will fall back to a fresh UUID",
                t,
            )
        }
    }

    private companion object {
        private const val APP_CHECK_TAG = "RustHubAppCheck"
    }
}
