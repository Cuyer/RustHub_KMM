package pl.cuyer.rusthub.android

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.flow.collectLatest
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import pl.cuyer.rusthub.android.ads.BannerAdCard
import pl.cuyer.rusthub.android.ads.RemoveAdsOfferDialog
import pl.cuyer.rusthub.android.navigation.BottomNavKey
import pl.cuyer.rusthub.android.navigation.NavigationState
import pl.cuyer.rusthub.android.navigation.Navigator
import pl.cuyer.rusthub.android.navigation.ObserveAsEvents
import pl.cuyer.rusthub.android.navigation.bottomNavItems
import pl.cuyer.rusthub.android.navigation.toEntries
import pl.cuyer.rusthub.common.user.UserEvent
import pl.cuyer.rusthub.common.user.UserEventController
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.presentation.features.ads.AdAction
import pl.cuyer.rusthub.presentation.features.ads.AdPlacementViewModel
import pl.cuyer.rusthub.presentation.navigation.About
import pl.cuyer.rusthub.presentation.navigation.ChangePassword
import pl.cuyer.rusthub.presentation.navigation.DeleteAccount
import pl.cuyer.rusthub.presentation.navigation.ItemDetails
import pl.cuyer.rusthub.presentation.navigation.ItemList
import pl.cuyer.rusthub.presentation.navigation.MonumentDetails
import pl.cuyer.rusthub.presentation.navigation.MonumentList
import pl.cuyer.rusthub.presentation.navigation.Onboarding
import pl.cuyer.rusthub.presentation.navigation.RaidForm
import pl.cuyer.rusthub.presentation.navigation.RaidScheduler
import pl.cuyer.rusthub.presentation.navigation.ServerDetails
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.presentation.navigation.Settings
import pl.cuyer.rusthub.presentation.navigation.Subscription
import pl.cuyer.rusthub.presentation.navigation.UpgradeAccount
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarType
import pl.cuyer.rusthub.util.AuthLogoutLogger

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3AdaptiveApi::class
)
@Composable
fun NavigationRoot(navigationState: NavigationState) {
    val snackbarHostState = remember { SnackbarHostState() }
    var snackbarType by remember { mutableStateOf(SnackbarType.Default) }
    val keyboardController by rememberUpdatedState(LocalSoftwareKeyboardController.current)
    val updatedNavigationState by rememberUpdatedState(navigationState)
    val navigator = Navigator(updatedNavigationState)

    LaunchedEffect(snackbarHostState) {
        SnackbarController.events.collectLatest { event ->
            keyboardController?.hide()
            snackbarType = event.type
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.action?.name,
                duration = when (event.duration) {
                    Duration.SHORT -> SnackbarDuration.Short
                    Duration.LONG -> SnackbarDuration.Long
                    Duration.INDEFINITE -> SnackbarDuration.Indefinite
                }
            )
            if (result == SnackbarResult.ActionPerformed) {
                event.action?.action?.invoke()
            }
        }
    }

    ObserveAsEvents(flow = UserEventController.events, key1 = navigationState) { event ->
        if (event is UserEvent.LoggedOut) {
            AuthLogoutLogger.debug(
                event = "navigation.logged_out_event",
                details = "currentTopLevel=${navigationState.currentTopLevelKey} " +
                    "currentKey=${navigationState.currentKey}"
            )
            navigationState.resetTo(Onboarding)
            AuthLogoutLogger.debug("navigation.reset_to_onboarding_done")
        }
    }

    val currentBottomNav = navigationState.currentTopLevelKey.toBottomNavKey()

    if (currentBottomNav != null) {
        NavigationSuiteScaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            navigationItems = { BottomBarItems(currentBottomNav) { navigator.navigate(it.root) } },
            content = {
                AppScaffold(
                    snackbarHostState = snackbarHostState,
                    snackbarType = snackbarType,
                    navigationState = navigationState,
                    navigator = navigator,
                    hasBottomNav = true,
                )
            }
        )
    } else {
        AppScaffold(
            snackbarHostState = snackbarHostState,
            snackbarType = snackbarType,
            navigationState = navigationState,
            navigator = navigator,
            hasBottomNav = false,
        )
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun AppScaffold(
    snackbarHostState: SnackbarHostState,
    snackbarType: SnackbarType,
    navigationState: NavigationState,
    navigator: Navigator,
    modifier: Modifier = Modifier,
    hasBottomNav: Boolean
) {
    val entryProvider = rememberNavigationEntryProvider(navigator)
    val entries = navigationState.toEntries(entryProvider)
    val listDetailStrategy = rememberListDetailSceneStrategy<NavKey>()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        bottomBar = { if (hasBottomNav) GlobalBottomBannerAd() },
        snackbarHost = {
            val snackbarModifier = if (hasBottomNav) {
                Modifier
            } else {
                Modifier.navigationBarsPadding()
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = snackbarModifier,
                snackbar = { snackbarData ->
                    Snackbar(
                        actionOnNewLine = snackbarType == SnackbarType.LongText,
                        snackbarData = snackbarData,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                }
            )
        },
        content = { contentPadding ->
            SharedTransitionLayout {
                NavDisplay(
                    entries = entries,
                    sharedTransitionScope = this,
                    modifier = Modifier
                        .padding(contentPadding)
                        .consumeWindowInsets(contentPadding),
                    sceneStrategies = listOf(listDetailStrategy),
                    transitionSpec = {
                        fadeIn(
                            animationSpec = spring(
                                stiffness = Spring.StiffnessLow,
                                dampingRatio = Spring.DampingRatioLowBouncy
                            )
                        ) togetherWith
                                fadeOut(
                                    animationSpec = spring(
                                        stiffness = Spring.StiffnessLow,
                                        dampingRatio = Spring.DampingRatioLowBouncy
                                    )
                                )
                    },
                    popTransitionSpec = {
                        fadeIn(
                            animationSpec = spring(
                                stiffness = Spring.StiffnessLow,
                                dampingRatio = Spring.DampingRatioLowBouncy
                            )
                        ) togetherWith
                                fadeOut(
                                    animationSpec = spring(
                                        stiffness = Spring.StiffnessLow,
                                        dampingRatio = Spring.DampingRatioLowBouncy
                                    )
                                )
                    },
                    onBack = { navigator.goBack() },
                )
            }
        },
    )
}

/**
 * The single banner anchored above the bottom navigation bar. Rendered as the
 * inner [Scaffold]'s bottom bar so content padding reserves space for it and
 * list content is never covered. Emits nothing until ads are eligible.
 */
@Composable
private fun GlobalBottomBannerAd() {
    val adViewModel = koinViewModel<AdPlacementViewModel>(key = AdPlacement.BANNER.name) {
        parametersOf(AdPlacement.BANNER)
    }
    val adState by adViewModel.state.collectAsStateWithLifecycle()
    if (adState.showRemoveAdsOffer) {
        RemoveAdsOfferDialog(
            isAdReady = adState.isRewardedAdReady,
            onAction = adViewModel::onAction,
        )
    }
    if (adState.showAds) {
        BannerAdCard(
            placement = AdPlacement.BANNER,
            modifier = Modifier.fillMaxWidth(),
            onDismissClick = { adViewModel.onAction(AdAction.RequestRemoveAds) },
        )
    }
}

@Composable
private fun BottomBarItems(
    current: BottomNavKey,
    onNavigate: (BottomNavKey) -> Unit
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    fun safeNavigate(item: BottomNavKey) {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        onNavigate(item)
    }

    bottomNavItems.forEach { item ->
        NavigationSuiteItem(
            // Test tags drive macrobenchmark journeys via `By.res(...)` —
            // localized content descriptions can't be relied on across the
            // 8 supported locales, so we anchor automation here.
            modifier = Modifier.testTag(item.testTag),
            selected = current == item,
            onClick = { safeNavigate(item) },
            icon = {
                Icon(
                    imageVector = item.icon,
                    contentDescription = stringResource(item.labelResId)
                )
            },
            label = { Text(stringResource(item.labelResId)) }
        )
    }
}

private fun NavKey?.toBottomNavKey(): BottomNavKey? = when (this) {
    ServerList, is ServerDetails -> BottomNavKey.Servers
    ItemList, is ItemDetails -> BottomNavKey.Items
    MonumentList, is MonumentDetails -> BottomNavKey.Monuments
    RaidScheduler, is RaidForm -> BottomNavKey.Raids
    Settings, ChangePassword, DeleteAccount, is UpgradeAccount, About, is Subscription ->
        BottomNavKey.Settings

    else -> null
}
