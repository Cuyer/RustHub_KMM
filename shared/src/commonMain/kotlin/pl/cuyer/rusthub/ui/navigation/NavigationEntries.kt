@file:OptIn(ExperimentalMaterial3AdaptiveApi::class)

package pl.cuyer.rusthub.ui.navigation

import androidx.compose.runtime.remember
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RemoteConfigKeys
import pl.cuyer.rusthub.presentation.features.console.ConsoleServerViewModel
import pl.cuyer.rusthub.presentation.features.console.ConsoleServerDetailsViewModel
import pl.cuyer.rusthub.presentation.navigation.ConsoleServerDetails
import pl.cuyer.rusthub.ui.feature.console.ConsoleServerDetailsScreen
import androidx.compose.runtime.MutableState
import pl.cuyer.rusthub.ui.feature.console.ConsoleServerScreen
import pl.cuyer.rusthub.ui.feature.console.ServerPlatformSwitch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.icerock.moko.resources.compose.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.paging.compose.collectAsLazyPagingItems
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.items
import pl.cuyer.rusthub.monuments
import pl.cuyer.rusthub.raids
import pl.cuyer.rusthub.select_entry_for_details
import pl.cuyer.rusthub.servers
import pl.cuyer.rusthub.terms_conditions
import pl.cuyer.rusthub.ui.designsystem.AppDetailPanePlaceholder
import pl.cuyer.rusthub.ui.feature.about.AboutScreen
import pl.cuyer.rusthub.ui.feature.auth.ConfirmEmailScreen
import pl.cuyer.rusthub.ui.feature.auth.CredentialsScreen
import pl.cuyer.rusthub.ui.feature.auth.ResetPasswordScreen
import pl.cuyer.rusthub.ui.feature.auth.UpgradeAccountScreen
import pl.cuyer.rusthub.base_tab
import pl.cuyer.rusthub.domain.model.BaseSegment
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorViewModel
import pl.cuyer.rusthub.presentation.features.electricity.plans.ElectricityPlansViewModel
import pl.cuyer.rusthub.presentation.navigation.ElectricityEditor
import pl.cuyer.rusthub.presentation.navigation.ElectricityPlans
import pl.cuyer.rusthub.ui.feature.electricity.BaseHeader
import pl.cuyer.rusthub.ui.feature.electricity.ElectricityPlansScreen
import pl.cuyer.rusthub.ui.feature.electricity.editor.ElectricityEditorScreen
import pl.cuyer.rusthub.ui.feature.farming.FarmingScreen
import pl.cuyer.rusthub.ui.feature.item.ItemDetailsScreen
import pl.cuyer.rusthub.ui.feature.item.ItemScreen
import pl.cuyer.rusthub.ui.feature.monument.MonumentDetailsScreen
import pl.cuyer.rusthub.ui.feature.monument.MonumentScreen
import pl.cuyer.rusthub.ui.feature.onboarding.OnboardingScreen
import pl.cuyer.rusthub.ui.feature.raid.RaidDetailScreen
import pl.cuyer.rusthub.ui.feature.raid.RaidFormScreen
import pl.cuyer.rusthub.ui.feature.raid.RaidSchedulerScreen
import pl.cuyer.rusthub.ui.feature.server.ServerDetailsScreen
import pl.cuyer.rusthub.ui.feature.server.ServerScreen
import pl.cuyer.rusthub.ui.feature.settings.ChangePasswordScreen
import pl.cuyer.rusthub.ui.feature.settings.DeleteAccountScreen
import pl.cuyer.rusthub.ui.feature.settings.PrivacyPolicyScreen
import pl.cuyer.rusthub.ui.feature.settings.SettingsScreen
import pl.cuyer.rusthub.ui.feature.subscription.SubscriptionScreen
import pl.cuyer.rusthub.ui.navigation.Navigator
import pl.cuyer.rusthub.ui.navigation.ObserveAsEvents
import pl.cuyer.rusthub.common.Urls
import pl.cuyer.rusthub.util.ElectricityInterstitialController
import pl.cuyer.rusthub.util.FarmingInterstitialController
import pl.cuyer.rusthub.presentation.features.auth.confirm.ConfirmEmailViewModel
import pl.cuyer.rusthub.presentation.features.auth.credentials.CredentialsViewModel
import pl.cuyer.rusthub.presentation.features.auth.delete.DeleteAccountViewModel
import pl.cuyer.rusthub.presentation.features.auth.password.ChangePasswordViewModel
import pl.cuyer.rusthub.presentation.features.auth.password.ResetPasswordViewModel
import pl.cuyer.rusthub.presentation.features.auth.upgrade.UpgradeViewModel
import pl.cuyer.rusthub.presentation.features.farming.FarmingViewModel
import pl.cuyer.rusthub.presentation.features.item.ItemDetailsViewModel
import pl.cuyer.rusthub.presentation.features.item.ItemViewModel
import pl.cuyer.rusthub.presentation.features.monument.MonumentDetailsViewModel
import pl.cuyer.rusthub.presentation.features.monument.MonumentViewModel
import pl.cuyer.rusthub.presentation.features.onboarding.OnboardingViewModel
import pl.cuyer.rusthub.presentation.features.raid.RaidDetailViewModel
import pl.cuyer.rusthub.presentation.features.raid.RaidFormViewModel
import pl.cuyer.rusthub.presentation.features.raid.RaidSchedulerViewModel
import pl.cuyer.rusthub.presentation.features.server.ServerDetailsViewModel
import pl.cuyer.rusthub.presentation.features.server.ServerViewModel
import pl.cuyer.rusthub.presentation.features.settings.SettingsViewModel
import pl.cuyer.rusthub.presentation.features.subscription.SubscriptionViewModel
import pl.cuyer.rusthub.presentation.navigation.About
import pl.cuyer.rusthub.presentation.navigation.ChangePassword
import pl.cuyer.rusthub.presentation.navigation.ConfirmEmail
import pl.cuyer.rusthub.presentation.navigation.Credentials
import pl.cuyer.rusthub.presentation.navigation.DeleteAccount
import pl.cuyer.rusthub.presentation.navigation.FarmingCalculator
import pl.cuyer.rusthub.presentation.navigation.ItemDetails
import pl.cuyer.rusthub.presentation.navigation.ItemList
import pl.cuyer.rusthub.presentation.navigation.MonumentDetails
import pl.cuyer.rusthub.presentation.navigation.MonumentList
import pl.cuyer.rusthub.presentation.navigation.Onboarding
import pl.cuyer.rusthub.presentation.navigation.PrivacyPolicy
import pl.cuyer.rusthub.presentation.navigation.RaidDetail
import pl.cuyer.rusthub.presentation.navigation.RaidForm
import pl.cuyer.rusthub.presentation.navigation.RaidScheduler
import pl.cuyer.rusthub.presentation.navigation.ResetPassword
import pl.cuyer.rusthub.presentation.navigation.ServerDetails
import pl.cuyer.rusthub.presentation.navigation.ServerList
import pl.cuyer.rusthub.presentation.navigation.Settings
import pl.cuyer.rusthub.presentation.navigation.Subscription
import pl.cuyer.rusthub.presentation.navigation.Terms
import pl.cuyer.rusthub.presentation.navigation.UiEvent
import pl.cuyer.rusthub.presentation.navigation.UpgradeAccount

internal fun EntryProviderScope<NavKey>.registerAuthEntries(
    navigator: Navigator,
) {
    entry<Onboarding> {
        val viewModel = koinViewModel<OnboardingViewModel>()
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            when (event) {
                is UiEvent.Navigate -> if (event.destination == ServerList) navigator.resetTo(event.destination) else navigator.navigate(event.destination)
                else -> Unit
            }
        }
        OnboardingScreen(
            state = state,
            onAction = viewModel::onAction,
        )
    }
    entry<Credentials> { key ->
        val viewModel: CredentialsViewModel =
            koinViewModel {
                parametersOf(
                    key.email,
                    key.exists,
                    key.provider
                )
            }
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            when (event) {
                is UiEvent.Navigate -> if (event.destination == ServerList) navigator.resetTo(event.destination) else navigator.navigate(event.destination)
                is UiEvent.NavigateUp -> navigator.goBack()
                else -> Unit
            }
        }
        CredentialsScreen(
            state = state,
            onAction = viewModel::onAction,
        )
    }
    entry<ConfirmEmail> { key ->
        val viewModel = koinViewModel<ConfirmEmailViewModel> { parametersOf(key.source) }
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            when (event) {
                is UiEvent.Navigate -> navigator.navigate(event.destination)
                is UiEvent.NavigateUp -> navigator.goBack()
                else -> Unit
            }
        }
        ConfirmEmailScreen(
            state = state,
            onAction = viewModel::onAction,
        )
    }
    entry<ResetPassword> { key ->
        val viewModel: ResetPasswordViewModel =
            koinViewModel { parametersOf(key.email) }
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.NavigateUp) navigator.goBack()
        }
        ResetPasswordScreen(
            onNavigateUp = { navigator.goBack() },
            state = state,
            onAction = viewModel::onAction
        )
    }
    entry<ChangePassword> {
        val viewModel = koinViewModel<ChangePasswordViewModel>()
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.NavigateUp) navigator.goBack()
        }
        ChangePasswordScreen(
            onNavigateUp = { navigator.goBack() },
            state = state,
            onAction = viewModel::onAction
        )
    }
}

internal fun EntryProviderScope<NavKey>.registerServerEntries(
    navigator: Navigator,
    consoleSelected: MutableState<Boolean>,
) {
    entry<ServerList>(
        metadata = ListDetailSceneStrategy.listPane(
            sceneKey = ServerList,
            detailPlaceholder = {
                AppDetailPanePlaceholder(
                    icon = Icons.AutoMirrored.Filled.List,
                    title = stringResource(SharedRes.strings.servers),
                    message = stringResource(
                        SharedRes.strings.select_entry_for_details
                    ),
                )
            }
        )
    ) {
        val viewModel = koinViewModel<ServerViewModel>()
        val state = viewModel.state.collectAsStateWithLifecycle()
        val paging = viewModel.paging.collectAsLazyPagingItems()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.Navigate) navigator.navigate(event.destination)
        }
        val remoteConfig = koinInject<RemoteConfig>()
        val consoleEnabled = remember(remoteConfig) {
            remoteConfig.getBoolean(RemoteConfigKeys.CONSOLE_SERVERS_ENABLED)
        }
        var showConsole by consoleSelected
        val platformSwitch: (@Composable () -> Unit)? = if (consoleEnabled) {
            { ServerPlatformSwitch(showConsole = showConsole, onShowConsoleChange = { showConsole = it }) }
        } else {
            null
        }
        if (platformSwitch != null && showConsole) {
            val consoleViewModel = koinViewModel<ConsoleServerViewModel>()
            ObserveAsEvents(consoleViewModel.uiEvent) { event ->
                if (event is UiEvent.Navigate) navigator.navigate(event.destination)
            }
            ConsoleServerScreen(
                state = consoleViewModel.state.collectAsStateWithLifecycle(),
                onAction = consoleViewModel::onAction,
                pagedList = consoleViewModel.paging.collectAsLazyPagingItems(),
                listRefresh = consoleViewModel.listRefresh,
                platformSwitch = platformSwitch,
            )
        } else {
            ServerScreen(
                state = state,
                onAction = viewModel::onAction,
                pagedList = paging,
                platformSwitch = platformSwitch,
            )
        }
    }
    entry<ConsoleServerDetails>(
        metadata = ListDetailSceneStrategy.detailPane(sceneKey = ServerList)
    ) { key ->
        val viewModel: ConsoleServerDetailsViewModel = koinViewModel(
            key = key.hashId
        ) { parametersOf(key.hashId, key.name) }
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.Navigate) navigator.navigate(event.destination)
        }
        ConsoleServerDetailsScreen(
            state = viewModel.state.collectAsStateWithLifecycle(),
            onAction = viewModel::onAction,
            onNavigateUp = { navigator.goBack() },
        )
    }
    entry<ServerDetails>(
        metadata = ListDetailSceneStrategy.detailPane(sceneKey = ServerList)
    ) { key ->
        val viewModel: ServerDetailsViewModel = koinViewModel(
            key = key.id.toString()
        ) { parametersOf(key.id, key.name) }
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.Navigate) navigator.navigate(event.destination)
        }
        ServerDetailsScreen(
            state = state,
            onAction = viewModel::onAction,
            onNavigateUp = { navigator.goBack() },
        )
    }
}

internal fun EntryProviderScope<NavKey>.registerItemEntries(
    navigator: Navigator,
) {
    entry<ItemList>(
        metadata = ListDetailSceneStrategy.listPane(
            sceneKey = ItemList,
            detailPlaceholder = {
                AppDetailPanePlaceholder(
                    icon = Icons.Filled.Inventory,
                    title = stringResource(SharedRes.strings.items),
                    message = stringResource(
                        SharedRes.strings.select_entry_for_details
                    ),
                )
            }
        )
    ) {
        val viewModel = koinViewModel<ItemViewModel>()
        val state = viewModel.state.collectAsStateWithLifecycle()
        val paging = viewModel.paging.collectAsLazyPagingItems()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.Navigate) navigator.navigate(event.destination)
        }
        ItemScreen(
            state = state,
            pagedList = paging,
            onAction = viewModel::onAction,
        )
    }
    entry<ItemDetails>(
        metadata = ListDetailSceneStrategy.detailPane(sceneKey = ItemList)
    ) { key ->
        val viewModel: ItemDetailsViewModel = koinViewModel(key = key.id.toString()) {
            parametersOf(key.id, key.name, key.image)
        }
        val state = viewModel.state.collectAsStateWithLifecycle()
        ItemDetailsScreen(
            state = state,
            onNavigateUp = { navigator.goBack() },
            onAction = viewModel::onAction,
        )
    }
}

internal fun EntryProviderScope<NavKey>.registerMonumentEntries(
    navigator: Navigator,
) {
    entry<MonumentList>(
        metadata = ListDetailSceneStrategy.listPane(
            sceneKey = MonumentList,
            detailPlaceholder = {
                AppDetailPanePlaceholder(
                    icon = Icons.Filled.AccountBalance,
                    title = stringResource(SharedRes.strings.monuments),
                    message = stringResource(
                        SharedRes.strings.select_entry_for_details
                    ),
                )
            }
        )
    ) {
        val viewModel = koinViewModel<MonumentViewModel>()
        val state = viewModel.state.collectAsStateWithLifecycle()
        val paging = viewModel.paging.collectAsLazyPagingItems()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.Navigate) navigator.navigate(event.destination)
        }
        MonumentScreen(
            state = state,
            onAction = viewModel::onAction,
            pagedList = paging,
        )
    }
    entry<MonumentDetails>(
        metadata = ListDetailSceneStrategy.detailPane(sceneKey = MonumentList)
    ) { key ->
        val viewModel: MonumentDetailsViewModel =
            koinViewModel(key = key.slug) { parametersOf(key.slug) }
        val state = viewModel.state.collectAsStateWithLifecycle()
        MonumentDetailsScreen(
            state = state,
            // Handed the destination's own slug rather than the one the state publishes once
            // the monument loads: it keys the shared-element transition from the list row's
            // icon, which has to match on the transition's very first frame.
            slug = key.slug,
            onNavigateUp = { navigator.goBack() },
            onAction = viewModel::onAction,
        )
    }
}

internal fun EntryProviderScope<NavKey>.registerRaidEntries(
    navigator: Navigator,
) {
    entry<RaidScheduler>(
        metadata = ListDetailSceneStrategy.listPane(
            sceneKey = RaidScheduler,
            detailPlaceholder = {
                AppDetailPanePlaceholder(
                    icon = Icons.Filled.Event,
                    title = stringResource(SharedRes.strings.raids),
                    message = stringResource(
                        SharedRes.strings.select_entry_for_details
                    ),
                )
            }
        )
    ) {
        val viewModel = koinViewModel<RaidSchedulerViewModel>()
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.Navigate) navigator.navigate(event.destination)
        }
        RaidSchedulerScreen(
            state = state,
            onAction = viewModel::onAction,
        )
    }
    entry<RaidForm>(
        metadata = ListDetailSceneStrategy.detailPane(sceneKey = RaidScheduler)
    ) { key ->
        val viewModel: RaidFormViewModel = koinViewModel(key = key.raid?.id ?: "new") { parametersOf(key.raid) }
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            when (event) {
                is UiEvent.NavigateUp -> navigator.goBack()
                is UiEvent.Navigate -> navigator.navigate(event.destination)
                else -> Unit
            }
        }
        RaidFormScreen(
            state = state,
            onAction = viewModel::onAction,
            onNavigateUp = { navigator.goBack() }
        )
    }
    entry<RaidDetail>(
        metadata = ListDetailSceneStrategy.detailPane(sceneKey = RaidScheduler)
    ) { key ->
        val viewModel: RaidDetailViewModel =
            koinViewModel(key = key.raid.id) { parametersOf(key.raid) }
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            when (event) {
                is UiEvent.Navigate -> navigator.navigate(event.destination)
                is UiEvent.NavigateUp -> navigator.goBack()
                else -> Unit
            }
        }
        RaidDetailScreen(
            state = state,
            onAction = viewModel::onAction,
            onNavigateUp = { navigator.goBack() }
        )
    }
}

internal fun EntryProviderScope<NavKey>.registerFarmingEntry(
    navigator: Navigator,
    plannerEnabled: Boolean,
    onSelectBaseSegment: (BaseSegment) -> Unit,
) {
    entry<FarmingCalculator> {
        val viewModel = koinViewModel<FarmingViewModel>()
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.Navigate) navigator.navigate(event.destination)
        }

        val interstitialController: FarmingInterstitialController = koinInject()

        // Counted per reveal, not per plan id: the id is derived from what was
        // solved, so calculating the same library again used to count nothing.
        // Tracked rather than keyed purely off the reveal: the view model
        // outlives this composition, so leaving the tab and coming back (or
        // rotating) re-runs the effect with the retained reveal and would count
        // a solve that never happened. Saveable so rotation is covered too.
        // A counted solve only makes the next exit from Farming an opportunity
        // (see NavigationRoot); the ad never lands on the plan just asked for.
        var countedRevealId by rememberSaveable { mutableStateOf<Long?>(null) }
        val revealId = state.value.planRevealId
        LaunchedEffect(revealId) {
            if (revealId != null && revealId != countedRevealId) {
                countedRevealId = revealId
                interstitialController.onSolveCompleted()
            }
        }

        if (plannerEnabled) {
            FarmingScreen(
                state = state,
                onAction = viewModel::onAction,
                title = stringResource(SharedRes.strings.base_tab),
                header = {
                    BaseHeader(selected = BaseSegment.FARMING, onSelect = onSelectBaseSegment)
                },
            )
        } else {
            FarmingScreen(
                state = state,
                onAction = viewModel::onAction,
            )
        }
    }
}

/**
 * Base's Electricity segment and the editor it opens. Neither carries list/detail metadata:
 * the editor is always a single pane, never beside the list (plan Ruling 12).
 */
internal fun EntryProviderScope<NavKey>.registerElectricityEntries(
    navigator: Navigator,
    onSelectBaseSegment: (BaseSegment) -> Unit,
) {
    entry<ElectricityPlans> {
        val viewModel = koinViewModel<ElectricityPlansViewModel>()
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.Navigate) navigator.navigate(event.destination)
        }
        ElectricityPlansScreen(
            state = state,
            onAction = viewModel::onAction,
            header = {
                BaseHeader(selected = BaseSegment.ELECTRICITY, onSelect = onSelectBaseSegment)
            },
        )
    }

    entry<ElectricityEditor> { key ->
        val viewModel: ElectricityEditorViewModel = koinViewModel(key = key.planId) {
            parametersOf(key.planId)
        }
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            when (event) {
                is UiEvent.Navigate -> navigator.navigate(event.destination)
                is UiEvent.NavigateUp -> navigator.goBack()
                else -> Unit
            }
        }
        // Leaving the app writes the last edit now rather than after its quiet time, which a
        // killed process would never reach.
        LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
            viewModel.onAction(ElectricityEditorAction.Stop)
        }
        // A session that changed the plan or ran a simulation makes leaving the editor an
        // interstitial opportunity (see NavigationRoot). Counted once per entry: the view
        // model outlives this composition, and rotation keeps the flag.
        val interstitialController: ElectricityInterstitialController = koinInject()
        var countedEngagement by rememberSaveable { mutableStateOf(false) }
        val engaged = state.value.engaged
        LaunchedEffect(engaged) {
            if (engaged && !countedEngagement) {
                countedEngagement = true
                interstitialController.onSessionEngaged()
            }
        }
        ElectricityEditorScreen(state = state, onAction = viewModel::onAction)
    }
}

internal fun EntryProviderScope<NavKey>.registerSettingsEntries(
    navigator: Navigator,
) {
    entry<Settings> {
        val viewModel = koinViewModel<SettingsViewModel>()
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.Navigate) navigator.navigate(event.destination)
        }
        SettingsScreen(
            state = state,
            onAction = viewModel::onAction,
            onNavigateUp = { navigator.goBack() },
        )
    }
    entry<DeleteAccount> {
        val viewModel = koinViewModel<DeleteAccountViewModel>()
        val state = viewModel.state.collectAsStateWithLifecycle()
        DeleteAccountScreen(
            state = state,
            onAction = viewModel::onAction,
            onNavigateUp = { navigator.goBack() }
        )
    }
    entry<UpgradeAccount> { key ->
        val viewModel = koinViewModel<UpgradeViewModel> { parametersOf(key.source) }
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.NavigateUp) navigator.goBack()
        }
        UpgradeAccountScreen(
            state = state,
            onAction = viewModel::onAction,
        )
    }
}

internal fun EntryProviderScope<NavKey>.registerLegalEntries(
    navigator: Navigator,
) {
    entry<PrivacyPolicy> {
        PrivacyPolicyScreen(
            url = Urls.PRIVACY_POLICY_URL,
            onNavigateUp = { navigator.goBack() }
        )
    }
    entry<Terms> {
        PrivacyPolicyScreen(
            url = Urls.TERMS_URL,
            title = stringResource(SharedRes.strings.terms_conditions),
            onNavigateUp = { navigator.goBack() }
        )
    }
    entry<About> {
        AboutScreen(
            onNavigateUp = { navigator.goBack() }
        )
    }
}

internal fun EntryProviderScope<NavKey>.registerSubscriptionEntry(
    navigator: Navigator,
) {
    entry<Subscription> { key ->
        val viewModel: SubscriptionViewModel = koinViewModel {
            parametersOf(key.plan, key.source)
        }
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.NavigateUp) navigator.goBack()
        }
        SubscriptionScreen(
            state = state,
            onAction = viewModel::onAction,
            onNavigateUp = { navigator.goBack() },
            onPrivacyPolicy = { navigator.navigate(PrivacyPolicy) },
            onTerms = { navigator.navigate(Terms) }
        )
    }
}

@Composable
internal fun rememberNavigationEntryProvider(
    navigator: Navigator,
    consoleSelected: MutableState<Boolean>,
    plannerEnabled: Boolean,
    onSelectBaseSegment: (BaseSegment) -> Unit,
): (NavKey) -> androidx.navigation3.runtime.NavEntry<NavKey> {
    return entryProvider {
        registerAuthEntries(navigator)
        registerServerEntries(navigator, consoleSelected)
        registerItemEntries(navigator)
        registerMonumentEntries(navigator)
        registerRaidEntries(navigator)
        registerFarmingEntry(navigator, plannerEnabled, onSelectBaseSegment)
        registerElectricityEntries(navigator, onSelectBaseSegment)
        registerSettingsEntries(navigator)
        registerLegalEntries(navigator)
        registerSubscriptionEntry(navigator)
    }
}
