@file:OptIn(ExperimentalMaterial3AdaptiveApi::class)

package pl.cuyer.rusthub.android

import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.paging.compose.collectAsLazyPagingItems
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.android.feature.about.AboutScreen
import pl.cuyer.rusthub.android.feature.auth.ConfirmEmailScreen
import pl.cuyer.rusthub.android.feature.auth.CredentialsScreen
import pl.cuyer.rusthub.android.feature.auth.ResetPasswordScreen
import pl.cuyer.rusthub.android.feature.auth.UpgradeAccountScreen
import pl.cuyer.rusthub.android.feature.item.ItemDetailsScreen
import pl.cuyer.rusthub.android.feature.item.ItemScreen
import pl.cuyer.rusthub.android.feature.monument.MonumentDetailsScreen
import pl.cuyer.rusthub.android.feature.monument.MonumentScreen
import pl.cuyer.rusthub.android.feature.onboarding.OnboardingScreen
import pl.cuyer.rusthub.android.feature.raid.RaidDetailScreen
import pl.cuyer.rusthub.android.feature.raid.RaidFormScreen
import pl.cuyer.rusthub.android.feature.raid.RaidSchedulerScreen
import pl.cuyer.rusthub.android.feature.server.ServerDetailsScreen
import pl.cuyer.rusthub.android.feature.server.ServerScreen
import pl.cuyer.rusthub.android.feature.settings.ChangePasswordScreen
import pl.cuyer.rusthub.android.feature.settings.DeleteAccountScreen
import pl.cuyer.rusthub.android.feature.settings.PrivacyPolicyScreen
import pl.cuyer.rusthub.android.feature.settings.SettingsScreen
import pl.cuyer.rusthub.android.feature.subscription.SubscriptionScreen
import pl.cuyer.rusthub.android.navigation.Navigator
import pl.cuyer.rusthub.android.navigation.ObserveAsEvents
import pl.cuyer.rusthub.common.Urls
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.presentation.features.ads.NativeAdPlacementViewModel
import pl.cuyer.rusthub.presentation.features.auth.confirm.ConfirmEmailViewModel
import pl.cuyer.rusthub.presentation.features.auth.credentials.CredentialsViewModel
import pl.cuyer.rusthub.presentation.features.auth.delete.DeleteAccountViewModel
import pl.cuyer.rusthub.presentation.features.auth.password.ChangePasswordViewModel
import pl.cuyer.rusthub.presentation.features.auth.password.ResetPasswordViewModel
import pl.cuyer.rusthub.presentation.features.auth.upgrade.UpgradeViewModel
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
            navigator::navigate,
            navigator::resetTo,
            state,
            viewModel::onAction,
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
            navigator::navigate,
            navigator::resetTo,
            state,
            viewModel::onAction,
            onNavigateUp = { navigator.goBack() },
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
            onNavigate = navigator::navigate,
            onNavigateUp = { navigator.goBack() }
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
) {
    entry<ServerList>(metadata = ListDetailSceneStrategy.listPane()) {
        val viewModel = koinViewModel<ServerViewModel>()
        val adViewModel = koinViewModel<NativeAdPlacementViewModel>(
            key = AdPlacement.SERVER_LIST.name
        ) { parametersOf(AdPlacement.SERVER_LIST) }
        val state = viewModel.state.collectAsStateWithLifecycle()
        val paging = viewModel.paging.collectAsLazyPagingItems()
        val adState = adViewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.Navigate) navigator.navigate(event.destination)
        }
        ServerScreen(
            state = state,
            onAction = viewModel::onAction,
            pagedList = paging,
            onNavigate = navigator::navigate,
            adState = adState,
            onAdAction = adViewModel::onAction
        )
    }
    entry<ServerDetails>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
        val viewModel: ServerDetailsViewModel = koinViewModel(
            key = key.id.toString()
        ) { parametersOf(key.id, key.name) }
        val state = viewModel.state.collectAsStateWithLifecycle()
        val adViewModel = koinViewModel<NativeAdPlacementViewModel>(
            key = AdPlacement.SERVER_DETAILS.name
        ) { parametersOf(AdPlacement.SERVER_DETAILS) }
        val adState = adViewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.Navigate) navigator.navigate(event.destination)
        }
        ServerDetailsScreen(
            state = state,
            onAction = viewModel::onAction,
            onNavigate = navigator::navigate,
            onNavigateUp = { navigator.goBack() },
            adState = adState,
            onAdAction = adViewModel::onAction,
        )
    }
}

internal fun EntryProviderScope<NavKey>.registerItemEntries(
    navigator: Navigator,
) {
    entry<ItemList>(metadata = ListDetailSceneStrategy.listPane()) {
        val viewModel = koinViewModel<ItemViewModel>()
        val adViewModel = koinViewModel<NativeAdPlacementViewModel>(
            key = AdPlacement.ITEM_LIST.name
        ) { parametersOf(AdPlacement.ITEM_LIST) }
        val state = viewModel.state.collectAsStateWithLifecycle()
        val paging = viewModel.paging.collectAsLazyPagingItems()
        val adState = adViewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.Navigate) navigator.navigate(event.destination)
        }
        ItemScreen(
            state = state,
            pagedList = paging,
            onAction = viewModel::onAction,
            onNavigate = navigator::navigate,
            adState = adState,
            onAdAction = adViewModel::onAction
        )
    }
    entry<ItemDetails>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
        val viewModel: ItemDetailsViewModel = koinViewModel(key = key.id.toString()) {
            parametersOf(key.id, key.name)
        }
        val state = viewModel.state.collectAsStateWithLifecycle()
        val adViewModel = koinViewModel<NativeAdPlacementViewModel>(
            key = AdPlacement.ITEM_DETAILS.name
        ) { parametersOf(AdPlacement.ITEM_DETAILS) }
        val adState = adViewModel.state.collectAsStateWithLifecycle()
        ItemDetailsScreen(
            state = state,
            onNavigateUp = { navigator.goBack() },
            onAction = viewModel::onAction,
            adState = adState,
            onAdAction = adViewModel::onAction,
        )
    }
}

internal fun EntryProviderScope<NavKey>.registerMonumentEntries(
    navigator: Navigator,
) {
    entry<MonumentList>(metadata = ListDetailSceneStrategy.listPane()) {
        val viewModel = koinViewModel<MonumentViewModel>()
        val adViewModel = koinViewModel<NativeAdPlacementViewModel>(
            key = AdPlacement.MONUMENT_LIST.name
        ) { parametersOf(AdPlacement.MONUMENT_LIST) }
        val state = viewModel.state.collectAsStateWithLifecycle()
        val paging = viewModel.paging.collectAsLazyPagingItems()
        val adState = adViewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.Navigate) navigator.navigate(event.destination)
        }
        MonumentScreen(
            state = state,
            onAction = viewModel::onAction,
            pagedList = paging,
            onNavigate = navigator::navigate,
            adState = adState,
            onAdAction = adViewModel::onAction
        )
    }
    entry<MonumentDetails>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
        val viewModel: MonumentDetailsViewModel =
            koinViewModel(key = key.slug) { parametersOf(key.slug) }
        val state = viewModel.state.collectAsStateWithLifecycle()
        val adViewModel = koinViewModel<NativeAdPlacementViewModel>(
            key = AdPlacement.MONUMENT_DETAILS.name
        ) { parametersOf(AdPlacement.MONUMENT_DETAILS) }
        val adState = adViewModel.state.collectAsStateWithLifecycle()
        MonumentDetailsScreen(
            state = state,
            onNavigateUp = { navigator.goBack() },
            adState = adState,
            onAdAction = adViewModel::onAction,
        )
    }
}

internal fun EntryProviderScope<NavKey>.registerRaidEntries(
    navigator: Navigator,
) {
    entry<RaidScheduler>(metadata = ListDetailSceneStrategy.listPane()) {
        val viewModel = koinViewModel<RaidSchedulerViewModel>()
        val state = viewModel.state.collectAsStateWithLifecycle()
        ObserveAsEvents(viewModel.uiEvent) { event ->
            if (event is UiEvent.Navigate) navigator.navigate(event.destination)
        }
        RaidSchedulerScreen(
            state = state,
            onAction = viewModel::onAction,
            onNavigate = navigator::navigate
        )
    }
    entry<RaidForm>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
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
            onNavigate = navigator::navigate,
            onNavigateUp = { navigator.goBack() }
        )
    }
    entry<RaidDetail>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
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
            onNavigate = navigator::navigate,
            onNavigateUp = { navigator.goBack() }
        )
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
            onNavigate = navigator::navigate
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
            onNavigateUp = { navigator.goBack() }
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
            title = stringResource(SharedRes.strings.terms_conditions.resourceId),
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
): (NavKey) -> androidx.navigation3.runtime.NavEntry<NavKey> {
    return entryProvider {
        registerAuthEntries(navigator)
        registerServerEntries(navigator)
        registerItemEntries(navigator)
        registerMonumentEntries(navigator)
        registerRaidEntries(navigator)
        registerSettingsEntries(navigator)
        registerLegalEntries(navigator)
        registerSubscriptionEntry(navigator)
    }
}
