package pl.cuyer.rusthub.presentation.di

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.StrictMode
import android.os.Trace
import android.provider.Settings
import android.util.Log
import androidx.work.Configuration
import androidx.work.WorkManager
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.vk.id.VKID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.dsl.module
import pl.cuyer.rusthub.SharedBuildConfig
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.usecase.RestoreCredentialsUseCase
import pl.cuyer.rusthub.util.ActivityProvider
import pl.cuyer.rusthub.util.AppCheckTokenProvider
import pl.cuyer.rusthub.util.AutomationFlags
import pl.cuyer.rusthub.util.BroadcastDeliveryCrashGuard
import pl.cuyer.rusthub.util.IncompleteInstall
import pl.cuyer.rusthub.util.NotificationPresenter
import pl.cuyer.rusthub.util.RaidReminderScheduler
import pl.cuyer.rusthub.work.CustomWorkerFactory


abstract class RustHubApplication : Application() {
    abstract val environmentConfig: EnvironmentConfig

    val koinReady = CompletableDeferred<Unit>()
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var activityProvider: ActivityProvider
    private var restoreMaintenanceJob: Job? = null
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
                        registrationManager = get(),
                        monumentRepository = get(),
                        monumentDataSource = get(),
                        monumentSyncDataSource = get(),
                        purchaseRepository = get(),
                        purchaseSyncDataSource = get(),
                        userRepository = get(),
                        authDataSource = get(),
                        raidReminderWork = get(),
                    )
                },
            )
            .build()
    }

    /** Process-scoped: a completed sign-in is covered even after its screen goes away. */
    fun startRestoreCredentialMaintenance() {
        if (restoreMaintenanceJob?.isActive == true) return
        restoreMaintenanceJob = applicationScope.launch {
            val restore: RestoreCredentialsUseCase = get()
            get<AuthDataSource>().getUser()
                .map { user -> user?.let { Triple(it.obfuscatedId, it.username, it.subscribed) } }
                .distinctUntilChanged()
                .collectLatest { account ->
                    RaidReminderScheduler(this@RustHubApplication).apply {
                        restoreLocal()
                        refresh()
                    }
                    if (account != null) {
                        withTimeoutOrNull(12_000L) { restore.ensureKey() }
                    }
                }
        }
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
            BroadcastDeliveryCrashGuard.install()
            val config = environmentConfig
            AndroidEnvironmentConfigHolder.initialize(config)
            applyAnalyticsCollectionPolicy(config)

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
                // Ahead of Koin, which is where the database comes from: an install
                // without its native libraries crashes on the first query.
                applyCrashlyticsCollectionPolicy()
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
     * Set Firebase Analytics collection for this launch, before anything can log an
     * event.
     *
     * The build decides the default through the `firebase_analytics_collection_enabled`
     * manifest meta-data (see `androidApp/build.gradle.kts`): on for `release`, off for
     * `debug` and the baseline-profile build types. This departs from it in two ways:
     *   * off on any build under [AutomationFlags.isAutomatedRun] (store screenshots,
     *     baseline profiles, macrobenchmarks) or on a Test Lab device, which is where
     *     Play's pre-launch reports run ([AutomationFlags.isTestLabDevice]);
     *   * otherwise on, for a build whose default is off, when
     *     [AutomationFlags.isAnalyticsDebugOptIn] is set.
     *
     * The setter runs even when the answer is just the manifest default, because the
     * SDK persists it (its `measurement_enabled` preference) and ranks it above the
     * manifest from then on: a phone that once hosted a benchmark would stay silent
     * after the flag is deleted, and a debug install that once opted in would keep
     * sending after the opt-in is gone.
     *
     * The default is read back from the merged manifest rather than derived from
     * [EnvironmentConfig.isDebug]: `nonMinifiedRelease` and `benchmarkRelease` are not
     * debuggable, yet ship with collection off, so `isDebug` would switch them back on.
     * It only stands in when the manifest cannot be read.
     */
    private fun applyAnalyticsCollectionPolicy(config: EnvironmentConfig) {
        val automated = AutomationFlags.isAutomatedRun(this)
        val testLab = AutomationFlags.isTestLabDevice(this)
        val debugOptIn = AutomationFlags.isAnalyticsDebugOptIn(this)
        val manifestDefault = runCatching { isAnalyticsCollectionEnabledInManifest() }
            .getOrElse { !config.isDebug }
        val enabled = !automated && !testLab && (manifestDefault || debugOptIn)
        FirebaseAnalytics.getInstance(this).setAnalyticsCollectionEnabled(enabled)
        Log.d(
            ANALYTICS_TAG,
            "Analytics collection enabled=$enabled (manifestDefault=$manifestDefault, " +
                "automated=$automated, testLab=$testLab, debugOptIn=$debugOptIn)",
        )
    }

    /**
     * `firebase_analytics_collection_enabled` from this app's own meta-data, read the
     * way the SDK reads it: absent means enabled.
     */
    private fun isAnalyticsCollectionEnabledInManifest(): Boolean {
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(PackageManager.GET_META_DATA.toLong()),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA)
        }
        return info.metaData?.getBoolean(ANALYTICS_COLLECTION_META_DATA, true) ?: true
    }

    /**
     * Keep crashes from installs that are not people using a working app out of
     * Crashlytics, so they stop counting against the crash-free rates.
     *
     * Collection goes off for the runs Analytics already excludes, automation
     * ([AutomationFlags.isAutomatedRun]) and Test Lab, where Play's pre-launch reports
     * run ([AutomationFlags.isTestLabDevice]), and for an install without this device's
     * native libraries ([IncompleteInstall.isMissingNativeLibraries]), which crashes on
     * its first database query however the app is written. Their crashes are still
     * written to disk, just never sent; Play Console keeps its own pre-launch crashes.
     *
     * Called off the main thread, because the native-library check loads SQLite (which
     * Room does on its first query anyway), and before Koin, so before anything can
     * open the database.
     *
     * The switch persists, like the Analytics one, so a launch that matches none of
     * these turns collection back on: a phone that once hosted a benchmark, or a
     * sideloaded copy that Play later updated in place, must not stay silent for good.
     * That write only happens while collection reads as off, so a working install never
     * pays for it. It pins `true`, which outranks the manifest, rather than clearing the
     * override with `setCrashlyticsCollectionEnabled(null)`. The two are the same while
     * no Crashlytics manifest flag exists; once one does, this must clear instead, or it
     * overrides that flag on every launch.
     */
    private fun applyCrashlyticsCollectionPolicy() {
        val reason = when {
            AutomationFlags.isAutomatedRun(this) -> "automated"
            AutomationFlags.isTestLabDevice(this) -> "testLab"
            IncompleteInstall.isMissingNativeLibraries(this) -> "missingNativeLibraries"
            else -> null
        }
        val crashlytics = FirebaseCrashlytics.getInstance()
        if (reason != null) {
            crashlytics.isCrashlyticsCollectionEnabled = false
        } else if (!crashlytics.isCrashlyticsCollectionEnabled) {
            crashlytics.isCrashlyticsCollectionEnabled = true
        }
        Log.d(
            CRASHLYTICS_TAG,
            "Crashlytics collection ${if (reason != null) "off ($reason)" else "default"}",
        )
    }

    /**
     * Install the App Check provider:
     *   * On debug builds, or whenever the macrobenchmark / baseline-profile
     *     setup has set `Settings.System.rusthub_skip_consent = "1"`, install
     *     the debug provider so the `:baselineprofile` run (which reinstalls
     *     the app on every iteration and never goes through Play Store) can
     *     attest with a registered fixed debug token.
     *   * Otherwise install Play Integrity.
     *
     * `Class.forName(...)` guards against the debug provider not being on
     * the classpath in some future dependency configuration. When absent we
     * silently fall back to Play Integrity rather than crashing.
     *
     * The `benchmarkRelease` build type that the `androidx.baselineprofile`
     * plugin auto-generates is not differentiable from a real `release`
     * build via `BuildConfig.DEBUG`, so we cannot use a build-time switch.
     * We piggy-back on the `Settings.System` flag the macrobenchmark
     * `setupBlock` already writes for the UMP bypass, keeping both
     * automation hooks unified.
     */
    private fun installAppCheckProvider(config: EnvironmentConfig) {
        val benchmarkFlag = AutomationFlags.isAutomatedRun(this)
        val useDebug = config.isDebug || benchmarkFlag
        if (useDebug) {
            seedAppCheckDebugTokenIfRequested()
        }
        val factory: AppCheckProviderFactory = if (useDebug) {
            try {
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
        val appCheck = FirebaseAppCheck.getInstance()
        // Two-arg overload. The one-arg form defers to
        // `FirebaseApp.isDataCollectionDefaultEnabled()`, which is not a
        // decision about token refresh and can be flipped by an unrelated
        // manifest or consent change.
        appCheck.installAppCheckProviderFactory(factory, true)
        armTokenAutoRefresh(appCheck)
        Log.d(
            APPCHECK_TAG,
            "App Check provider installed: ${factory.javaClass.simpleName} " +
                "(isDebug=${config.isDebug}, benchmarkFlag=$benchmarkFlag)",
        )

        // The benchmark / baseline-profile builds replace App Check with a
        // shared-secret header, so warming a token there would buy nothing and
        // add a debug-provider round trip to every measured startup.
        if (SharedBuildConfig.APP_CHECK_BYPASS_TOKEN.isBlank()) {
            AppCheckTokenProvider().warm()
        }
    }

    /**
     * Make App Check's own token refresher able to run at all.
     *
     * `setTokenAutoRefreshEnabled(true)` is necessary and nowhere near
     * sufficient. `TokenRefreshManager.shouldScheduleRefresh` also requires
     * `currentListenerCount > 0`, and that counter only moves when something
     * registers an App Check listener. Firestore, Storage, Functions and
     * Realtime Database each register one; RustHub uses none of them, and
     * nothing in Crashlytics, Analytics, Messaging, Installations, Performance
     * or Remote Config does either — verified against the shipped AARs. So the
     * count sat at zero and the refresher never once scheduled, in any state.
     *
     * That is why every token expiry (App Check tokens last an hour) was paid
     * cold and in line by whichever request drew the short straw, which on a
     * cold start is the one holding the splash screen.
     *
     * The listener is empty on purpose: it is registered for its effect on the
     * counter, not for its callback. Do not "clean it up" — deleting it silently
     * disables proactive refresh again. Registering it does not itself trigger
     * a fetch: `shouldScheduleRefresh` also needs `nextRefreshTimeMillis`, which
     * is only set once a token has actually been minted.
     *
     * Even armed, the SDK's refresher is foreground-only (`!isBackgrounded`,
     * driven by GMS's `BackgroundDetector`). Background work is covered by
     * [AppCheckTokenProvider.warm] at process start instead.
     */
    private fun armTokenAutoRefresh(appCheck: FirebaseAppCheck) {
        // Redundant against the two-arg `installAppCheckProviderFactory` above,
        // which sets the same flag. Kept so that this function alone is enough
        // to guarantee the invariant it is named for, whatever the install call
        // above is later changed to.
        appCheck.setTokenAutoRefreshEnabled(true)
        appCheck.addAppCheckListener { }
    }

    /**
     * Read the fixed App Check debug-token UUID set by the macrobenchmark
     * `setupBlock` via `adb shell settings put system rusthub_appcheck_debug_token <uuid>`.
     * If a non-blank value is found, write it into the debug provider's
     * SharedPreferences so the same UUID survives the per-iteration reinstall
     * the baseline-profile generator does — Firebase Console only needs to
     * know about one registered debug token per developer.
     *
     * The store name and key below are the ones
     * `com.google.firebase.appcheck.debug.internal.StorageHelper` reads:
     *
     * ```
     * PREFS_TEMPLATE   = "com.google.firebase.appcheck.debug.store.%s"  // FirebaseApp persistence key
     * DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
     * ```
     *
     * They are SDK internals, so they are verified against the artifact rather
     * than guessed. If a Firebase App Check upgrade ever changes them, the
     * symptom is a *fresh* UUID in the
     * `Enter this debug secret (…)` Logcat line on every install — which is
     * exactly what a mismatch here looked like before it was fixed.
     *
     * Uses `commit()` rather than `apply()`: the provider can read the secret
     * on a background executor immediately after
     * `installAppCheckProviderFactory`, so the write has to have landed by the
     * time this method returns.
     */
    private fun seedAppCheckDebugTokenIfRequested() {
        val token = runCatching {
            Settings.System.getString(contentResolver, SETTINGS_KEY_APPCHECK_DEBUG_TOKEN)
        }.getOrNull()
        if (token.isNullOrBlank()) {
            Log.d(APPCHECK_TAG, "No fixed debug token configured; provider will generate one")
            return
        }
        try {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val storeName = APPCHECK_DEBUG_STORE_TEMPLATE.format(persistenceKey)
            val committed = getSharedPreferences(storeName, Context.MODE_PRIVATE)
                .edit()
                .putString(APPCHECK_DEBUG_SECRET_KEY, token)
                .commit()
            Log.d(
                APPCHECK_TAG,
                "Seeded fixed App Check debug token $token into '$storeName' " +
                    "(committed=$committed). Register this value in the Firebase " +
                    "Console under App Check → Manage debug tokens.",
            )
        } catch (t: Throwable) {
            Log.w(APPCHECK_TAG, "Failed to seed App Check debug token", t)
        }
    }

    protected open val resolvedWorkManagerConfiguration: Configuration
        get() = workManagerConfiguration

    private companion object {
        private const val ANALYTICS_TAG = "rusthub_analytics"
        private const val ANALYTICS_COLLECTION_META_DATA = "firebase_analytics_collection_enabled"
        private const val CRASHLYTICS_TAG = "rusthub_crashlytics"
        private const val APPCHECK_TAG = "rusthub_appcheck"
        private const val DEBUG_FACTORY_CLASS =
            "com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory"
        // Mirrors StorageHelper.PREFS_TEMPLATE / DEBUG_SECRET_KEY in
        // com.google.firebase:firebase-appcheck-debug. The `%s` is
        // FirebaseApp.getPersistenceKey().
        private const val APPCHECK_DEBUG_STORE_TEMPLATE =
            "com.google.firebase.appcheck.debug.store.%s"
        private const val APPCHECK_DEBUG_SECRET_KEY =
            "com.google.firebase.appcheck.debug.DEBUG_SECRET"
        // Read-only system flag set by the macrobenchmark setupBlock via
        // `adb shell settings put system rusthub_appcheck_debug_token <uuid>`.
        private const val SETTINGS_KEY_APPCHECK_DEBUG_TOKEN = "rusthub_appcheck_debug_token"
    }
}
