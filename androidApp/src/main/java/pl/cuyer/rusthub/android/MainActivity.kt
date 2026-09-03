package pl.cuyer.rusthub.android

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Trace
import android.util.Log
import androidx.activity.SystemBarStyle
import androidx.activity.compose.ReportDrawnWhen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.ExperimentalComposeApi
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get
import org.koin.androidx.viewmodel.ext.android.getViewModel
import pl.cuyer.rusthub.ui.RustHubBackground
import pl.cuyer.rusthub.ui.navigation.NavigationRoot
import pl.cuyer.rusthub.ui.navigation.rememberNavigationState
import pl.cuyer.rusthub.ui.navigation.topLevelNavKeys
import pl.cuyer.rusthub.ui.theme.RustHubTheme
import pl.cuyer.rusthub.android.util.composeUtil.isSystemInDarkTheme
import pl.cuyer.rusthub.domain.model.NotificationDeepLink
import pl.cuyer.rusthub.domain.model.Theme
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.usecase.ShowSubscriptionMessagesUseCase
import pl.cuyer.rusthub.presentation.di.RustHubApplication
import pl.cuyer.rusthub.presentation.features.startup.StartupViewModel
import pl.cuyer.rusthub.presentation.navigation.Onboarding
import pl.cuyer.rusthub.util.AdsSessionCoordinator
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.AutomationFlags
import pl.cuyer.rusthub.util.InAppUpdateManager
import pl.cuyer.rusthub.util.NotificationPresenter

class MainActivity : AppCompatActivity() {
    private lateinit var startupViewModel: StartupViewModel
    private lateinit var inAppUpdateManager: InAppUpdateManager

    /**
     * Pending notification tap, consumed once by [NavigationRoot].
     *
     * Held here rather than passed straight through because the intent can
     * arrive before the nav graph exists (cold start) or while it is already
     * composed (`onNewIntent`).
     */
    private val pendingDeepLink = MutableStateFlow<NotificationDeepLink?>(null)

    private lateinit var updateLauncher: ActivityResultLauncher<IntentSenderRequest>

    /**
     * Benchmark / baseline-profile bypass flag, read once in [onCreate].
     * Held as a field because [requestAdsConsent] runs later, off the back of
     * navigation rather than of activity creation.
     */
    private var skipForBenchmark = false

    /** Guards against re-running UMP when the shell is re-entered (re-login). */
    private var adsConsentRequested = false

    /** In-flight Play in-app-messaging pass; one at a time is enough. */
    private var subscriptionMessagesJob: Job? = null

    @OptIn(ExperimentalComposeApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        // Macrobenchmark TraceSectionMetric("MainActivity.onCreate") attributes
        // wall-clock here against the cold-start metric. Keep the section
        // name stable.
        Trace.beginSection("MainActivity.onCreate")
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        val app = application as RustHubApplication

        splashScreen.setKeepOnScreenCondition {
            !app.koinReady.isCompleted ||
                    (this::startupViewModel.isInitialized && startupViewModel.state.value.isLoading)
        }

        // Read the benchmark/baseline-profile bypass flag once. Tests set it
        // via `adb shell settings put system rusthub_skip_consent 1` before
        // starting the activity. When set we skip the UMP consent dialog and
        // the in-app update prompt because both can race the journey UI.
        skipForBenchmark = AutomationFlags.isAutomatedRun(this)
        if (skipForBenchmark) {
            Log.d(TAG, "rusthub_skip_consent=1 → benchmark/profile mode, skipping UMP + IAU")
        }

        updateLauncher =
            registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
                if (this::inAppUpdateManager.isInitialized) {
                    inAppUpdateManager.onUpdateResult(result, this)
                }
            }

        lifecycleScope.launch {
            app.koinReady.await()
            startupViewModel = getViewModel()
            consumeDeepLink(intent)

            var themeSettings by mutableStateOf(
                ThemeSettings(
                    darkTheme = false,
                    dynamicColor = false
                )
            )

            launch {
                lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    combine(
                        isSystemInDarkTheme(),
                        startupViewModel.state
                    ) { systemDark, uiState ->
                        ThemeSettings(
                            darkTheme = when (uiState.theme) {
                                Theme.SYSTEM -> systemDark
                                Theme.LIGHT -> false
                                Theme.DARK -> true
                            },
                            dynamicColor = uiState.dynamicColors
                        )
                    }.onEach { themeSettings = it }
                        .map { it.darkTheme }
                        .distinctUntilChanged()
                        .collect { darkTheme ->
                            val barStyle = if (darkTheme) {
                                SystemBarStyle.dark(scrim = Color.TRANSPARENT)
                            } else {
                                SystemBarStyle.light(
                                    scrim = Color.TRANSPARENT,
                                    darkScrim = Color.TRANSPARENT
                                )
                            }
                            enableEdgeToEdge(
                                navigationBarStyle = barStyle,
                                statusBarStyle = barStyle
                            )
                        }
                }
            }

            setContent {
                RustHubTheme(
                    darkTheme = themeSettings.darkTheme,
                    dynamicColor = themeSettings.dynamicColor
                ) {
                    val state = startupViewModel.state.collectAsStateWithLifecycle()
                    // TTFD floor: without any fully-drawn signal, StartupTimingMetric can only
                    // report first-frame time. ServerScreen adds the "first page of content is
                    // on screen" condition on top; the reporter fires once all conditions hold.
                    ReportDrawnWhen { !state.value.isLoading }
                    if (!state.value.isLoading) {
                        val navigationState = rememberNavigationState(
                            startKey = state.value.startDestination,
                            topLevelKeys = (topLevelNavKeys + Onboarding).toImmutableSet(),
                        )

                        RustHubBackground {
                            NavigationRoot(
                                navigationState = navigationState,
                                deepLinks = pendingDeepLink,
                                onEnterAuthenticatedShell = ::requestAdsConsent,
                            )
                        }
                    }
                }
            }


            window.decorView.post {
                if (isFinishing || isDestroyed) return@post

                lifecycleScope.launch(Dispatchers.Main.immediate) {
                    if (isFinishing || isDestroyed) return@launch

                    if (skipForBenchmark) {
                        // In-app update can pop a system dialog mid-journey.
                        // Skip during automation.
                        Log.d(TAG, "Benchmark flag set, skipping inAppUpdateManager.check")
                    } else {
                        inAppUpdateManager = get()
                        inAppUpdateManager.attach(this@MainActivity, updateLauncher)
                        inAppUpdateManager.check()
                    }
                }
            }
        }
        Trace.endSection()
    }

    /**
     * Runs the UMP consent flow.
     *
     * Deliberately *not* fired at app launch: on a first run that would drop
     * the consent form on top of onboarding, before the user has agreed to
     * anything. [NavigationRoot] calls this the moment the signed-in app shell
     * is on screen — which for a returning user is immediately after startup,
     * and for a new one is the screen right after sign-in / continue-as-guest.
     * The banner placement is already composed by then, so the ad shows as
     * soon as consent resolves and the GMA SDK reports ready.
     *
     * The subscriber check is deliberately *not* here: it lives inside
     * [AdsSessionCoordinator.gatherConsent], which is the one call both hosts
     * make, so a subscriber is spared the form and the ad SDK on iOS as well.
     */
    private fun requestAdsConsent() {
        if (adsConsentRequested) return
        adsConsentRequested = true

        if (skipForBenchmark && !AutomationFlags.isAdsEnabledForAutomation(this)) {
            // Default automation path: bypass consent entirely, because
            // requestConsentInfoUpdate is a network call and a startup profile
            // wants zero races. AdsConsentManager honours the same flag
            // SDK-side as belt-and-braces.
            Log.d(TAG, "Benchmark flag set, skipping AdsSessionCoordinator.gatherConsent")
            return
        }
        if (skipForBenchmark) {
            // Ads-enabled automation: let the flow run. Skipping it is what
            // kept every ad class out of the baseline profile — no consent
            // means canRequestAds stays false, the GMA SDK never initialises,
            // and nothing ad-related is there to record. The form still cannot
            // appear, because AdsConsentManager forces an unregulated
            // geography under the same flag.
            Log.d(TAG, "Benchmark flag set with ads enabled, gathering consent for real")
        }

        // Posted rather than run inline: this is called from composition, and
        // the UMP entry points touch disk on the calling thread. Letting the
        // frame that revealed the shell draw first keeps that off the critical
        // path, exactly as the old app-launch call site did.
        window.decorView.post {
            if (isFinishing || isDestroyed) return@post
            runCatching {
                get<AdsSessionCoordinator>().gatherConsent(
                    activity = this,
                    source = "post_auth"
                )
            }.onFailure { throwable ->
                Log.e(TAG, "Post-auth ads consent failed", throwable)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeDeepLink(intent)
    }

    /**
     * Handles a notification tap: logs the open, then queues any
     * `rusthub://open/...` target for [NavigationRoot] to route.
     *
     * `push_opened` is logged even when there is no deep link so the open rate
     * stays comparable across payloads that predate the deep-link keys.
     */
    private fun consumeDeepLink(intent: Intent?) {
        intent ?: return
        val uri = intent.data
        val link = uri
            ?.takeIf {
                it.scheme == NotificationDeepLink.SCHEME && it.host == NotificationDeepLink.HOST
            }
            ?.let {
                NotificationDeepLink.fromPathSegments(
                    segments = it.pathSegments.orEmpty(),
                    name = it.getQueryParameter(NotificationDeepLink.QUERY_NAME),
                )
            }

        intent.getStringExtra(NotificationPresenter.EXTRA_NOTIFICATION_TYPE)?.let { type ->
            get<AppAnalytics>().log(
                AnalyticsEvent.PushOpened(type = type, hadDeepLink = link != null)
            )
            // Consumed — otherwise a config change re-delivers the same intent
            // and double-counts the open.
            intent.removeExtra(NotificationPresenter.EXTRA_NOTIFICATION_TYPE)
        }
        link?.let { pendingDeepLink.value = it }
    }

    override fun onResume() {
        super.onResume()
        if (this::inAppUpdateManager.isInitialized) {
            inAppUpdateManager.onResume()
        }
        // Gives Google Play a chance to show its transactional messages
        // (grace-period / account-hold payment fixes, opt-in price increases).
        // Play decides whether anything needs showing, so this is a cheap
        // no-op on most resumes.
        if (subscriptionMessagesJob?.isActive != true) {
            subscriptionMessagesJob = lifecycleScope.launch {
                runCatching { get<ShowSubscriptionMessagesUseCase>().invoke(this@MainActivity) }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    private companion object {
        private const val TAG = "MainActivity"
    }
}

@Immutable
private data class ThemeSettings(
    val darkTheme: Boolean,
    val dynamicColor: Boolean,
)
