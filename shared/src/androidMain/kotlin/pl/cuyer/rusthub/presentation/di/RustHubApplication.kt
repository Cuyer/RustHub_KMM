package pl.cuyer.rusthub.presentation.di

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.os.StrictMode
import android.os.Trace
import android.provider.Settings
import android.util.Log
import androidx.work.Configuration
import androidx.work.WorkManager
import com.vk.id.VKID
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.FirebaseAppCheck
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
import androidx.core.content.edit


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
        // Wrap startup in a named trace section. Macrobenchmark's
        // TraceSectionMetric("RustHubApplication.onCreate") attributes
        // wall-clock spent in Application bring-up against startup time, so
        // the section name must stay stable.
        Trace.beginSection("RustHubApplication.onCreate")
        try {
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
                        // VM violations are currently surfaced by third-party
                        // SDK startup paths as well; keep visibility in debug
                        // without crashing the whole app on asynchronous
                        // library internals.
                        .penaltyLog()
                        .build(),
                )
            }

            installAppCheckProvider(config)

            if (config.vkAuthEnabled) {
                VKID.init(this)
            }

            activityProvider = ActivityProvider(this)
            applicationScope.launch {
                Trace.beginSection("KoinInitializer.initKoin")
                try {
                    initKoin {
                        androidContext(this@RustHubApplication)
                        if (config.isDebug) {
                            androidLogger()
                        }
                        modules(module { single { activityProvider } })
                    }
                } finally {
                    Trace.endSection()
                }

                NotificationPresenter(this@RustHubApplication).createDefaultChannels()
                koinReady.complete(Unit)
                try {
                    WorkManager.getInstance(this@RustHubApplication)
                } catch (_: IllegalStateException) {
                    WorkManager.initialize(
                        this@RustHubApplication,
                        resolvedWorkManagerConfiguration,
                    )
                }
            }
        } finally {
            Trace.endSection()
        }
    }

    /**
     * Install the App Check provider:
     *   * On debug or benchmark builds, prefer the debug provider so
     *     `:baselineprofile` runs (which reinstall the app each iteration
     *     and never go through Play Store) can attest with a registered
     *     debug token.
     *   * On release builds always use Play Integrity.
     *
     * `Class.forName(...)` guards against the debug provider not being on
     * the classpath if the dependency wiring drifts (it is only included by
     * `debugImplementation` and `benchmarkImplementation`). When absent we
     * silently fall back to Play Integrity rather than crashing.
     *
     * For benchmark runs we also pre-seed the debug-store SharedPreferences
     * (the file the debug provider reads its UUID from) with a fixed token
     * either set by the test via `Settings.System.rusthub_appcheck_debug_token`
     * or compiled in via `BuildConfig.APPCHECK_DEBUG_TOKEN_FALLBACK`. This
     * keeps the same UUID across reinstalls so the Firebase Console only
     * has to know about one debug secret per developer.
     */
    private fun installAppCheckProvider(config: EnvironmentConfig) {
        val useDebug = config.isDebug || config.isBenchmark
        if (useDebug) {
            seedAppCheckDebugTokenIfRequested(config)
        }
        val factory: AppCheckProviderFactory = if (useDebug) {
            try {
                Class.forName(DEBUG_FACTORY_CLASS)
                @Suppress("UNCHECKED_CAST")
                val getInstance = Class.forName(DEBUG_FACTORY_CLASS)
                    .getDeclaredMethod("getInstance")
                getInstance.invoke(null) as AppCheckProviderFactory
            } catch (_: ClassNotFoundException) {
                Log.w(
                    APPCHECK_TAG,
                    "DebugAppCheckProviderFactory not on classpath, falling back to Play Integrity",
                )
                PlayIntegrityAppCheckProviderFactory.getInstance()
            } catch (t: Throwable) {
                Log.w(
                    APPCHECK_TAG,
                    "Failed to instantiate DebugAppCheckProviderFactory, falling back",
                    t,
                )
                PlayIntegrityAppCheckProviderFactory.getInstance()
            }
        } else {
            PlayIntegrityAppCheckProviderFactory.getInstance()
        }
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(factory)
        Log.d(
            APPCHECK_TAG,
            "App Check provider installed: ${factory.javaClass.simpleName} " +
                "(debug=$useDebug, isBenchmark=${config.isBenchmark})",
        )
    }

    /**
     * Read a fixed debug-token UUID first from `Settings.System` (set by the
     * macrobenchmark `setupBlock` via `adb shell settings put system ...`)
     * and then from `BuildConfig.APPCHECK_DEBUG_TOKEN_FALLBACK`. If a
     * non-blank value is found, write it into the debug provider's
     * SharedPreferences before the factory is constructed, so the provider
     * picks it up instead of generating a fresh random UUID per install.
     */
    private fun seedAppCheckDebugTokenIfRequested(config: EnvironmentConfig) {
        val fromSystem = runCatching {
            Settings.System.getString(contentResolver, SETTINGS_KEY_APPCHECK_DEBUG_TOKEN)
        }.getOrNull()
        val token = listOfNotNull(fromSystem, config.appCheckDebugTokenFallback)
            .firstOrNull { it.isNotBlank() }
            ?.takeIf { it.isNotBlank() }
            ?: run {
                Log.d(APPCHECK_TAG, "No fixed debug token configured; provider will generate one")
                return
            }
        try {
            getSharedPreferences(APPCHECK_DEBUG_STORE, Context.MODE_PRIVATE)
                .edit {
                    putString(APPCHECK_DEBUG_SECRET_KEY, token)
                }
            Log.d(
                APPCHECK_TAG,
                "Seeded fixed App Check debug token (length=${token.length})",
            )
        } catch (t: Throwable) {
            Log.w(APPCHECK_TAG, "Failed to seed App Check debug token", t)
        }
    }

    protected open val resolvedWorkManagerConfiguration: Configuration
        get() = workManagerConfiguration

    private companion object {
        private const val APPCHECK_TAG = "rusthub_appcheck"
        private const val DEBUG_FACTORY_CLASS =
            "com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory"
        private const val APPCHECK_DEBUG_STORE = "com.google.firebase.appcheck.debug.store"
        private const val APPCHECK_DEBUG_SECRET_KEY = "AppCheckDebugSecret"
        // Read-only system flag set by the macrobenchmark setupBlock via
        // `adb shell settings put system rusthub_appcheck_debug_token <uuid>`.
        private const val SETTINGS_KEY_APPCHECK_DEBUG_TOKEN = "rusthub_appcheck_debug_token"
    }
}
