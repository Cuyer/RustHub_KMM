package pl.cuyer.rusthub.ui.navigation

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.PaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteItem
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldValue
import androidx.compose.material3.adaptive.navigationsuite.rememberNavigationSuiteScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import dev.icerock.moko.resources.compose.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.saveable.rememberSaveable
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.presentation.features.ads.AdPlacementViewModel
import pl.cuyer.rusthub.ui.util.rememberPlatformActivity
import pl.cuyer.rusthub.util.ElectricityInterstitialController
import pl.cuyer.rusthub.util.FarmingInterstitialController
import pl.cuyer.rusthub.ui.designsystem.LocalSharedTransitionScope
import pl.cuyer.rusthub.ui.navigation.BottomNavKey
import pl.cuyer.rusthub.ui.navigation.NavigationState
import pl.cuyer.rusthub.ui.navigation.Navigator
import pl.cuyer.rusthub.ui.navigation.ObserveAsEvents
import pl.cuyer.rusthub.ui.navigation.toEntries
import pl.cuyer.rusthub.ui.designsystem.GlobalBottomBannerAdSlot
import pl.cuyer.rusthub.ui.theme.LocalOpenSettings
import pl.cuyer.rusthub.ui.util.rememberIsShortWindow
import pl.cuyer.rusthub.ui.util.automationScreen
import pl.cuyer.rusthub.common.user.UserEvent
import pl.cuyer.rusthub.common.user.UserEventController
import pl.cuyer.rusthub.domain.model.BaseSegment
import pl.cuyer.rusthub.domain.model.NotificationDeepLink
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.domain.usecase.GetRaidByIdUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveBaseSegmentUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.SetBaseSegmentUseCase
import pl.cuyer.rusthub.presentation.navigation.About
import pl.cuyer.rusthub.presentation.navigation.ChangePassword
import pl.cuyer.rusthub.presentation.navigation.DeleteAccount
import pl.cuyer.rusthub.presentation.navigation.ElectricityEditor
import pl.cuyer.rusthub.presentation.navigation.FarmingCalculator
import pl.cuyer.rusthub.presentation.navigation.Onboarding
import pl.cuyer.rusthub.presentation.navigation.PrivacyPolicy
import pl.cuyer.rusthub.presentation.navigation.RaidDetail
import pl.cuyer.rusthub.presentation.navigation.RaidScheduler
import pl.cuyer.rusthub.presentation.navigation.ConsoleServerDetails
import pl.cuyer.rusthub.presentation.navigation.ServerDetails
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.presentation.navigation.Settings
import pl.cuyer.rusthub.presentation.navigation.Subscription
import pl.cuyer.rusthub.presentation.navigation.Terms
import pl.cuyer.rusthub.presentation.navigation.UpgradeAccount
import pl.cuyer.rusthub.presentation.navigation.toAnalyticsScreenName
import pl.cuyer.rusthub.presentation.snackbar.Duration
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.presentation.snackbar.SnackbarType
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.AuthLogoutLogger

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3AdaptiveApi::class
)
@Composable
fun NavigationRoot(
    navigationState: NavigationState,
    // Created here unless the host needs them to outlive this root, as iOS does across its
    // language key. Either way above the scaffold branch below; see NavEntryDecorators.
    entryDecorators: NavEntryDecorators = rememberNavEntryDecorators(navigationState),
    deepLinks: MutableStateFlow<NotificationDeepLink?> = remember { MutableStateFlow(null) },
    onEnterAuthenticatedShell: () -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var snackbarType by remember { mutableStateOf(SnackbarType.Default) }
    val keyboardController by rememberUpdatedState(LocalSoftwareKeyboardController.current)
    // Remembered: Navigator has no equals, so a fresh instance per recomposition would fail
    // the skip comparison of everything it is passed to (AppScaffold, the bottom bar lambdas).
    val navigator = remember(navigationState) { Navigator(navigationState) }
    // The server list's PC | Console choice. Held here rather than in the list entry so
    // a console notification can select it before pushing the console details.
    val consoleSelected = rememberSaveable { mutableStateOf(false) }
    val remoteConfig: RemoteConfig = koinInject()
    // Read once: a Remote Config fetch mid-session never swaps the bar under the reader.
    // A store-screenshot run (AutomationScreen) always shows the planner, whatever Remote
    // Config says, so the frames do not depend on the live rollout.
    val screenshotRun = automationScreen() != null
    val plannerEnabled = remember(remoteConfig, screenshotRun) {
        screenshotRun || remoteConfig.getBoolean(RemoteConfigKeys.ELECTRICITY_PLANNER_ENABLED)
    }
    val analytics: AppAnalytics = koinInject()
    // A ViewModel of the host rather than state of this root: see ScreenViewTracker.
    val screenViewTracker = viewModel { ScreenViewTracker() }
    val getRaidById: GetRaidByIdUseCase = koinInject()
    // The farming interstitial's eligibility and the controller that paces it;
    // the ad is shown on the way out of the Farming tab (see below).
    val farmingInterstitial: FarmingInterstitialController = koinInject()
    val farmingAdViewModel = koinViewModel<AdPlacementViewModel>(
        key = AdPlacement.FARMING_RESULT.name
    ) { parametersOf(AdPlacement.FARMING_RESULT) }
    val farmingAdState = farmingAdViewModel.state.collectAsStateWithLifecycle()
    val platformActivity = rememberPlatformActivity()
    val latestActivity by rememberUpdatedState(platformActivity)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val farmingAdsAllowed = farmingAdState.value.showAds
    LaunchedEffect(farmingAdsAllowed) {
        farmingInterstitial.updateEligibility(farmingAdsAllowed)
    }
    // The electricity planner's interstitial, shown on the way out of the editor (see below).
    val electricityInterstitial: ElectricityInterstitialController = koinInject()
    val electricityAdViewModel = koinViewModel<AdPlacementViewModel>(
        key = AdPlacement.ELECTRICITY_PLAN.name
    ) { parametersOf(AdPlacement.ELECTRICITY_PLAN) }
    val electricityAdState = electricityAdViewModel.state.collectAsStateWithLifecycle()
    val electricityAdsAllowed = electricityAdState.value.showAds
    LaunchedEffect(electricityAdsAllowed) {
        electricityInterstitial.updateEligibility(electricityAdsAllowed)
    }

    // Notification taps. Each link is consumed exactly once — the tab is
    // selected first, then the detail pushed onto that tab's stack, so Back
    // lands on the list rather than exiting the app.
    LaunchedEffect(navigationState) {
        deepLinks.filterNotNull().collect { link ->
            // Auth gate. `startKey` is Onboarding until a successful sign-in
            // calls resetTo(ServerList), so this is how we know the user is not
            // signed in. Without it a notification tap drops a logged-out user
            // straight into the app shell, past onboarding.
            if (navigationState.startKey == Onboarding) {
                deepLinks.value = null
                return@collect
            }
            // A notification took the reader out of Farming, not a choice they
            // made, so it is never the farming interstitial's opportunity.
            farmingInterstitial.onExternalNavigation()
            when (link) {
                is NotificationDeepLink.Server -> {
                    navigator.navigate(ServerList)
                    navigator.navigate(
                        ServerDetails(id = link.id, name = link.name.orEmpty())
                    )
                }

                is NotificationDeepLink.Raid -> {
                    // Looked up before navigating, so both keys land in the same
                    // frame. Selecting the tab first and then suspending on the
                    // lookup left the scheduler on top long enough for the screen
                    // tracker below to report a visit the user never made.
                    // Absent only if the raid was deleted since the push was
                    // sent; the scheduler list is the sensible landing spot.
                    val raid = getRaidById(link.id)
                    navigator.navigate(RaidScheduler)
                    raid?.let { navigator.navigate(RaidDetail(it)) }
                }

                // A console wipe alert opens the console list, then the server. With the
                // console kill switch off it stops at the PC list rather than reviving
                // a hidden screen.
                is NotificationDeepLink.ConsoleServer -> {
                    navigator.navigate(ServerList)
                    if (remoteConfig.getBoolean(RemoteConfigKeys.CONSOLE_SERVERS_ENABLED)) {
                        consoleSelected.value = true
                        navigator.navigate(
                            ConsoleServerDetails(hashId = link.hashId, name = link.name.orEmpty())
                        )
                    }
                }

                // The list is the destination, not a step towards one - the
                // force-wipe broadcast names no server.
                NotificationDeepLink.Servers -> navigator.navigate(ServerList)
            }
            deepLinks.value = null
        }
    }

    // Store screenshots: an automated run opens straight on its frame's screen.
    AutomationScreenEffect(navigationState, navigator)

    // Single integration point for screen tracking: `currentKey` is already a
    // derivedStateOf, so this fires once per destination change for every
    // screen in the app.
    LaunchedEffect(navigationState) {
        // A link still being routed is about to replace what is on screen (the
        // raid lookup suspends on the database), so the first report waits for
        // it. Otherwise a cold start from a raid push reports the start
        // destination it only passes through.
        deepLinks.first { it == null }
        snapshotFlow { navigationState.currentKey }
            .collect { key ->
                // This effect starts over with every NavigationState, including
                // the one a recreation rebuilds; the tracker keeps that from
                // reporting the screen the user is already on a second time.
                if (screenViewTracker.shouldReport(key)) {
                    analytics.log(AnalyticsEvent.ScreenView(key.toAnalyticsScreenName()))
                }
            }
    }

    // Leaving Farming after a calculation is the farming interstitial's
    // opportunity; FarmingInterstitialController decides and paces. Watched on
    // the top-level key rather than in the bar's click handler, so Back out of
    // the tab counts as much as a tab tap - Back never went through the bar.
    // Only a landing on another tab qualifies: Settings, the paywall and
    // sign-in are no place for an ad. The first emission just records where
    // the reader is, so a recreation or a restore is never an exit.
    LaunchedEffect(navigationState) {
        var previous: NavKey? = null
        snapshotFlow { navigationState.currentTopLevelKey }
            .collect { key ->
                val leftFarming = previous == FarmingCalculator && key != FarmingCalculator
                previous = key
                if (!leftFarming) return@collect
                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    farmingInterstitial.onExternalNavigation()
                    return@collect
                }
                // One frame first, so the ad covers the destination being opened
                // rather than the plan being left.
                withFrameNanos { }
                farmingInterstitial.onLeftFarming(
                    activity = latestActivity,
                    // Base's Electricity segment counts as a tab (spec §7).
                    towardsTab = key.toBottomNavKey(plannerEnabled) != null,
                )
            }
    }

    // Leaving the electricity editor after a session that changed the plan or ran a
    // simulation is the planner's interstitial opportunity (spec §7, plan 3b ruling 17);
    // ElectricityInterstitialController decides and paces. Watched on the current key, as the
    // editor sits on the Base stack: editor over editor (a duplicate) is not leaving. The
    // first emission only records where the reader is, as for Farming.
    LaunchedEffect(navigationState) {
        var previous: NavKey? = null
        snapshotFlow { navigationState.currentKey }
            .collect { key ->
                val left = leftElectricityEditor(previous, key)
                previous = key
                if (!left) return@collect
                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    electricityInterstitial.onExternalNavigation()
                    return@collect
                }
                // One frame first, so the ad covers where the player is heading.
                withFrameNanos { }
                electricityInterstitial.onLeftEditor(activity = latestActivity)
            }
    }

    // Deliberately NOT gated on repeatOnLifecycle(STARTED), unlike the ObserveAsEvents
    // collectors below: SnackbarController's flow is replay = 0, so with no active collector
    // an event raised while the app is backgrounded (a ViewModel MainScope outliving onStop —
    // e.g. a password change resolving after Home is pressed) would be dropped permanently.
    // Keeping the collector alive across stop costs one suspended coroutine and preserves
    // those events.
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


    val currentTopLevelKey = navigationState.currentTopLevelKey

    // Three independent questions, deliberately answered separately.
    //
    // `selectedBottomNav` is presentation only: which bar item lights up. Settings
    // is top level but has no bar item any more, so over it the item stays on the
    // tab Settings was opened from: the bar is hidden there, and only ever seen
    // sliding away and back, which it should do without dropping its selection.
    //
    // `hidesNavigationBar` is true on the Settings stack, and under any key that
    // owns the whole display: a bar destination can push such a screen.
    //
    // `isAuthenticatedShell` is the gate for deferred work that must not run
    // over onboarding (today: the UMP consent form). It has to stay true for
    // every signed-in top-level stack — including Settings — otherwise a user
    // whose first post-login screen is Settings would never be prompted.
    //
    // The first two are derived so they only invalidate when the answer flips,
    // not on every push and pop inside a tab.
    val selectedBottomNav by remember(navigationState) {
        derivedStateOf {
            navigationState.topLevelStack
                .lastOrNull { it.toBottomNavKey(plannerEnabled) != null }
                ?.toBottomNavKey(plannerEnabled)
        }
    }
    val hidesNavigationBar by remember(navigationState) {
        derivedStateOf {
            navigationState.currentTopLevelKey.toBottomNavKey(plannerEnabled) == null ||
                navigationState.currentKey.hidesNavigationBar()
        }
    }
    val isAuthenticatedShell = currentTopLevelKey.isAuthenticatedShellKey()
    val enterAuthenticatedShell by rememberUpdatedState(onEnterAuthenticatedShell)
    LaunchedEffect(isAuthenticatedShell) {
        if (isAuthenticatedShell) enterAuthenticatedShell()
    }

    // Screens surface Settings through the top-bar gear, so the lambda is
    // published here rather than threaded through every screen signature.
    val openSettings: () -> Unit = remember(navigationState) {
        { navigator.navigate(Settings) }
    }

    // Base: the bar opens the segment shown last, and the switch remembers each choice.
    // The write runs in this root's scope, which outlives the segment being left.
    val observeBaseSegment: ObserveBaseSegmentUseCase = koinInject()
    val setBaseSegment: SetBaseSegmentUseCase = koinInject()
    val lastBaseSegment by remember(observeBaseSegment) { observeBaseSegment() }
        .collectAsStateWithLifecycle(initialValue = BaseSegment.ELECTRICITY)
    val rootScope = rememberCoroutineScope()
    val onSelectBaseSegment: (BaseSegment) -> Unit = remember(navigator, setBaseSegment) {
        { segment ->
            navigator.switchSegment(segment.rootKey())
            rootScope.launch { setBaseSegment(segment) }
        }
    }

    CompositionLocalProvider(LocalOpenSettings provides openSettings) {
        // One scaffold, and so one NavDisplay, for the whole signed-in shell.
        // Settings is signed in but no longer a bar destination - entered from
        // the gear, dismissed with up - so the bar hides over it through the
        // scaffold state, as it does over the paywall: a bar with nothing
        // selected would misrepresent it as a sibling of the tabs.
        //
        // Settings used to get a scaffold of its own, and the back gesture out
        // of it crashed on every tab ("Key ItemList ... was used multiple times",
        // 1.8.29). Both NavDisplays shared the SaveableStateHolder remembered
        // above this branch; the gesture had already drawn the tab's entry in
        // the leaving one, and Navigation 3 keeps entries in movableContentOf,
        // which Compose disposes at the end of the frame - after the arriving
        // display has registered the same key.
        //
        // Signing in and out still swap scaffolds. They start a new session,
        // and with it new decorators, so the two displays never share a holder.
        if (isAuthenticatedShell) {
            // Hiding through the scaffold state rather than by dropping the
            // scaffold: swapping the branch would tear down [AppScaffold] with
            // it, and the NavDisplay underneath would lose its transition, and
            // every entry its plain remembered state, every time the paywall
            // opens or closes. The initial value keeps a restore straight onto a
            // hidden destination from animating a bar the user never saw.
            val navigationSuiteState = rememberNavigationSuiteScaffoldState(
                initialValue = if (hidesNavigationBar) {
                    NavigationSuiteScaffoldValue.Hidden
                } else {
                    NavigationSuiteScaffoldValue.Visible
                }
            )
            LaunchedEffect(hidesNavigationBar) {
                if (hidesNavigationBar) {
                    navigationSuiteState.hide()
                } else {
                    navigationSuiteState.show()
                }
            }
            // A short window - every phone on its side - gets the rail. The
            // default keeps a bottom bar whenever the HEIGHT is compact, which
            // put 64 dp of bar under the banner in the one posture with no
            // height to spare; the rail spends width instead, which a short
            // window has plenty of. The compact rail, not the wide one: five
            // items at the wide rail's spacing overran a 427 dp window and the
            // last label was cut, and 80 dp of width is all the icons need.
            val navigationSuiteType = if (rememberIsShortWindow()) {
                NavigationSuiteType.NavigationRail
            } else {
                NavigationSuiteScaffoldDefaults.navigationSuiteType(currentWindowAdaptiveInfoV2())
            }
            NavigationSuiteScaffold(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                state = navigationSuiteState,
                navigationSuiteType = navigationSuiteType,
                navigationItems = {
                    BottomBarItems(
                        items = bottomNavItems(plannerEnabled),
                        current = selectedBottomNav,
                    ) { item ->
                        val current = navigationState.currentTopLevelKey
                        val destination = when {
                            item != BottomNavKey.Base -> item.root
                            // Over Base, like any tab: back to the shown segment's root.
                            current.toBottomNavKey(plannerEnabled) == BottomNavKey.Base ->
                                current
                            else -> lastBaseSegment.rootKey()
                        }
                        navigator.navigate(destination)
                    }
                },
                content = {
                    AppScaffold(
                        snackbarHostState = snackbarHostState,
                        snackbarType = snackbarType,
                        navigationState = navigationState,
                        entryDecorators = entryDecorators,
                        navigator = navigator,
                        consoleSelected = consoleSelected,
                        plannerEnabled = plannerEnabled,
                        onSelectBaseSegment = onSelectBaseSegment,
                        hasBottomNav = !hidesNavigationBar,
                        navigationBarBelow = navigationSuiteType.isNavigationBar(),
                    )
                }
            )
        } else {
            AppScaffold(
                snackbarHostState = snackbarHostState,
                snackbarType = snackbarType,
                navigationState = navigationState,
                entryDecorators = entryDecorators,
                navigator = navigator,
                consoleSelected = consoleSelected,
                plannerEnabled = plannerEnabled,
                onSelectBaseSegment = onSelectBaseSegment,
                hasBottomNav = false,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun AppScaffold(
    snackbarHostState: SnackbarHostState,
    snackbarType: SnackbarType,
    navigationState: NavigationState,
    entryDecorators: NavEntryDecorators,
    navigator: Navigator,
    consoleSelected: MutableState<Boolean>,
    plannerEnabled: Boolean,
    onSelectBaseSegment: (BaseSegment) -> Unit,
    modifier: Modifier = Modifier,
    hasBottomNav: Boolean,
    navigationBarBelow: Boolean = false,
) {
    val entryProvider = rememberNavigationEntryProvider(
        navigator = navigator,
        consoleSelected = consoleSelected,
        plannerEnabled = plannerEnabled,
        onSelectBaseSegment = onSelectBaseSegment,
    )
    val entries = navigationState.toEntries(entryProvider, entryDecorators)
    // One pane in a short window, by directive rather than by swapping scene
    // strategies: the directive keeps a phone's scene stable across rotation (see
    // rememberSinglePaneOnCompactHeightDirective), and screens read the same
    // rule via rememberIsTwoPane.
    val paneDirective = rememberSinglePaneOnCompactHeightDirective()
    val listDetailStrategy = rememberListDetailSceneStrategy<NavKey>(
        directive = paneDirective,
    )
    // The pane count the display below was built for. When the window changes it, the
    // display is dropped for a frame and rebuilt for the new count instead of swapping its
    // scene in place, which throws (see rememberSinglePaneOnCompactHeightDirective). Every
    // screen's ViewModel and saved state live in [entryDecorators], above this, so the
    // rebuild keeps them, as Android keeps them across the recreation a rotation causes.
    val paneCount = paneDirective.maxHorizontalPartitions
    var builtPaneCount by remember { mutableIntStateOf(paneCount) }
    val bottomInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)

    // Plain layout instead of a material Scaffold. The outer chrome only ever stacked the nav
    // content above the banner ad and floated the snackbar over it — none of which needs
    // Scaffold's slot machinery, and Scaffold is SubcomposeLayout-backed, so keeping it here
    // meant every destination paid for two layers of measure-phase subcomposition (this one
    // plus the screen's own Scaffold) on each constraint change.
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Column(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    // Cutout avoidance, once, for every destination. Screens set
                    // their list content padding to start = 0 / end = 0 on
                    // purpose so rows bleed to the edges, and each one asked
                    // safeDrawing for the bottom edge only — so the horizontal
                    // display-cutout inset was dropped app-wide and in landscape
                    // on a notched device the first column of every list ran
                    // under the notch. windowInsetsPadding (unlike
                    // asPaddingValues) both respects and performs consumption,
                    // so nested screens cannot double-apply it. In portrait the
                    // inset is zero and this changes nothing.
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                    )
                    // With the banner slot (and the navigation bar below it, or beside a rail
                    // the slot's own padding) covering the bottom edge, bottom insets are
                    // irrelevant to the content area — consuming them here replicates the old
                    // Scaffold's consumeWindowInsets(contentPadding).
                    //
                    // Switched between the inset and none rather than added and removed, like
                    // the snackbar's padding below. When both were added and removed, opening
                    // Settings attached the snackbar's padding in the same frame this
                    // consumption went away; the padding still counted the bottom inset as
                    // consumed and padded nothing, so the snackbar sat under the band
                    // RustHubBackground paints over the inset (seen on iOS).
                    .consumeWindowInsets(if (hasBottomNav) bottomInsets else NoWindowInsets)
            ) {
                if (builtPaneCount != paneCount) {
                    // Runs after the frame that dropped the display, whose entries Compose
                    // disposes at the end of that frame; the new display composes in the next.
                    LaunchedEffect(paneCount) { builtPaneCount = paneCount }
                } else {
                    SharedTransitionLayout {
                        val navTransitions = rememberRustHubNavTransitions()
                        CompositionLocalProvider(
                            LocalSharedTransitionScope provides this@SharedTransitionLayout
                        ) {
                            NavDisplay(
                                entries = entries,
                                sharedTransitionScope = this@SharedTransitionLayout,
                                modifier = Modifier.fillMaxSize(),
                                sceneStrategies = listOf(listDetailStrategy),
                                transitionSpec = navTransitions.push,
                                popTransitionSpec = navTransitions.pop,
                                predictivePopTransitionSpec = navTransitions.predictivePop,
                                onBack = { navigator.goBack() },
                            )
                        }
                    }
                }
                SnackbarHost(
                    hostState = snackbarHostState,
                    // RustHubBackground paints an opaque band over the navigation bar inset,
                    // above everything here. On a bar destination this Box already ends above
                    // it - the bar, or beside a rail the banner slot, takes the inset - so
                    // only the other destinations pad.
                    modifier = Modifier
                        .windowInsetsPadding(
                            if (hasBottomNav) NoWindowInsets else WindowInsets.navigationBars
                        )
                        .align(Alignment.BottomCenter),
                    snackbar = { snackbarData ->
                        // A snackbar has to read as a layer above the page, and
                        // its action has to read as a control. surfaceContainerLow
                        // is a page surface: against the sand background it barely
                        // separated, and the action inherited inversePrimary - a
                        // colour meant for an inverted surface - which measured
                        // 1.40:1 on it, far under the 4.5:1 floor and effectively
                        // invisible. The inverse trio is the pairing Material
                        // designs for this: 12.61:1 for the label and 8.89:1 for
                        // the action, and a dark bar that clearly floats.
                        Snackbar(
                            actionOnNewLine = snackbarType == SnackbarType.LongText,
                            snackbarData = snackbarData,
                            containerColor = MaterialTheme.colorScheme.inverseSurface,
                            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                            actionColor = MaterialTheme.colorScheme.inversePrimary,
                        )
                    }
                )
            }
            if (hasBottomNav) {
                Box(
                    // With a rail there is no bar under the slot to take the gesture inset,
                    // so the slot takes it itself. That is every rail, not only a short
                    // window's: tablets get one too, and there nothing took the inset, so
                    // RustHubBackground's band covered the bottom of the banner, and of the
                    // snackbar over an empty slot (13 of its 48 dp on an iPad).
                    modifier = Modifier.windowInsetsPadding(
                        if (navigationBarBelow) NoWindowInsets else bottomInsets
                    )
                ) {
                    GlobalBottomBannerAdSlot()
                }
            }
        }
    }
}

/**
 * The list-detail pane directive, held to a single pane while the window is compact in
 * height.
 *
 * Material's directive only looks at width, and an iPhone turned sideways is wider than the
 * 840 dp expanded threshold, so every rotation swapped the single-pane scene for the two-pane
 * one and back. That scene swap is where Navigation 3 crashes on iOS: the list entry belongs to
 * both scenes while they cross-fade, and the second provider of its saveable state throws
 * "Key ServerList was used multiple times" (reproduced on the simulator, on builds from before
 * this change too). A phone in landscape has 400 dp of height to give two panes, which is no
 * layout at all; keeping it single-pane both ways means there is no scene to switch to on
 * rotation.
 *
 * Tablets do still switch: every iPad but the 13-inch ones is narrower than 840 dp in portrait
 * (the 10th-generation iPad is 820 dp) and wider in landscape, so turning one swapped the scene
 * in place and threw the same exception (1.0.11 on iPadOS 18). Split View and resizable windows
 * cross the threshold too, which is why [AppScaffold] rebuilds the display across any change
 * of pane count rather than this directive trying to rule the swap out.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun rememberSinglePaneOnCompactHeightDirective(): PaneScaffoldDirective {
    val directive = calculatePaneScaffoldDirective(currentWindowAdaptiveInfoV2())
    val compactHeight = rememberIsShortWindow()
    return remember(directive, compactHeight) {
        if (compactHeight && directive.maxHorizontalPartitions > 1) {
            directive.copy(maxHorizontalPartitions = 1)
        } else {
            directive
        }
    }
}

@Composable
private fun BottomBarItems(
    items: List<BottomNavKey>,
    current: BottomNavKey?,
    onNavigate: (BottomNavKey) -> Unit
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    fun safeNavigate(item: BottomNavKey) {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        onNavigate(item)
    }

    items.forEach { item ->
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
            label = {
                Text(
                    text = stringResource(item.labelResId),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        )
    }
}

/**
 * Whether this key takes over the whole display while it is on top of its sub
 * stack. Subscription is the paywall: it is pushed from Settings, from a
 * server's alerts toggle and from the raid limit, so on every route but the
 * Settings one it lands on a stack that does show the bar. Leaving the tabs up
 * over it both invites a tab switch mid-purchase and lets the global banner ad
 * sit under the screen selling the ad-free upgrade.
 *
 * The two legal screens are here because the paywall links to them: they are
 * otherwise only reachable from Settings, where the bar is already gone, so
 * listing them costs nothing and stops the bar from sliding back in when the
 * user opens the terms and then returns to the offer.
 *
 * The electricity editor takes the whole display for its board, and the banner
 * goes with the bar (spec §7).
 */
internal fun NavKey.hidesNavigationBar(): Boolean = when (this) {
    is Subscription, PrivacyPolicy, Terms, is ElectricityEditor -> true
    else -> false
}

/** The value [AppScaffold]'s inset modifiers switch to instead of being removed. */
private val NoWindowInsets = WindowInsets(0, 0, 0, 0)

/** Whether this suite is a bar under the content rather than a rail beside it. */
private fun NavigationSuiteType.isNavigationBar(): Boolean =
    this == NavigationSuiteType.ShortNavigationBarCompact ||
        this == NavigationSuiteType.ShortNavigationBarMedium ||
        this == NavigationSuiteType.NavigationBar

/**
 * Whether this key belongs to the signed-in shell — every destination that is
 * only reachable after a successful sign-in, which is exactly where the
 * navigation suite renders. Broader than [toBottomNavKey] because the Settings
 * stack has no bar item; keeping it here is what preserves the "the screen
 * after logging in is on display" signal for a session that lands on Settings.
 */
private fun NavKey?.isAuthenticatedShellKey(): Boolean = when (this) {
    Settings, ChangePassword, DeleteAccount, is UpgradeAccount, About, is Subscription -> true
    // Either flag value: every bar root maps to an item, Base's segments included.
    else -> toBottomNavKey(plannerEnabled = false) != null
}
