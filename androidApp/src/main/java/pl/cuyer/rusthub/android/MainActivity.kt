package pl.cuyer.rusthub.android

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.ComposeRuntimeFlags
import androidx.compose.runtime.ExperimentalComposeApi
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.get
import org.koin.androidx.viewmodel.ext.android.getViewModel
import pl.cuyer.rusthub.android.navigation.bottomNavItems
import pl.cuyer.rusthub.android.navigation.rememberNavigationState
import pl.cuyer.rusthub.android.theme.RustHubTheme
import pl.cuyer.rusthub.android.util.composeUtil.isSystemInDarkTheme
import pl.cuyer.rusthub.domain.model.Theme
import pl.cuyer.rusthub.presentation.features.startup.StartupViewModel
import pl.cuyer.rusthub.presentation.navigation.Onboarding
import pl.cuyer.rusthub.domain.usecase.ads.ClearAllNativeAdsUseCase
import pl.cuyer.rusthub.util.InAppUpdateManager
import pl.cuyer.rusthub.util.AdsSessionCoordinator
import kotlinx.collections.immutable.*
import pl.cuyer.rusthub.presentation.di.RustHubApplication

class MainActivity : AppCompatActivity() {
    private lateinit var startupViewModel: StartupViewModel
    private lateinit var inAppUpdateManager: InAppUpdateManager

    private lateinit var updateLauncher: ActivityResultLauncher<IntentSenderRequest>

    @OptIn(ExperimentalComposeApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        val app = application as RustHubApplication

        splashScreen.setKeepOnScreenCondition {
            !app.koinReady.isCompleted ||
                    (this::startupViewModel.isInitialized && startupViewModel.state.value.isLoading)
        }

        updateLauncher =
            registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
                if (this::inAppUpdateManager.isInitialized) {
                    inAppUpdateManager.onUpdateResult(result, this)
                }
            }

        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.CREATED) {
                app.koinReady.await()
                startupViewModel = getViewModel()
                inAppUpdateManager = get()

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
                                enableEdgeToEdge(
                                    navigationBarStyle = if (darkTheme) {
                                        SystemBarStyle.dark(
                                            scrim = Color.TRANSPARENT
                                        )
                                    } else {
                                        SystemBarStyle.light(
                                            scrim = Color.TRANSPARENT,
                                            darkScrim = Color.TRANSPARENT
                                        )
                                    },
                                    statusBarStyle = if (darkTheme) {
                                        SystemBarStyle.dark(
                                            scrim = Color.TRANSPARENT
                                        )
                                    } else {
                                        SystemBarStyle.light(
                                            scrim = Color.TRANSPARENT,
                                            darkScrim = Color.TRANSPARENT
                                        )
                                    }
                                )
                            }
                    }
                }

                // Heavy SDK init off the main thread to avoid ANR.
                launch(Dispatchers.IO) {
                    val adMobTestDeviceIds =
                        app.environmentConfig.adMobTestDeviceIds
                    if (adMobTestDeviceIds.isNotEmpty()) {
                        MobileAds.setRequestConfiguration(
                            RequestConfiguration.Builder()
                                .setTestDeviceIds(adMobTestDeviceIds)
                                .build()
                        )
                    }
                    MobileAds.initialize(this@MainActivity)
                    // Consent must run on the UI thread (UMP requirement).
                    withContext(Dispatchers.Main.immediate) {
                        get<AdsSessionCoordinator>().gatherConsent(
                            activity = this@MainActivity,
                            source = "app_launch"
                        )
                    }
                }

                inAppUpdateManager.setLauncher(
                    updateLauncher,
                    this@MainActivity
                )
                // Run in a separate coroutine so it does not
                // block setContent while talking to Play Core.
                launch {
                    inAppUpdateManager.check(this@MainActivity)
                }

                setContent {
                    RustHubTheme(
                        darkTheme = themeSettings.darkTheme,
                        dynamicColor = themeSettings.dynamicColor
                    ) {
                        val state = startupViewModel.state.collectAsStateWithLifecycle()
                        if (!state.value.isLoading) {
                            val navigationState = rememberNavigationState(
                                startKey = state.value.startDestination,
                                topLevelKeys = (bottomNavItems.map { it.root } + Onboarding).toSet(),
                            )

                            RustHubBackground {
                                NavigationRoot(navigationState = navigationState)
                            }
                        }
                    }
                }

                splashScreen.setKeepOnScreenCondition {
                    startupViewModel.state.value.isLoading
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (this::inAppUpdateManager.isInitialized) {
            inAppUpdateManager.onResume(this)
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            val app = application as RustHubApplication
            if (app.koinReady.isCompleted) {
                runCatching { get<ClearAllNativeAdsUseCase>()() }
            }
        }
        super.onDestroy()
    }
}

@Immutable
private data class ThemeSettings(
    val darkTheme: Boolean,
    val dynamicColor: Boolean,
)
