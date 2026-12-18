package pl.cuyer.rusthub.work

import pl.cuyer.rusthub.data.sync.background.ElectricityPlanSyncWork
import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import pl.cuyer.rusthub.domain.repository.auth.AuthDataSource
import pl.cuyer.rusthub.domain.repository.favourite.FavouriteSyncDataSource
import pl.cuyer.rusthub.domain.repository.favourite.network.FavouriteRepository
import pl.cuyer.rusthub.domain.repository.monument.MonumentRepository
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentDataSource
import pl.cuyer.rusthub.domain.repository.monument.local.MonumentSyncDataSource
import pl.cuyer.rusthub.domain.repository.purchase.PurchaseRepository
import pl.cuyer.rusthub.domain.repository.purchase.PurchaseSyncDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerDataSource
import pl.cuyer.rusthub.domain.repository.server.ServerQueryCacheDataSource
import pl.cuyer.rusthub.domain.repository.subscription.SubscriptionSyncDataSource
import pl.cuyer.rusthub.domain.repository.subscription.network.SubscriptionRepository
import pl.cuyer.rusthub.domain.repository.user.UserRepository
import pl.cuyer.rusthub.data.sync.background.RaidReminderWork
import pl.cuyer.rusthub.util.MessagingRegistrationManager

class CustomWorkerFactory(
    private val dependenciesProvider: () -> Dependencies,
) : WorkerFactory() {

    data class Dependencies(
        val favouriteRepository: FavouriteRepository,
        val favouriteSyncDataSource: FavouriteSyncDataSource,
        val subscriptionRepository: SubscriptionRepository,
        val subscriptionSyncDataSource: SubscriptionSyncDataSource,
        val serverDataSource: ServerDataSource,
        val cacheDataSource: ServerQueryCacheDataSource,
        val registrationManager: MessagingRegistrationManager,
        val monumentRepository: MonumentRepository,
        val monumentDataSource: MonumentDataSource,
        val monumentSyncDataSource: MonumentSyncDataSource,
        val purchaseRepository: PurchaseRepository,
        val purchaseSyncDataSource: PurchaseSyncDataSource,
        val userRepository: UserRepository,
        val authDataSource: AuthDataSource,
        val raidReminderWork: RaidReminderWork,
        val electricityPlanSyncWork: ElectricityPlanSyncWork,
    )

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters
    ): ListenableWorker? {
        return when (workerClassName) {
            RaidAlarmRestoreWorker::class.qualifiedName -> {
                val dependencies = dependenciesProvider()
                RaidAlarmRestoreWorker(
                    appContext,
                    workerParameters,
                    dependencies.raidReminderWork,
                )
            }
            FavouriteSyncWorker::class.qualifiedName -> {
                val dependencies = dependenciesProvider()
                FavouriteSyncWorker(
                    appContext,
                    workerParameters,
                    dependencies.favouriteRepository,
                    dependencies.favouriteSyncDataSource,
                    dependencies.serverDataSource,
                    dependencies.cacheDataSource,
                )
            }
            SubscriptionSyncWorker::class.qualifiedName -> {
                val dependencies = dependenciesProvider()
                SubscriptionSyncWorker(
                    appContext,
                    workerParameters,
                    dependencies.subscriptionRepository,
                    dependencies.subscriptionSyncDataSource,
                    dependencies.serverDataSource,
                    dependencies.cacheDataSource,
                )
            }
            MonumentsWorker::class.qualifiedName -> {
                val dependencies = dependenciesProvider()
                MonumentsWorker(
                    appContext,
                    workerParameters,
                    dependencies.monumentRepository,
                    dependencies.monumentDataSource,
                    dependencies.monumentSyncDataSource,
                    dependencies.authDataSource,
                )
            }
            PurchaseSyncWorker::class.qualifiedName -> {
                val dependencies = dependenciesProvider()
                PurchaseSyncWorker(
                    appContext,
                    workerParameters,
                    dependencies.purchaseRepository,
                    dependencies.purchaseSyncDataSource
                )
            }
            UserSyncWorker::class.qualifiedName -> {
                val dependencies = dependenciesProvider()
                UserSyncWorker(
                    appContext,
                    workerParameters,
                    dependencies.userRepository,
                    dependencies.authDataSource
                )
            }
            TokenRefreshWorker::class.qualifiedName -> {
                val dependencies = dependenciesProvider()
                TokenRefreshWorker(
                    appContext,
                    workerParameters,
                    dependencies.registrationManager,
                    dependencies.authDataSource,
                )
            }
            ElectricityPlanSyncWorker::class.qualifiedName -> {
                val dependencies = dependenciesProvider()
                ElectricityPlanSyncWorker(
                    appContext,
                    workerParameters,
                    dependencies.electricityPlanSyncWork,
                )
            }
            else -> null
        }
    }
}
