package pl.cuyer.rusthub.domain.repository.server

import androidx.paging.PagingSource
import database.ServerEntity
import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.domain.model.ServerInfo

interface ServerDataSource {
    suspend fun upsertServers(servers: List<ServerInfo>)
    fun getServersPagingSource(
        cacheKey: String
    ): PagingSource<Int, ServerEntity>
    fun getServerById(serverId: Long): Flow<ServerInfo?>
    suspend fun deleteServers()
    suspend fun hasServers(): Boolean
    suspend fun updateFavourite(serverId: Long, isFavourite: Boolean)
    suspend fun updateSubscription(serverId: Long, isSubscribed: Boolean)
}
