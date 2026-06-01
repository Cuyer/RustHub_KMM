package pl.cuyer.rusthub.data.local.subscription

import database.SubscriptionSyncEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.SubscriptionSyncOperation
import pl.cuyer.rusthub.domain.model.SyncState
import pl.cuyer.rusthub.domain.repository.subscription.SubscriptionSyncDataSource

class SubscriptionSyncDataSourceImpl(
    db: RustHubDatabase
) : SubscriptionSyncDataSource, Queries(db) {
    private val subscriptionSyncDao = db.subscriptionSyncDao()

    override suspend fun upsertOperation(operation: SubscriptionSyncOperation) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                subscriptionSyncDao.upsert(
                    SubscriptionSyncEntity(
                        server_id = operation.serverId,
                        action = if (operation.isAdd) 1L else 0L,
                        sync_state = operation.syncState.name,
                    )
                )
            }
        }
    }

    override suspend fun deleteOperation(serverId: Long) {
        withContext(Dispatchers.IO) { safeExecuteAsync { subscriptionSyncDao.delete(serverId) } }
    }

    override suspend fun getPendingOperations(): List<SubscriptionSyncOperation> {
        return withContext(Dispatchers.IO) {
            safeQueryAsync(emptyList()) {
                subscriptionSyncDao.getPending()
                    .map {
                        SubscriptionSyncOperation(
                            serverId = it.server_id,
                            isAdd = it.action == 1L,
                            syncState = SyncState.valueOf(it.sync_state)
                        )
                    }
            }
        }
    }

    override suspend fun clearOperations() {
        withContext(Dispatchers.IO) { safeExecuteAsync { subscriptionSyncDao.clear() } }
    }
}
