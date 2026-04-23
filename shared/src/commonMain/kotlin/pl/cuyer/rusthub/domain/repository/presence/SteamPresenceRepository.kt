package pl.cuyer.rusthub.domain.repository.presence

import kotlinx.coroutines.flow.Flow
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.domain.model.SteamPresenceEntry

interface SteamPresenceRepository {
    fun getPresence(
        steamIds: List<String>,
        fromEpochSeconds: Long,
        toEpochSeconds: Long,
    ): Flow<Result<List<SteamPresenceEntry>>>
}
