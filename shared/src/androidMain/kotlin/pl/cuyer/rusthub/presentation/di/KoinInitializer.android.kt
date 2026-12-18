package pl.cuyer.rusthub.presentation.di

import pl.cuyer.rusthub.util.ElectricityPlanSyncScheduler
import pl.cuyer.rusthub.util.AndroidElectricityPlanSyncScheduler
import pl.cuyer.rusthub.presentation.features.console.ConsoleServerViewModel
import pl.cuyer.rusthub.presentation.features.console.ConsoleServerDetailsViewModel
import android.os.StrictMode.allowThreadDiskReads
import android.os.StrictMode.setThreadPolicy
import androidx.credentials.CredentialManager
import com.google.firebase.analytics.FirebaseAnalytics
import dev.icerock.moko.permissions.PermissionsController
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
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
import pl.cuyer.rusthub.data.local.secure.AndroidSecureTokenStorage
import pl.cuyer.rusthub.data.local.secure.SecureTokenStorage
import pl.cuyer.rusthub.data.network.HttpClientFactory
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
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorViewModel
import pl.cuyer.rusthub.presentation.features.electricity.plans.ElectricityPlansViewModel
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
import pl.cuyer.rusthub.presentation.features.startup.StartupViewModel
import pl.cuyer.rusthub.presentation.features.subscription.SubscriptionViewModel
import pl.cuyer.rusthub.presentation.model.SubscriptionPlan
import pl.cuyer.rusthub.presentation.navigation.AppDestination
import pl.cuyer.rusthub.presentation.navigation.NavKey
import pl.cuyer.rusthub.util.ActivityProvider
import pl.cuyer.rusthub.util.AndroidWidgetPinRequester
import pl.cuyer.rusthub.util.WidgetPinRequester
import pl.cuyer.rusthub.util.AdSuppressionStorage
import pl.cuyer.rusthub.util.AdsConsentManager
import pl.cuyer.rusthub.util.AdsSdkInitializer
import pl.cuyer.rusthub.util.AdsSessionCoordinator
import pl.cuyer.rusthub.util.RaidReminderScheduler
import pl.cuyer.rusthub.util.AlarmScheduler
import pl.cuyer.rusthub.util.AppAnalytics
import pl.cuyer.rusthub.util.AppCheckTokenProvider
import pl.cuyer.rusthub.util.IntegrityRemediator
import pl.cuyer.rusthub.util.AppleAuthClient
import pl.cuyer.rusthub.util.BannerAdSlotManager
import pl.cuyer.rusthub.util.ClipboardHandler
import pl.cuyer.rusthub.util.ConnectivityObserver
import pl.cuyer.rusthub.util.EmailSender
import pl.cuyer.rusthub.util.ElectricityInterstitialController
import pl.cuyer.rusthub.util.ElectricityInterstitialPacingStorage
import pl.cuyer.rusthub.util.FarmingInterstitialController
import pl.cuyer.rusthub.util.FarmingInterstitialPacingStorage
import pl.cuyer.rusthub.data.local.auth.AndroidRestoreCredentialStore
import pl.cuyer.rusthub.domain.repository.auth.RestoreCredentialStore
import pl.cuyer.rusthub.util.GoogleAuthClient
import pl.cuyer.rusthub.util.InAppUpdateManager
import pl.cuyer.rusthub.util.InterstitialAdManager
import pl.cuyer.rusthub.util.MessagingTokenScheduler
import pl.cuyer.rusthub.util.MonumentsScheduler
import pl.cuyer.rusthub.util.PurchaseSyncScheduler
import pl.cuyer.rusthub.util.RemoteConfig
import pl.cuyer.rusthub.util.RewardedAdManager
import pl.cuyer.rusthub.util.ShareHandler
import pl.cuyer.rusthub.util.StoreNavigator
import pl.cuyer.rusthub.util.StoreReviewRequester
import pl.cuyer.rusthub.util.StringProvider
import pl.cuyer.rusthub.util.getCurrentAppLanguage
import pl.cuyer.rusthub.util.SubscriptionSyncScheduler
import pl.cuyer.rusthub.util.SyncScheduler
import pl.cuyer.rusthub.util.SystemDarkThemeObserver
import pl.cuyer.rusthub.util.TopicSubscriber
import pl.cuyer.rusthub.util.UrlOpener
import pl.cuyer.rusthub.util.UserSyncScheduler
import pl.cuyer.rusthub.util.VkAuthClient

@Suppress("UNUSED_PARAMETER")
/**
 * The electricity planner's view models, kept apart from [platformModule] so the dependency
 * graph test can load them without the rest of the platform graph.
 */
internal val electricityViewModelModule: Module = module {
    viewModel {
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
            // Null only in host tests, which never start the app.
            isDebug = AndroidEnvironmentConfigHolder.getConfigOrNull()?.isDebug == true,
            requestSync = get(),
            observeSync = get(),
        )
    }
    viewModel { (planId: String) ->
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
}

actual fun platformModule(passphrase: String): Module {
    // `passphrase` jest tu nadal akceptowany dla zachowania ABI z poziomu
    // Swift/iOS, ale Android nie używa go już od czasu wyłączenia SQLCipher
    // (Phase 2 — patrz docs/refactor-server-storage.md). Wrażliwe dane
    // (tokeny) trafiają do SecureTokenStorage zamiast do bazy.
    AndroidEnvironmentConfigHolder.requireConfig()

    return module {
        includes(electricityViewModelModule)
        single<RustHubDatabase>(createdAtStart = true) {
            DatabaseDriverFactory(androidContext()).create()
        }
        single<SecureTokenStorage> { AndroidSecureTokenStorage(androidContext(), get()) }
        single { AppCheckTokenProvider() }
        single { IntegrityRemediator(androidContext(), get<ActivityProvider>()) }
        single {
            val previous = allowThreadDiskReads()
            try {
                HttpClientFactory(get(), get(), get(), get()).create()
            } finally {
                setThreadPolicy(previous)
            }
        }
        single { ClipboardHandler(get()) }
        single { ShareHandler(get<ActivityProvider>()) }
        single { FirebaseAnalytics.getInstance(androidContext()) }
        single { AppAnalytics() }
        single { TopicSubscriber() }
        single<WidgetPinRequester> { AndroidWidgetPinRequester(androidContext()) }
        single { AdsConsentManager.getInstance(get()) }
        single { AdsSessionCoordinator() }
        single { AdsSdkInitializer(androidContext()) }
        single { AdSuppressionStorage(androidContext()) }
        single { RewardedAdManager(get(), get()) }
        single { InterstitialAdManager(get(), get()) }
        single { FarmingInterstitialPacingStorage(androidContext()) }
        single { ElectricityInterstitialPacingStorage(androidContext()) }
        single { FarmingInterstitialController(get(), get(), get(), get(), get()) }
        single { ElectricityInterstitialController(get(), get(), get(), get(), get()) }
        single { BannerAdSlotManager(get()) }
        viewModel { (placement: AdPlacement) ->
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
        single { SyncScheduler(get()) }
        single { SubscriptionSyncScheduler(get()) }
        single { MessagingTokenScheduler(get()) }
        single { MonumentsScheduler(get()) }
        single { PurchaseSyncScheduler(get()) }
        single { UserSyncScheduler(get()) }
        single<ElectricityPlanSyncScheduler> {
            AndroidElectricityPlanSyncScheduler(androidContext())
        }
        single { RaidReminderScheduler(get()) }
        single { AlarmScheduler(get()) }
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
        single { InAppUpdateManager(androidContext(), get(), get()) }
        single { StoreNavigator(get()) }
        single { StoreReviewRequester(androidContext(), get()) }
        single { UrlOpener(get()) }
        single { EmailSender(get()) }
        single { SystemDarkThemeObserver(androidContext()) }
        single { ConnectivityObserver(androidContext()) }
        single { CredentialManager.create(androidContext()) }
        single<RestoreCredentialStore> { AndroidRestoreCredentialStore(androidContext(), get(), get()) }
        single {
            GoogleAuthClient(
                get(),
                get(),
                AndroidEnvironmentConfigHolder.requireConfig().googleClientId,
            )
        }
        single { AppleAuthClient() }
        single { VkAuthClient() }
        single { RemoteConfig() }
        single { StringProvider(androidContext()) }
        single { PermissionsController(androidContext()) }
        viewModel {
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
        viewModel {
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
        viewModel { (email: String, exists: Boolean, provider: AuthProvider?) ->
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
        viewModel {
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
                connectivityObserver = get(),
                getUserUseCase = get(),
                followServerCoordinator = get(),
                forceWipeReminderCoordinator = get(),
                analytics = get(),
            )
        }
        viewModel { (hashId: String, name: String) ->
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
        viewModel {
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
        viewModel {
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
        viewModel {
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
        viewModel { (id: Long, name: String?, image: String?) ->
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
        viewModel { (slug: String) ->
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
        viewModel {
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
        viewModel {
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
        viewModel { (raid: Raid?) ->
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
        viewModel { (raid: Raid) ->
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
        viewModel {
            FarmingViewModel(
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
        viewModel {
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
        viewModel {
            ChangePasswordViewModel(
                changePasswordUseCase = get(),
                snackbarController = get(),
                passwordValidator = get(),
                stringProvider = get(),
            )
        }
        viewModel { (email: String) ->
            ResetPasswordViewModel(
                email = email,
                requestPasswordResetUseCase = get(),
                snackbarController = get(),
                emailValidator = get(),
                stringProvider = get()
            )
        }
        viewModel { (source: NavKey?) ->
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
                source = source,
                analytics = get(),
            )
        }
        viewModel { (source: AppDestination?) ->
            ConfirmEmailViewModel(
                checkEmailConfirmedUseCase = get(),
                getUserUseCase = get(),
                resendConfirmationUseCase = get(),
                snackbarController = get(),
                setEmailConfirmedUseCase = get(),
                stringProvider = get(),
                source = source
            )
        }
        viewModel { (serverId: Long, serverName: String?) ->
            ServerDetailsViewModel(
                getServerDetailsUseCase = get(),
                followServerCoordinator = get(),
                forceWipeReminderCoordinator = get(),
                getUserUseCase = get(),
                stringProvider = get(),
                serverName = serverName,
                serverId = serverId,
                clipboardHandler = get(),
                snackbarController = get(),
                shareHandler = get(),
                reviewPromptCoordinator = get(),
                connectivityObserver = get(),
                analytics = get(),
            )
        }
        viewModel { (plan: SubscriptionPlan?, source: AppDestination?) ->
            SubscriptionViewModel(
                billingRepository = get(),
                confirmPurchaseUseCase = get(),
                reconcilePurchasesUseCase = get(),
                refreshUserUseCase = get(),
                getUserUseCase = get(),
                snackbarController = get(),
                stringProvider = get(),
                getActiveSubscriptionUseCase = get(),
                getProStatusUseCase = get(),
                getUserPreferencesUseCase = get(),
                connectivityObserver = get(),
                analytics = get(),
                adsEntitlementCoordinator = get(),
                reviewPromptCoordinator = get(),
                removeAdsAdChain = get(),
                initialPlan = plan,
                source = source
            )
        }
    }
}
