package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource

/**
 * Resolves a raid id to the full [Raid].
 *
 * Needed because the `RaidDetail` destination carries the whole object while a
 * notification only carries an id. Raids are always the signed-in user's own
 * and always cached locally, so a filter over the observed list is enough — no
 * network call and no new DAO query.
 */
class GetRaidByIdUseCase(
    private val dataSource: RaidDataSource,
) {
    suspend operator fun invoke(raidId: String): Raid? =
        dataSource.observeRaids().first().firstOrNull { it.id == raidId }
}
