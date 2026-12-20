package pl.cuyer.rusthub.presentation.di

import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityPlanSyncUseCase
import pl.cuyer.rusthub.util.ElectricityPlanSyncScheduler
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.domain.model.analytics.AnalyticsEvent
import pl.cuyer.rusthub.data.local.electricity.ElectricityPlanSyncStoreImpl
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanSyncStore
import pl.cuyer.rusthub.domain.repository.electricity.ElectricityPlanSyncRepository
import pl.cuyer.rusthub.data.network.electricity.ElectricityPlanSyncClientImpl
import pl.cuyer.rusthub.data.sync.background.ElectricityPlanSyncWork
import pl.cuyer.rusthub.domain.usecase.electricity.RequestElectricityPlanSyncUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import pl.cuyer.rusthub.data.network.console.ConsoleServerClientImpl
import pl.cuyer.rusthub.domain.repository.console.ConsoleQuerySyncCoordinator
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerCacheDataSource
import pl.cuyer.rusthub.domain.repository.console.ConsoleServerRepository
import pl.cuyer.rusthub.domain.usecase.GetConsoleServerDetailsUseCase
import pl.cuyer.rusthub.domain.usecase.GetConsoleTabsUseCase
import pl.cuyer.rusthub.domain.usecase.GetPagedConsoleServersUseCase
import io.github.aakira.napier.DebugAntilog
import io.github.aakira.napier.Napier
import kotlinx.serialization.json.Json
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.bind
import org.koin.dsl.module
import pl.cuyer.rusthub.common.user.UserEventController
import pl.cuyer.rusthub.data.farming.CrossbreedSolver
import pl.cuyer.rusthub.data.local.auth.AuthDataSourceImpl
import pl.cuyer.rusthub.data.local.cache.ConsoleServerCacheDataSourceImpl
import pl.cuyer.rusthub.data.local.cache.ServerQueryCacheDataSourceImpl
import pl.cuyer.rusthub.data.local.electricity.ElectricityCatalogDataSourceImpl
import pl.cuyer.rusthub.data.local.electricity.ElectricityStorageCatalogDataSourceImpl
import pl.cuyer.rusthub.data.local.electricity.ElectricityPlanDataSourceImpl
import pl.cuyer.rusthub.data.local.farming.CloneDataSourceImpl
import pl.cuyer.rusthub.data.local.favourite.FavouriteSyncDataSourceImpl
import pl.cuyer.rusthub.data.local.filter.FiltersDataSourceImpl
import pl.cuyer.rusthub.data.local.filtersOptions.FiltersOptionsDataSourceImpl
import pl.cuyer.rusthub.data.local.item.ItemDataSourceImpl
import pl.cuyer.rusthub.data.local.item.ItemDetailsCacheDataSourceImpl
import pl.cuyer.rusthub.data.item.CachedItemRepository
import pl.cuyer.rusthub.data.local.monument.MonumentDataSourceImpl
import pl.cuyer.rusthub.data.local.monument.MonumentSyncDataSourceImpl
import pl.cuyer.rusthub.data.local.presence.SteamPresenceDataSourceImpl
import pl.cuyer.rusthub.data.local.purchase.PurchaseSyncDataSourceImpl
import pl.cuyer.rusthub.data.local.raid.RaidDataSourceImpl
import pl.cuyer.rusthub.data.local.search.ConsoleSearchQueryDataSourceImpl
import pl.cuyer.rusthub.data.local.search.ItemSearchQueryDataSourceImpl
import pl.cuyer.rusthub.data.local.search.MonumentSearchQueryDataSourceImpl
import pl.cuyer.rusthub.data.local.search.SearchQueryDataSourceImpl
import pl.cuyer.rusthub.data.local.server.ServerDataSourceImpl
import pl.cuyer.rusthub.data.local.steam.SteamUserDataSourceImpl
import pl.cuyer.rusthub.data.local.subscription.SubscriptionSyncDataSourceImpl
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialsRepository
import pl.cuyer.rusthub.data.network.auth.RestoreCredentialsRepositoryImpl
import pl.cuyer.rusthub.domain.usecase.RestoreCredentialsUseCase
import pl.cuyer.rusthub.data.network.auth.AuthRepositoryImpl
import pl.cuyer.rusthub.data.network.config.AppLimitsClientImpl
import pl.cuyer.rusthub.data.network.electricity.ElectricityCatalogClientImpl
import pl.cuyer.rusthub.data.network.favourite.FavouriteClientImpl
import pl.cuyer.rusthub.data.network.filtersOptions.FiltersOptionsClientImpl
import pl.cuyer.rusthub.data.network.item.ItemsClientImpl
import pl.cuyer.rusthub.data.network.monument.MonumentsClientImpl
import pl.cuyer.rusthub.data.network.notification.MessagingRegistrationClientImpl
import pl.cuyer.rusthub.data.network.purchase.PurchaseRepositoryImpl
import pl.cuyer.rusthub.data.network.raid.RaidClientImpl
import pl.cuyer.rusthub.data.network.server.ServerClientImpl
import pl.cuyer.rusthub.data.network.steam.SteamPresenceRepositoryImpl
import pl.cuyer.rusthub.data.network.steam.SteamRepositoryImpl
import pl.cuyer.rusthub.data.network.subscription.SubscriptionClientImpl
import pl.cuyer.rusthub.data.network.user.UserRepositoryImpl
import pl.cuyer.rusthub.data.sync.console.ConsoleQuerySyncCoordinatorImpl
import pl.cuyer.rusthub.data.sync.server.ServerQuerySyncCoordinatorImpl
import pl.cuyer.rusthub.domain.model.farming.GeneticsRules
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.auth.AuthRepository
import pl.cuyer.rusthub.domain.repository.config.AppLimitsRepository
import pl.cuyer.rusthub.domain.repository.electricity.ElectricityCatalogRepository
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityCatalogDataSource
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityStorageCatalogDataSource
import pl.cuyer.rusthub.domain.repository.electricity.local.ElectricityPlanDataSource
import pl.cuyer.rusthub.domain.repository.farming.local.CloneDataSource
import pl.cuyer.rusthub.domain.repository.favourite.FavouriteSyncDataSource
import pl.cuyer.rusthub.domain.repository.favourite.network.FavouriteRepository
import pl.cuyer.rusthub.domain.repository.filters.FiltersDataSource
import pl.cuyer.rusthub.domain.repository.filtersOptions.FiltersOptionsDataSource
import pl.cuyer.rusthub.domain.repository.filtersOptions.FiltersOptionsRepository
import pl.cuyer.rusthub.domain.repository.item.ItemRepository
import pl.cuyer.rusthub.domain.repository.item.local.ItemDataSource
import pl.cuyer.rusthub.domain.repository.item.local.ItemDetailsCacheDataSource
import pl.cuyer.rusthub.domain.repository.monument.MonumentRepository
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentDataSource
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource
import pl.cuyer.rusthub.domain.repository.notification.MessagingRegistrationRepository
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceDataSource
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceRepository
import pl.cuyer.rusthub.domain.repository.purchase.PurchaseRepository
import pl.cuyer.rusthub.domain.repository.purchase.PurchaseSyncDataSource
import pl.cuyer.rusthub.domain.repository.raid.RaidRepository
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.domain.repository.search.ConsoleSearchQueryDataSource
import pl.cuyer.rusthub.domain.repository.search.ItemSearchQueryDataSource
import pl.cuyer.rusthub.domain.repository.search.MonumentSearchQueryDataSource
import pl.cuyer.rusthub.domain.repository.search.SearchQueryDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerQueryCacheDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerQuerySyncCoordinator
import pl.cuyer.rusthub.domain.repository.server.ServerRepository
import pl.cuyer.rusthub.domain.repository.steam.SteamRepository
import pl.cuyer.rusthub.domain.repository.steam.SteamUserDataSource
import pl.cuyer.rusthub.domain.repository.subscription.SubscriptionSyncDataSource
import pl.cuyer.rusthub.domain.repository.subscription.network.SubscriptionRepository
import pl.cuyer.rusthub.domain.repository.user.UserRepository
import pl.cuyer.rusthub.domain.usecase.AuthAnonymouslyUseCase
import pl.cuyer.rusthub.domain.usecase.ChangePasswordUseCase
import pl.cuyer.rusthub.domain.usecase.CheckEmailConfirmedUseCase
import pl.cuyer.rusthub.domain.usecase.CheckUserExistsUseCase
import pl.cuyer.rusthub.domain.usecase.ClearFiltersUseCase
import pl.cuyer.rusthub.domain.usecase.ConfirmPurchaseUseCase
import pl.cuyer.rusthub.domain.usecase.CreateRaidUseCase
import pl.cuyer.rusthub.domain.usecase.DeleteAccountUseCase
import pl.cuyer.rusthub.domain.usecase.DeleteItemSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.DeleteConsoleSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.DeleteMonumentSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.DeleteRaidUseCase
import pl.cuyer.rusthub.domain.usecase.DeleteSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.EnsureDefaultFiltersUseCase
import pl.cuyer.rusthub.domain.usecase.EnsureMessagingRegistrationUseCase
import pl.cuyer.rusthub.domain.usecase.FetchSteamPresenceUseCase
import pl.cuyer.rusthub.domain.usecase.GetActiveSubscriptionUseCase
import pl.cuyer.rusthub.domain.usecase.GetFiltersOptionsUseCase
import pl.cuyer.rusthub.domain.usecase.GetFiltersUseCase
import pl.cuyer.rusthub.domain.usecase.GetItemDetailsUseCase
import pl.cuyer.rusthub.domain.usecase.GetItemSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.GetMonumentDetailsUseCase
import pl.cuyer.rusthub.domain.usecase.GetConsoleSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.GetMonumentSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.GetPagedItemsUseCase
import pl.cuyer.rusthub.domain.usecase.GetPagedMonumentsUseCase
import pl.cuyer.rusthub.domain.usecase.GetPagedServersUseCase
import pl.cuyer.rusthub.domain.usecase.GetProStatusUseCase
import pl.cuyer.rusthub.domain.usecase.GetRaidByIdUseCase
import pl.cuyer.rusthub.domain.usecase.ReconcileRaidRemindersUseCase
import pl.cuyer.rusthub.data.sync.background.RaidReminderWork
import pl.cuyer.rusthub.domain.usecase.GetDueRaidReminderUseCase
import pl.cuyer.rusthub.domain.usecase.GetRaidsUseCase
import pl.cuyer.rusthub.domain.usecase.GetSearchQueriesUseCase
import pl.cuyer.rusthub.domain.usecase.GetServerDetailsUseCase
import pl.cuyer.rusthub.domain.usecase.GetServerPlayersUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserPreferencesUseCase
import pl.cuyer.rusthub.domain.usecase.GetUserUseCase
import pl.cuyer.rusthub.domain.usecase.LoginUserUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithAppleUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithGoogleUseCase
import pl.cuyer.rusthub.domain.usecase.LoginWithVkUseCase
import pl.cuyer.rusthub.domain.usecase.LogoutUserUseCase
import pl.cuyer.rusthub.domain.usecase.ObserveRaidsUseCase
import pl.cuyer.rusthub.domain.usecase.ObserveSteamPresenceUseCase
import pl.cuyer.rusthub.domain.usecase.ObserveSteamUsersUseCase
import pl.cuyer.rusthub.domain.usecase.ReconcilePurchasesUseCase
import pl.cuyer.rusthub.domain.usecase.RefreshAppLimitsUseCase
import pl.cuyer.rusthub.domain.usecase.RefreshUserUseCase
import pl.cuyer.rusthub.domain.usecase.RecordConsoleJoinIntentUseCase
import pl.cuyer.rusthub.domain.usecase.RegisterUserUseCase
import pl.cuyer.rusthub.domain.usecase.RequestPasswordResetUseCase
import pl.cuyer.rusthub.domain.usecase.ResendConfirmationUseCase
import pl.cuyer.rusthub.domain.usecase.SaveFiltersUseCase
import pl.cuyer.rusthub.domain.usecase.SaveConsoleSearchQueryUseCase
import pl.cuyer.rusthub.domain.usecase.SaveItemSearchQueryUseCase
import pl.cuyer.rusthub.domain.usecase.SaveMonumentSearchQueryUseCase
import pl.cuyer.rusthub.domain.usecase.SaveSearchQueryUseCase
import pl.cuyer.rusthub.domain.usecase.SearchRaidServersUseCase
import pl.cuyer.rusthub.domain.usecase.SearchSteamUserUseCase
import pl.cuyer.rusthub.domain.usecase.SetDynamicColorPreferenceUseCase
import pl.cuyer.rusthub.domain.usecase.SetEmailConfirmedUseCase
import pl.cuyer.rusthub.domain.usecase.SetForceWipeRemindersUseCase
import pl.cuyer.rusthub.domain.usecase.SetWipeAlertPromptShownUseCase
import pl.cuyer.rusthub.domain.usecase.SetWidgetPinOfferedUseCase
import pl.cuyer.rusthub.domain.usecase.SetSubscribedUseCase
import pl.cuyer.rusthub.domain.usecase.SetThemeConfigUseCase
import pl.cuyer.rusthub.domain.usecase.SetUseSystemColorsPreferenceUseCase
import pl.cuyer.rusthub.domain.usecase.ShowSubscriptionMessagesUseCase
import pl.cuyer.rusthub.domain.usecase.SignInToExistingAccountUseCase
import pl.cuyer.rusthub.domain.usecase.SyncForceWipeTopicsUseCase
import pl.cuyer.rusthub.domain.usecase.ToggleConsoleFavouriteUseCase
import pl.cuyer.rusthub.domain.usecase.ToggleFavouriteUseCase
import pl.cuyer.rusthub.domain.usecase.ToggleSubscriptionUseCase
import pl.cuyer.rusthub.domain.usecase.UpdateRaidUseCase
import pl.cuyer.rusthub.domain.usecase.UpgradeAccountUseCase
import pl.cuyer.rusthub.domain.usecase.UpgradeWithAppleUseCase
import pl.cuyer.rusthub.domain.usecase.UpgradeWithGoogleUseCase
import pl.cuyer.rusthub.domain.usecase.UpgradeWithVkUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.CreateElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.DeleteElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.DuplicateElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.GetElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.GetElectricityRulesUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityStorageCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveBaseSegmentUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityToursSeenUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ObserveElectricityPlansUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.ReadElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.StartElectricitySimulationUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.RefreshElectricityCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.RefreshElectricityStorageCatalogUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.RenameElectricityPlanUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.SaveElectricityPlanUseCase
import pl.cuyer.rusthub.domain.model.electricity.sync.ElectricityPlanEditGuard
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.electricity_plan_conflict_name
import pl.cuyer.rusthub.domain.usecase.electricity.SetBaseSegmentUseCase
import pl.cuyer.rusthub.domain.usecase.electricity.SetElectricityTourSeenUseCase
import pl.cuyer.rusthub.domain.usecase.farming.ClearClonesUseCase
import pl.cuyer.rusthub.domain.usecase.farming.DeleteCloneUseCase
import pl.cuyer.rusthub.domain.usecase.farming.ObserveClonesUseCase
import pl.cuyer.rusthub.domain.usecase.farming.SolveBreedingPlanUseCase
import pl.cuyer.rusthub.domain.usecase.farming.UpsertCloneUseCase
import pl.cuyer.rusthub.presentation.features.console.ConsoleFollowCoordinator
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityPlanAutosaver
import pl.cuyer.rusthub.presentation.features.server.FollowServerCoordinator
import pl.cuyer.rusthub.presentation.features.server.ForceWipeReminderCoordinator
import pl.cuyer.rusthub.presentation.snackbar.SnackbarController
import pl.cuyer.rusthub.util.AdsEntitlementCoordinator
import pl.cuyer.rusthub.util.BuildType
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.DataStoreReviewPromptStorage
import pl.cuyer.rusthub.util.MessagingRegistrationManager
import pl.cuyer.rusthub.util.RemoveAdsAdChain
import pl.cuyer.rusthub.util.ReviewPromptCoordinator
import pl.cuyer.rusthub.util.ReviewPromptStorage
import pl.cuyer.rusthub.util.TokenRefresher
import pl.cuyer.rusthub.util.applyStoredAppLanguage
import pl.cuyer.rusthub.util.validator.EmailValidator
import pl.cuyer.rusthub.util.validator.PasswordValidator
import pl.cuyer.rusthub.util.validator.UsernameValidator
import pl.cuyer.rusthub.data.sync.monument.MonumentForegroundRefreshCoordinator

val appModule = module {
    single<SnackbarController> { SnackbarController }
    single<UserEventController> { UserEventController }
    single {
        AdsEntitlementCoordinator(
            adSuppressionStorage = get(),
        )
    }
    single<ReviewPromptStorage> { DataStoreReviewPromptStorage(get()) }
    single { ReviewPromptCoordinator(get(), get(), get()) }
    single {
        Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            // Unknown enum values fall back to the property default instead of
            // failing the whole response when the backend learns a new state.
            coerceInputValues = true
        }
    }
    singleOf(::TokenRefresher)
    // Format managers come from each platform module; the chain itself is
    // platform-agnostic.
    single { RemoveAdsAdChain(get(), get()) }
    singleOf(::ServerClientImpl) bind ServerRepository::class
    singleOf(::ConsoleServerClientImpl) bind ConsoleServerRepository::class
    singleOf(::AppLimitsClientImpl) bind AppLimitsRepository::class
    singleOf(::ItemsClientImpl)
    single<ItemRepository> {
        CachedItemRepository(get<ItemsClientImpl>(), get(), get<ConnectivityObserver>().isConnected)
    }
    singleOf(::MonumentsClientImpl) bind MonumentRepository::class
    single {
        MonumentForegroundRefreshCoordinator(
            get(), get(), get<ConnectivityObserver>().isConnected, get(),
        )
    }
    singleOf(::FavouriteClientImpl) bind FavouriteRepository::class
    singleOf(::SubscriptionClientImpl) bind SubscriptionRepository::class
    singleOf(::ServerQuerySyncCoordinatorImpl) bind ServerQuerySyncCoordinator::class
    singleOf(::ConsoleQuerySyncCoordinatorImpl) bind ConsoleQuerySyncCoordinator::class
    singleOf(::ServerDataSourceImpl) bind ServerDataSource::class
    singleOf(::ServerQueryCacheDataSourceImpl) bind ServerQueryCacheDataSource::class
    singleOf(::ConsoleServerCacheDataSourceImpl) bind ConsoleServerCacheDataSource::class
    singleOf(::ItemDataSourceImpl) bind ItemDataSource::class
    singleOf(::ItemDetailsCacheDataSourceImpl) bind ItemDetailsCacheDataSource::class
    singleOf(::MonumentDataSourceImpl) bind MonumentDataSource::class
    singleOf(::MonumentSyncDataSourceImpl) bind MonumentSyncDataSource::class
    singleOf(::FavouriteSyncDataSourceImpl) bind FavouriteSyncDataSource::class
    singleOf(::SubscriptionSyncDataSourceImpl) bind SubscriptionSyncDataSource::class
    singleOf(::PurchaseSyncDataSourceImpl) bind PurchaseSyncDataSource::class
    singleOf(::FiltersDataSourceImpl) bind FiltersDataSource::class
    singleOf(::SearchQueryDataSourceImpl) bind SearchQueryDataSource::class
    singleOf(::ItemSearchQueryDataSourceImpl) bind ItemSearchQueryDataSource::class
    singleOf(::MonumentSearchQueryDataSourceImpl) bind MonumentSearchQueryDataSource::class
    singleOf(::ConsoleSearchQueryDataSourceImpl) bind ConsoleSearchQueryDataSource::class
    singleOf(::MessagingRegistrationClientImpl) bind MessagingRegistrationRepository::class
    single { MessagingRegistrationManager(get(), get(), get()) }
    singleOf(::FiltersOptionsClientImpl) bind FiltersOptionsRepository::class
    singleOf(::FiltersOptionsDataSourceImpl) bind FiltersOptionsDataSource::class
    singleOf(::RestoreCredentialsRepositoryImpl) bind RestoreCredentialsRepository::class
    single { RestoreCredentialsUseCase(get(), get(), get<AuthDataSource>()) }
    singleOf(::AuthRepositoryImpl) bind AuthRepository::class
    singleOf(::AuthDataSourceImpl) bind AuthDataSource::class
    singleOf(::UserRepositoryImpl) bind UserRepository::class
    singleOf(::RaidDataSourceImpl) bind RaidDataSource::class
    singleOf(::RaidClientImpl) bind RaidRepository::class
    singleOf(::SteamUserDataSourceImpl) bind SteamUserDataSource::class
    singleOf(::SteamPresenceDataSourceImpl) bind SteamPresenceDataSource::class
    singleOf(::SteamRepositoryImpl) bind SteamRepository::class
    singleOf(::SteamPresenceRepositoryImpl) bind SteamPresenceRepository::class
    singleOf(::CloneDataSourceImpl) bind CloneDataSource::class
    single { GeneticsRules.Default }
    single { CrossbreedSolver(get()) }
    singleOf(::ElectricityCatalogClientImpl) bind ElectricityCatalogRepository::class
    singleOf(::ElectricityCatalogDataSourceImpl) bind ElectricityCatalogDataSource::class
    singleOf(::ElectricityStorageCatalogDataSourceImpl) bind
        ElectricityStorageCatalogDataSource::class
    single<ElectricityPlanDataSource> {
        // Lazy: the scheduler comes from the platform module and is needed only on a write.
        val scheduler = lazy { get<ElectricityPlanSyncScheduler>() }
        ElectricityPlanDataSourceImpl(get(), onLocalChange = { scheduler.value.schedule() })
    }
    single<ElectricityPlanSyncStore> {
        val strings = get<StringProvider>()
        val analytics = lazy { get<AppAnalytics>() }
        ElectricityPlanSyncStoreImpl(
            db = get(),
            guard = get(),
            conflictName = { name ->
                strings.get(SharedRes.strings.electricity_plan_conflict_name, name)
            },
            onConflict = { analytics.value.log(AnalyticsEvent.ElectricityPlanConflict) },
        )
    }
    single<ElectricityPlanSyncRepository> { ElectricityPlanSyncClientImpl(get()) }
    factory { ElectricityPlanSyncWork(get(), get(), get()) }
    single {
        val auth = lazy { get<AuthDataSource>() }
        RequestElectricityPlanSyncUseCase(
            store = get(),
            scheduler = get(),
            currentAccountId = { auth.value.getUserOnce()?.obfuscatedId },
        )
    }
    single { ObserveElectricityPlanSyncUseCase(get(), get<ConnectivityObserver>().isConnected) }
    // Thresholds stay at their defaults rather than being resolved from the graph.
    // The glyph classifier is platform-provided; only Android binds one today.
    single { EmailValidator(get()) }
    single { PasswordValidator(get()) }
    single { UsernameValidator(get()) }
    single { GetPagedServersUseCase(get(), get(), get()) }
    single { GetPagedConsoleServersUseCase(get(), get()) }
    single { GetConsoleTabsUseCase(get(), get()) }
    single { GetConsoleServerDetailsUseCase(get(), get()) }
    single { ToggleConsoleFavouriteUseCase(get()) }
    single { RecordConsoleJoinIntentUseCase(get()) }
    single { SearchRaidServersUseCase(get()) }
    single { GetPagedItemsUseCase(get(), get()) }
    single { GetPagedMonumentsUseCase(get(), get()) }
    single { ReconcileRaidRemindersUseCase(get(), get<AuthDataSource>(), get()) }
    single { GetRaidsUseCase(get(), get(), get()) }
    single { GetDueRaidReminderUseCase(get(), get<AuthDataSource>()) }
    single { RaidReminderWork(get<AuthDataSource>(), get(), get()) }
    single { ObserveRaidsUseCase(get()) }
    single { CreateRaidUseCase(get()) }
    single { UpdateRaidUseCase(get()) }
    single { DeleteRaidUseCase(get()) }
    single { SearchSteamUserUseCase(get(), get()) }
    single { GetServerPlayersUseCase(get()) }
    single { ObserveSteamUsersUseCase(get()) }
    single { ObserveSteamPresenceUseCase(get()) }
    single { FetchSteamPresenceUseCase(get(), get()) }
    single { ObserveClonesUseCase(get()) }
    single { UpsertCloneUseCase(get()) }
    single { DeleteCloneUseCase(get()) }
    single { ClearClonesUseCase(get()) }
    single { SolveBreedingPlanUseCase(get()) }
    single { ObserveElectricityCatalogUseCase(get()) }
    single { ObserveElectricityStorageCatalogUseCase(get()) }
    single { RefreshElectricityStorageCatalogUseCase(get(), get()) }
    single { RefreshElectricityCatalogUseCase(get(), get(), get()) }
    single { GetElectricityRulesUseCase(get()) }
    single { ObserveElectricityPlansUseCase(get()) }
    single { GetElectricityPlanUseCase(get()) }
    single { CreateElectricityPlanUseCase(get()) }
    single { ElectricityPlanEditGuard() }
    single {
        val strings = get<StringProvider>()
        SaveElectricityPlanUseCase(
            dataSource = get(),
            guard = get(),
            conflictName = { name ->
                strings.get(SharedRes.strings.electricity_plan_conflict_name, name)
            },
        )
    }
    single { RenameElectricityPlanUseCase(get()) }
    single { DuplicateElectricityPlanUseCase(get()) }
    single { DeleteElectricityPlanUseCase(get()) }
    single { ReadElectricityPlanUseCase() }
    single { StartElectricitySimulationUseCase() }
    single { ObserveBaseSegmentUseCase(get()) }
    single { SetBaseSegmentUseCase(get()) }
    single { ObserveElectricityToursSeenUseCase(get()) }
    single { SetElectricityTourSeenUseCase(get()) }
    // One for the app, in a scope of its own: a write outlives the editor that scheduled it.
    single {
        val scheduler = lazy { get<ElectricityPlanSyncScheduler>() }
        ElectricityPlanAutosaver(
            save = get(),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
            guard = get(),
            onReleased = { scheduler.value.syncNow() },
        )
    }
    single { GetFiltersUseCase(get()) }
    single { SaveFiltersUseCase(get()) }
    single { SaveSearchQueryUseCase(get()) }
    single { SaveItemSearchQueryUseCase(get()) }
    single { SaveMonumentSearchQueryUseCase(get()) }
    single { SaveConsoleSearchQueryUseCase(get()) }
    single { ClearFiltersUseCase(get()) }
    single { EnsureDefaultFiltersUseCase(get()) }
    single { GetFiltersOptionsUseCase(get(), get()) }
    single { GetSearchQueriesUseCase(get()) }
    single { GetItemSearchQueriesUseCase(get()) }
    single { GetMonumentSearchQueriesUseCase(get()) }
    single { GetConsoleSearchQueriesUseCase(get()) }
    single { DeleteSearchQueriesUseCase(get()) }
    single { DeleteItemSearchQueriesUseCase(get()) }
    single { DeleteMonumentSearchQueriesUseCase(get()) }
    single { DeleteConsoleSearchQueriesUseCase(get()) }
    single { GetRaidByIdUseCase(get()) }
    single { GetServerDetailsUseCase(get(), get()) }
    single { GetItemDetailsUseCase(get()) }
    single { GetMonumentDetailsUseCase(get()) }
    single { RegisterUserUseCase(get(), get(), get(), get()) }
    single { LoginUserUseCase(get(), get(), get(), get()) }
    single { LoginWithGoogleUseCase(get(), get(), get(), get()) }
    single { LoginWithAppleUseCase(get(), get(), get(), get()) }
    single { LoginWithVkUseCase(get(), get(), get(), get()) }
    single { SignInToExistingAccountUseCase(get(), get(), get()) }
    single { AuthAnonymouslyUseCase(get(), get(), get(), get()) }
    single { EnsureMessagingRegistrationUseCase(get()) }
    single { CheckUserExistsUseCase(get()) }
    single { CheckEmailConfirmedUseCase(get()) }
    single { ResendConfirmationUseCase(get()) }
    single { SetEmailConfirmedUseCase(get()) }
    single { SetSubscribedUseCase(get()) }
    single { GetUserUseCase(get()) }
    single { GetProStatusUseCase(get()) }
    single { GetUserPreferencesUseCase(get()) }
    single { SetThemeConfigUseCase(get()) }
    single { SetDynamicColorPreferenceUseCase(get()) }
    single { RefreshAppLimitsUseCase(get(), get()) }
    single { SetForceWipeRemindersUseCase(get(), get()) }
    single { SyncForceWipeTopicsUseCase(get(), get()) }
    single { SetWipeAlertPromptShownUseCase(get()) }
    single { SetWidgetPinOfferedUseCase(get()) }
    single { SetUseSystemColorsPreferenceUseCase(get()) }
    single {
        LogoutUserUseCase(
            repository = get(),
            dataSource = get(),
            syncPlansBeforeSignOut = { get<ElectricityPlanSyncWork>().run() },
        )
    }
    single {
        DeleteAccountUseCase(
            repository = get(),
            dataSource = get(),
            clearPlans = { get<ElectricityPlanSyncStore>().clearAll() },
        )
    }
    single { ChangePasswordUseCase(get()) }
    single { RequestPasswordResetUseCase(get()) }
    single { UpgradeAccountUseCase(get(), get(), get(), get()) }
    single { UpgradeWithGoogleUseCase(get(), get(), get(), get()) }
    single { UpgradeWithAppleUseCase(get(), get(), get(), get()) }
    single { UpgradeWithVkUseCase(get(), get(), get(), get()) }
    single { ToggleFavouriteUseCase(get(), get(), get(), get(), get()) }
    single { ToggleSubscriptionUseCase(get(), get(), get(), get(), get()) }
    // The follow policy, shared by the server list and the server detail screen.
    // `PermissionsController` comes from platformModule, which is loaded
    // alongside this one.
    single { ConsoleFollowCoordinator(get(), get(), get(), get(), get(), get(), get()) }
    single { FollowServerCoordinator(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    // The force-wipe reminder and its widget, shared by the countdown card,
    // the first-follow sheet and Settings. `WidgetPinRequester` is a platform
    // single: Android pins the Glance widget, iOS reports unsupported.
    single { ForceWipeReminderCoordinator(get(), get(), get(), get(), get(), get()) }
    singleOf(::PurchaseRepositoryImpl) bind PurchaseRepository::class
    single { ConfirmPurchaseUseCase(get(), get(), get()) }
    single { ReconcilePurchasesUseCase(get(), get(), get()) }
    single { ShowSubscriptionMessagesUseCase(get(), get()) }
    single { GetActiveSubscriptionUseCase(get(), get()) }
    single { RefreshUserUseCase(get(), get(), get()) }
}

expect fun platformModule(passphrase: String): Module
expect val userPreferencesModule: Module

fun initKoin(passphrase: String = "", appDeclaration: KoinAppDeclaration = {}): KoinApplication {
    if (BuildType.isDebug) {
        Napier.base(DebugAntilog())
    }
    // Before the graph, because StringProvider and every ViewModel that holds
    // one are built out of it. On iOS the selected locale is process state that
    // does not survive a launch, so this is what makes the choice stick; on
    // Android it is a no-op the framework has already done.
    applyStoredAppLanguage()
    return startKoin {
        appDeclaration()
        modules(appModule, userPreferencesModule, platformModule(passphrase))
    }
}

// RevenueCat is no longer configured here. `Purchases.configure` builds the
// whole SDK graph and opens the Play Billing connection synchronously, and
// `initKoin` gates `koinReady` — which the splash screen is held on — so it
// sat squarely on cold start and dragged ~3.2k RevenueCat/billing rules into
// the generated startup profile. Bring-up now happens on first real use; see
// pl.cuyer.rusthub.data.billing.RevenueCatInitializer.
