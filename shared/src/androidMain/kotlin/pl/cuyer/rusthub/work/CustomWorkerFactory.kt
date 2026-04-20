package pl.cuyer.rusthub.work

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import pl.cuyer.rusthub.domain.repository.favourite.FavouriteSyncDataSource
import pl.cuyer.rusthub.domain.repository.favourite.network.FavouriteRepository
import pl.cuyer.rusthub.domain.repository.server.ServerDataSource
import pl.cuyer.rusthub.domain.repository.subscription.SubscriptionSyncDataSource
import pl.cuyer.rusthub.domain.repository.subscription.network.SubscriptionRepository
import pl.cuyer.rusthub.util.MessagingTokenManager
import pl.cuyer.rusthub.domain.repository.monument.MonumentRepository
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentDataSource
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource
import pl.cuyer.rusthub.domain.repository.purchase.PurchaseRepository
import pl.cuyer.rusthub.domain.repository.purchase.PurchaseSyncDataSource
import pl.cuyer.rusthub.domain.repository.presence.SteamPresenceDataSource
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.domain.repository.user.UserRepository
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.usecase.PruneSteamPresenceUseCase
import pl.cuyer.rusthub.domain.usecase.RecordSteamPresenceUseCase
import pl.cuyer.rusthub.domain.usecase.SearchSteamUserUseCase

class CustomWorkerFactory(
    private val favouriteRepository: FavouriteRepository,
    private val favouriteSyncDataSource: FavouriteSyncDataSource,
    private val subscriptionRepository: SubscriptionRepository,
    private val subscriptionSyncDataSource: SubscriptionSyncDataSource,
    private val serverDataSource: ServerDataSource,
    private val tokenManager: MessagingTokenManager,
    private val monumentRepository: MonumentRepository,
    private val monumentDataSource: MonumentDataSource,
    private val monumentSyncDataSource: MonumentSyncDataSource,
    private val purchaseRepository: PurchaseRepository,
    private val purchaseSyncDataSource: PurchaseSyncDataSource,
    private val userRepository: UserRepository,
    private val authDataSource: AuthDataSource,
    private val raidDataSource: RaidDataSource,
    private val steamPresenceDataSource: SteamPresenceDataSource,
    private val searchSteamUserUseCase: SearchSteamUserUseCase,
    private val recordSteamPresenceUseCase: RecordSteamPresenceUseCase,
    private val pruneSteamPresenceUseCase: PruneSteamPresenceUseCase,
) : WorkerFactory() {

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? {
        return when (workerClassName) {
            FavouriteSyncWorker::class.qualifiedName -> {
                FavouriteSyncWorker(
                    appContext,
                    workerParameters,
                    favouriteRepository,
                    favouriteSyncDataSource,
                    serverDataSource
                )
            }
            SubscriptionSyncWorker::class.qualifiedName -> {
                SubscriptionSyncWorker(
                    appContext,
                    workerParameters,
                    subscriptionRepository,
                    subscriptionSyncDataSource,
                    serverDataSource
                )
            }
            MonumentsWorker::class.qualifiedName -> {
                MonumentsWorker(
                    appContext,
                    workerParameters,
                    monumentRepository,
                    monumentDataSource,
                    monumentSyncDataSource
                )
            }
            PurchaseSyncWorker::class.qualifiedName -> {
                PurchaseSyncWorker(
                    appContext,
                    workerParameters,
                    purchaseRepository,
                    purchaseSyncDataSource
                )
            }
            UserSyncWorker::class.qualifiedName -> {
                UserSyncWorker(
                    appContext,
                    workerParameters,
                    userRepository,
                    authDataSource
                )
            }
            TokenRefreshWorker::class.qualifiedName -> {
                TokenRefreshWorker(appContext, workerParameters, tokenManager)
            }
            SteamPresenceWorker::class.qualifiedName -> {
                SteamPresenceWorker(
                    appContext,
                    workerParameters,
                    raidDataSource,
                    steamPresenceDataSource,
                    searchSteamUserUseCase,
                    recordSteamPresenceUseCase,
                    pruneSteamPresenceUseCase,
                )
            }
            else -> null
        }
    }
}
