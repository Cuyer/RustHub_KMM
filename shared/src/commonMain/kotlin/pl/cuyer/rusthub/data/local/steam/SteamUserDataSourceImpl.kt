package pl.cuyer.rusthub.data.local.steam

import database.SteamUserEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import pl.cuyer.rusthub.data.local.Queries
import pl.cuyer.rusthub.database.RustHubDatabase
import pl.cuyer.rusthub.domain.model.SteamUser
import pl.cuyer.rusthub.domain.repository.steam.SteamUserDataSource
import pl.cuyer.rusthub.util.CrashReporter
import pl.cuyer.rusthub.util.rethrowIfCancellation
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

class SteamUserDataSourceImpl(
    db: RustHubDatabase,
) : SteamUserDataSource, Queries(db) {
    private val steamUserDao = db.steamUserDao()

    override fun observeUsers(steamIds: List<String>): Flow<List<SteamUser>> {
        val ids = steamIds.toSet()
        return steamUserDao.observeAll()
            .map { users ->
                users
                    .filter { it.steam_id in ids }
                    .map { it.toDomain() }
            }
            .catch { e ->
                e.rethrowIfCancellation()
                CrashReporter.recordException(e)
                throw e
            }
    }

    @OptIn(ExperimentalTime::class)
    override suspend fun upsertUsers(users: List<SteamUser>) {
        if (users.isEmpty()) return
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                val now = Clock.System.now().epochSeconds
                writeTransaction {
                    users.forEach { user ->
                        steamUserDao.upsert(
                            SteamUserEntity(
                                steam_id = user.steamId,
                                avatar = user.avatar,
                                persona_name = user.personaName,
                                persona_state = user.personaState.toLong(),
                                last_logoff = user.lastLogoff,
                                game_id = user.gameId,
                                updated_at = now,
                            )
                        )
                    }
                }
            }
        }
    }

    override suspend fun pruneOlderThan(thresholdEpochSeconds: Long) {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                steamUserDao.pruneOlderThan(thresholdEpochSeconds)
            }
        }
    }

    override suspend fun clear() {
        withContext(Dispatchers.IO) {
            safeExecuteAsync {
                steamUserDao.clear()
            }
        }
    }

    private fun SteamUserEntity.toDomain(): SteamUser =
        SteamUser(
            steamId = steam_id,
            avatar = avatar,
            personaName = persona_name,
            personaState = persona_state.toInt(),
            lastLogoff = last_logoff,
            gameId = game_id,
        )
}
