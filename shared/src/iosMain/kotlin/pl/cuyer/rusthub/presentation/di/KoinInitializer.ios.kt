package pl.cuyer.rusthub.presentation.di

import pl.cuyer.rusthub.util.ElectricityPlanSyncScheduler
import pl.cuyer.rusthub.util.IosElectricityPlanSyncScheduler
import pl.cuyer.rusthub.data.sync.background.ElectricityPlanSyncWork
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorViewModel
import pl.cuyer.rusthub.presentation.features.electricity.plans.ElectricityPlansViewModel
import pl.cuyer.rusthub.util.getCurrentAppLanguage
import pl.cuyer.rusthub.presentation.features.console.ConsoleServerViewModel
import pl.cuyer.rusthub.presentation.features.console.ConsoleServerDetailsViewModel
import dev.icerock.moko.permissions.PermissionsController
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import pl.cuyer.rusthub.data.billing.RevenueCatBillingRepository
import pl.cuyer.rusthub.data.billing.RevenueCatEntitlementSync
import pl.cuyer.rusthub.data.billing.RevenueCatIdentitySync
import pl.cuyer.rusthub.data.billing.RevenueCatInitializer
import pl.cuyer.rusthub.data.billing.SubscriptionTransferCoordinator
import pl.cuyer.rusthub.data.local.DatabaseDriverFactory
import pl.cuyer.rusthub.data.local.monument.MonumentSyncDataSourceImpl
import pl.cuyer.rusthub.data.local.purchase.PurchaseSyncDataSourceImpl
import pl.cuyer.rusthub.data.local.secure.IosSecureTokenStorage
import pl.cuyer.rusthub.data.local.secure.SecureTokenStorage
import pl.cuyer.rusthub.data.network.HttpClientFactory
import pl.cuyer.rusthub.data.sync.background.FavouriteSyncWork
import pl.cuyer.rusthub.data.sync.background.MessagingRegistrationWork
import pl.cuyer.rusthub.data.sync.background.MonumentsSyncWork
import pl.cuyer.rusthub.data.sync.background.RaidReminderWork
import pl.cuyer.rusthub.data.sync.background.SubscriptionSyncWork
import pl.cuyer.rusthub.data.sync.background.UserSyncWork
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.AuthProvider
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource
import pl.cuyer.rusthub.domain.repository.purchase.BillingRepository
import pl.cuyer.rusthub.domain.repository.purchase.PurchaseSyncDataSource
import pl.cuyer.rusthub.presentation.features.ads.AdPlacementViewModel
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
import pl.cuyer.rusthub.presentation.features.startup.StartupViewModel
import pl.cuyer.rusthub.presentation.features.subscription.SubscriptionViewModel
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import pl.cuyer.rusthub.presentation.navigation.AppDestination
import pl.cuyer.rusthub.util.AdSuppressionStorage
import pl.cuyer.rusthub.util.NoOpWidgetPinRequester
import pl.cuyer.rusthub.util.WidgetPinRequester
import pl.cuyer.rusthub.util.AdsConsentManager
import pl.cuyer.rusthub.util.AdsSessionCoordinator
import pl.cuyer.rusthub.util.RaidReminderScheduler
import pl.cuyer.rusthub.util.AlarmScheduler
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.AppCheckTokenProvider
import pl.cuyer.rusthub.util.IntegrityRemediator
import pl.cuyer.rusthub.util.AppleAuthClient
import pl.cuyer.rusthub.util.ClipboardHandler
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.EmailSender
import pl.cuyer.rusthub.domain.repository.auth.NoRestoreCredentialStore
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialStore
import pl.cuyer.rusthub.util.GoogleAuthClient
import pl.cuyer.rusthub.util.InterstitialAdManager
import pl.cuyer.rusthub.util.IosPermissionsController
import pl.cuyer.rusthub.util.MessagingTokenScheduler
import pl.cuyer.rusthub.util.MonumentsScheduler
import pl.cuyer.rusthub.util.PurchaseSyncScheduler
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RewardedAdManager
import pl.cuyer.rusthub.util.ShareHandler
import pl.cuyer.rusthub.util.StoreNavigator
import pl.cuyer.rusthub.util.StoreReviewRequester
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.SubscriptionSyncScheduler
import pl.cuyer.rusthub.util.SyncScheduler
import pl.cuyer.rusthub.util.SystemDarkThemeObserver
import pl.cuyer.rusthub.util.TokenRefresher
import pl.cuyer.rusthub.util.TopicSubscriber
import pl.cuyer.rusthub.util.UrlOpener
import pl.cuyer.rusthub.util.UserSyncScheduler
import pl.cuyer.rusthub.util.VkAuthClient
import pl.cuyer.rusthub.work.IosBackgroundWorkKind
import pl.cuyer.rusthub.work.IosBackgroundWorkProvider
import pl.cuyer.rusthub.work.IosBackgroundWorkRunner
import pl.cuyer.rusthub.work.IosBackgroundWorkStore
import pl.cuyer.rusthub.work.IosSystemTaskScheduler

@Suppress("UNUSED_PARAMETER")
actual fun platformModule(passphrase: String): Module = module {
    single<RustHubDatabase> { DatabaseDriverFactory().create() }
    single<RestoreCredentialStore> { NoRestoreCredentialStore }
    single<SecureTokenStorage> { IosSecureTokenStorage(json = get()) }
    single { AppCheckTokenProvider() }
    single { IntegrityRemediator() }
    single { HttpClientFactory(get(), get(), get(), get()).create() }
    single { TokenRefresher() }
    single { ClipboardHandler() }
    single { ShareHandler() }
    // iOS's WorkManager. Every scheduler below queues into it; the work is the
    // same shared code the Android workers host.
    single {
        IosBackgroundWorkRunner(
            store = IosBackgroundWorkStore(),
            // Resolved when a run starts, never at launch, when the runner is built.
            provider = IosBackgroundWorkProvider { kind ->
                when (kind) {
                    IosBackgroundWorkKind.FAVOURITE_SYNC ->
                        FavouriteSyncWork(get(), get(), get(), get())
                    IosBackgroundWorkKind.SUBSCRIPTION_SYNC ->
                        SubscriptionSyncWork(get(), get(), get(), get())
                    IosBackgroundWorkKind.RAID_REMINDERS -> get<RaidReminderWork>()
                    IosBackgroundWorkKind.USER_SYNC -> UserSyncWork(get(), get())
                    IosBackgroundWorkKind.MESSAGING_REGISTRATION ->
                        MessagingRegistrationWork(get(), get())
                    IosBackgroundWorkKind.MONUMENTS_SYNC ->
                        MonumentsSyncWork(get(), get(), get(), get())
                    IosBackgroundWorkKind.ELECTRICITY_PLAN_SYNC -> get<ElectricityPlanSyncWork>()
                }
            },
            connectivityObserver = get(),
            systemTasks = IosSystemTaskScheduler(),
        )
    }
    single { SyncScheduler(get()) }
    single { SubscriptionSyncScheduler(get()) }
    single { MessagingTokenScheduler(get()) }
    single { MonumentsScheduler(get()) }
    single { PurchaseSyncScheduler() }
    single { UserSyncScheduler(get()) }
    single<ElectricityPlanSyncScheduler> { IosElectricityPlanSyncScheduler(get()) }
    single { RaidReminderScheduler(get()) }
    single { AlarmScheduler() }
    // Plain constructions: no side effects at resolution time. Anything
    // that resolves BillingRepository incidentally (StartupViewModel,
    // MainActivity.onResume) must not bring RevenueCat up — only a real
    // billing call or an entitlement collector does, via the initializer.
    single<BillingRepository> { RevenueCatBillingRepository(get()) }
    single { RevenueCatEntitlementSync(get()) }
    single { RevenueCatIdentitySync(get()) }
    single { RevenueCatInitializer(get(), get()) }
    single { SubscriptionTransferCoordinator(get(), get(), get(), get()) }
    single { MonumentSyncDataSourceImpl(get()) } bind MonumentSyncDataSource::class
    single { PurchaseSyncDataSourceImpl(get()) } bind PurchaseSyncDataSource::class
    single { StoreNavigator() }
    single { StoreReviewRequester() }
    single<UrlOpener> { UrlOpener() }
    single<EmailSender> { EmailSender() }
    single { SystemDarkThemeObserver() }
    single { ConnectivityObserver() }
    single { GoogleAuthClient() }
    single { AppleAuthClient() }
    single { VkAuthClient() }
    single { RemoteConfig() }
    single { AppAnalytics() }
    single { TopicSubscriber() }
    single { AdsSessionCoordinator() }
    single { AdSuppressionStorage() }
    single { RewardedAdManager(get()) }
    single { InterstitialAdManager(get()) }
    single { pl.cuyer.rusthub.util.FarmingInterstitialPacingStorage() }
    single { pl.cuyer.rusthub.util.ElectricityInterstitialPacingStorage() }
    single {
        pl.cuyer.rusthub.util.FarmingInterstitialController(get(), get(), get(), get(), get())
    }
    single {
        pl.cuyer.rusthub.util.ElectricityInterstitialController(get(), get(), get(), get(), get())
    }
    // Settings, ServerDetails and RaidForm all take a PermissionsController.
    // It was never registered here, so all three crashed at resolution the
    // moment they were opened — under SwiftUI as much as under Compose.
    single<PermissionsController> { IosPermissionsController() }
    // No widget target on iOS; every offer that depends on this stays hidden.
    single<WidgetPinRequester> { NoOpWidgetPinRequester }
    single { StringProvider() }
    single { AdsConsentManager() }
    factory { (placement: AdPlacement) ->
        AdPlacementViewModel(
            placement = placement,
            getUserUseCase = get(),
            remoteConfig = get(),
            adsSessionCoordinator = get(),
            adsEntitlementCoordinator = get(),
            removeAdsAdChain = get(),
            snackbarController = get(),
            stringProvider = get(),
        )
    }
    factory {
        StartupViewModel(
            snackbarController = get(),
            getUserUseCase = get(),
            checkEmailConfirmedUseCase = get(),
            setEmailConfirmedUseCase = get(),
            setSubscribedUseCase = get(),
            stringProvider = get(),
            getUserPreferencesUseCase = get(),
            monumentsScheduler = get(),
            monumentDataSource = get(),
            monumentSyncDataSource = get(),
            purchaseSyncDataSource = get(),
            purchaseSyncScheduler = get(),
            subscriptionTransferCoordinator = get(),
            adsEntitlementCoordinator = get(),
            ensureMessagingRegistrationUseCase = get(),
            syncForceWipeTopicsUseCase = get(),
            refreshAppLimitsUseCase = get(),
            requestElectricityPlanSync = get(),
        )
    }
    factory {
        pl.cuyer.rusthub.presentation.features.farming.FarmingViewModel(
            observeClonesUseCase = get(),
            upsertCloneUseCase = get(),
            deleteCloneUseCase = get(),
            clearClonesUseCase = get(),
            solveBreedingPlanUseCase = get(),
            analytics = get(),
            snackbarController = get(),
            stringProvider = get(),
        )
    }
    factory {
        ElectricityPlansViewModel(
            observePlans = get(),
            observeCatalog = get(),
            refreshCatalog = get(),
            createPlan = get(),
            savePlan = get(),
            analytics = get(),
            snackbarController = get(),
            stringProvider = get(),
            currentLanguage = { getCurrentAppLanguage() },
            requestSync = get(),
            observeSync = get(),
        )
    }
    factory { (planId: String) ->
        ElectricityEditorViewModel(
            planId = planId,
            getPlan = get(),
            autosaver = get(),
            renamePlan = get(),
            duplicatePlan = get(),
            deletePlan = get(),
            observeCatalog = get(),
            getRules = get(),
            readPlan = get(),
            startSimulation = get(),
            observeToursSeen = get(),
            setTourSeen = get(),
            analytics = get(),
            snackbarController = get(),
            stringProvider = get(),
        )
    }
    factory {
        ItemViewModel(
            getPagedItemsUseCase = get(),
            snackbarController = get(),
            stringProvider = get(),
            saveSearchQueryUseCase = get(),
            getSearchQueriesUseCase = get(),
            deleteSearchQueriesUseCase = get(),
            connectivityObserver = get(),
            analytics = get(),
        )
    }
    factory {
        MonumentViewModel(
            getPagedMonumentsUseCase = get(),
            monumentSyncDataSource = get(),
            monumentsScheduler = get(),
            foregroundRefreshCoordinator = get(),
            snackbarController = get(),
            stringProvider = get(),
            saveSearchQueryUseCase = get(),
            getSearchQueriesUseCase = get(),
            deleteSearchQueriesUseCase = get(),
            analytics = get(),
        )
    }
    factory { (id: Long, name: String?, image: String?) ->
        ItemDetailsViewModel(
            getItemDetailsUseCase = get(),
            stringProvider = get(),
            id = id,
            name = name,
            image = image,
            reviewPromptCoordinator = get(),
            analytics = get(),
        )
    }
    factory { (slug: String) ->
        MonumentDetailsViewModel(
            getMonumentDetailsUseCase = get(),
            stringProvider = get(),
            slug = slug,
            monumentSyncDataSource = get(),
            foregroundRefreshCoordinator = get(),
            reviewPromptCoordinator = get(),
            analytics = get(),
        )
    }
    factory {
        ConfirmEmailViewModel(
            checkEmailConfirmedUseCase = get(),
            getUserUseCase = get(),
            resendConfirmationUseCase = get(),
            snackbarController = get(),
            setEmailConfirmedUseCase = get(),
            stringProvider = get(),
        )
    }
    factory {
        OnboardingViewModel(
            authAnonymouslyUseCase = get(),
            checkUserExistsUseCase = get(),
            loginWithGoogleUseCase = get(),
            loginWithAppleUseCase = get(),
            loginWithVkUseCase = get(),
            googleAuthClient = get(),
            appleAuthClient = get(),
            vkAuthClient = get(),
            snackbarController = get(),
            emailValidator = get(),
            stringProvider = get(),
            remoteConfig = get(),
            connectivityObserver = get(),
            analytics = get(),
            integrityRemediator = get(),
        )
    }
    factory { (email: String, exists: Boolean, provider: AuthProvider?) ->
        CredentialsViewModel(
            email = email,
            userExists = exists,
            provider = provider,
            loginUserUseCase = get(),
            registerUserUseCase = get(),
            checkEmailConfirmedUseCase = get(),
            setEmailConfirmedUseCase = get(),
            setSubscribedUseCase = get(),
            getUserUseCase = get(),
            snackbarController = get(),
            passwordValidator = get(),
            usernameValidator = get(),
            loginWithGoogleUseCase = get(),
            loginWithAppleUseCase = get(),
            loginWithVkUseCase = get(),
            googleAuthClient = get(),
            appleAuthClient = get(),
            vkAuthClient = get(),
            remoteConfig = get(),
            stringProvider = get(),
            connectivityObserver = get(),
            analytics = get(),
            integrityRemediator = get(),
        )
    }
    factory {
        SettingsViewModel(
            logoutUserUseCase = get(),
            getUserUseCase = get(),
            getUserPreferencesUseCase = get(),
            setThemeConfigUseCase = get(),
            setDynamicColorPreferenceUseCase = get(),
            setUseSystemColorsPreferenceUseCase = get(),
            setForceWipeRemindersUseCase = get(),
            forceWipeReminderCoordinator = get(),
            permissionsController = get(),
            googleAuthClient = get(),
            vkAuthClient = get(),
            snackbarController = get(),
            stringProvider = get(),
            systemDarkThemeObserver = get(),
            monumentsScheduler = get(),
            monumentSyncDataSource = get(),
            userEventController = get(),
            getActiveSubscriptionUseCase = get(),
            remoteConfig = get(),
            connectivityObserver = get(),
            adsSessionCoordinator = get(),
            adsEntitlementCoordinator = get(),
            removeAdsAdChain = get(),
        )
    }
    factory {
        DeleteAccountViewModel(
            deleteAccountUseCase = get(),
            snackbarController = get(),
            passwordValidator = get(),
            getUserUseCase = get(),
            getActiveSubscriptionUseCase = get(),
            stringProvider = get(),
            userEventController = get()
        )
    }
    factory {
        ChangePasswordViewModel(
            changePasswordUseCase = get(),
            snackbarController = get(),
            passwordValidator = get(),
            stringProvider = get(),
        )
    }
    factory { (email: String) ->
        ResetPasswordViewModel(
            email = email,
            requestPasswordResetUseCase = get(),
            snackbarController = get(),
            emailValidator = get(),
            stringProvider = get()
        )
    }
    factory {
        UpgradeViewModel(
            upgradeAccountUseCase = get(),
            upgradeWithGoogleUseCase = get(),
            upgradeWithAppleUseCase = get(),
            upgradeWithVkUseCase = get(),
            signInToExistingAccountUseCase = get(),
            checkUserExistsUseCase = get(),
            googleAuthClient = get(),
            appleAuthClient = get(),
            vkAuthClient = get(),
            snackbarController = get(),
            usernameValidator = get(),
            passwordValidator = get(),
            emailValidator = get(),
            stringProvider = get(),
            remoteConfig = get(),
            connectivityObserver = get(),
            analytics = get(),
        )
    }
    factory { (plan: SubscriptionPlan?, source: AppDestination?) ->
        SubscriptionViewModel(
            billingRepository = get(),
            confirmPurchaseUseCase = get(),
            reconcilePurchasesUseCase = get(),
            refreshUserUseCase = get(),
            getUserUseCase = get(),
            getActiveSubscriptionUseCase = get(),
            getProStatusUseCase = get(),
            getUserPreferencesUseCase = get(),
            snackbarController = get(),
            stringProvider = get(),
            connectivityObserver = get(),
            analytics = get(),
            adsEntitlementCoordinator = get(),
            reviewPromptCoordinator = get(),
            removeAdsAdChain = get(),
            initialPlan = plan,
            source = source,
        )
    }
    // --- Block 03: Server -------------------------------------------------
    factory {
        ServerViewModel(
            clipboardHandler = get(),
            snackbarController = get(),
            getPagedServersUseCase = get(),
            serverQuerySyncCoordinator = get(),
            getFiltersUseCase = get(),
            getFiltersOptions = get(),
            saveFiltersUseCase = get(),
            clearFiltersUseCase = get(),
            saveSearchQueryUseCase = get(),
            getSearchQueriesUseCase = get(),
            deleteSearchQueriesUseCase = get(),
            ensureDefaultFiltersUseCase = get(),
            stringProvider = get(),
            getUserUseCase = get(),
            followServerCoordinator = get(),
            forceWipeReminderCoordinator = get(),
            connectivityObserver = get(),
            analytics = get(),
        )
    }
    factory { (hashId: String, name: String) ->
        ConsoleServerDetailsViewModel(
            hashId = hashId,
            serverName = name,
            getConsoleServerDetailsUseCase = get(),
            getMonumentDetailsUseCase = get(),
            recordConsoleJoinIntentUseCase = get(),
            consoleFollowCoordinator = get(),
            clipboardHandler = get(),
            shareHandler = get(),
            snackbarController = get(),
            stringProvider = get(),
            connectivityObserver = get(),
        )
    }
    factory {
        ConsoleServerViewModel(
            getPagedConsoleServers = get(),
            getConsoleTabs = get(),
            snackbarController = get(),
            stringProvider = get(),
            analytics = get(),
            consoleFollowCoordinator = get(),
            consoleQuerySyncCoordinator = get(),
            connectivityObserver = get(),
            getConsoleSearchQueries = get(),
            saveConsoleSearchQuery = get(),
            deleteConsoleSearchQueries = get(),
        )
    }
    factory { (id: Long, name: String) ->
        ServerDetailsViewModel(
            clipboardHandler = get(),
            snackbarController = get(),
            shareHandler = get(),
            reviewPromptCoordinator = get(),
            getServerDetailsUseCase = get(),
            followServerCoordinator = get(),
            forceWipeReminderCoordinator = get(),
            getUserUseCase = get(),
            stringProvider = get(),
            serverName = name,
            serverId = id,
            connectivityObserver = get(),
            analytics = get(),
        )
    }
    // --- Block 06: Raid ---------------------------------------------------
    factory {
        RaidSchedulerViewModel(
            getRaidsUseCase = get(),
            observeRaidsUseCase = get(),
            deleteRaidUseCase = get(),
            snackbarController = get(),
            stringProvider = get(),
            createRaidUseCase = get(),
            searchSteamUserUseCase = get(),
            alarmScheduler = get(),
            connectivityObserver = get(),
            getProStatusUseCase = get(),
            getUserUseCase = get(),
            refreshUserUseCase = get(),
            analytics = get(),
            getUserPreferencesUseCase = get(),
        )
    }
    factory { (raid: Raid?) ->
        RaidFormViewModel(
            raid = raid,
            createRaidUseCase = get(),
            updateRaidUseCase = get(),
            searchSteamUserUseCase = get(),
            searchRaidServersUseCase = get(),
            getServerPlayersUseCase = get(),
            alarmScheduler = get(),
            permissionsController = get(),
            snackbarController = get(),
            stringProvider = get(),
            getProStatusUseCase = get(),
            observeRaidsUseCase = get(),
            getUserUseCase = get(),
            refreshUserUseCase = get(),
            reviewPromptCoordinator = get(),
            analytics = get(),
            getUserPreferencesUseCase = get(),
        )
    }
    factory { (raid: Raid) ->
        RaidDetailViewModel(
            raid = raid,
            searchSteamUserUseCase = get(),
            observeSteamUsersUseCase = get(),
            observeSteamPresenceUseCase = get(),
            fetchSteamPresenceUseCase = get(),
            deleteRaidUseCase = get(),
            observeRaidsUseCase = get(),
            alarmScheduler = get(),
            connectivityObserver = get(),
            snackbarController = get(),
            stringProvider = get(),
        )
    }
}
