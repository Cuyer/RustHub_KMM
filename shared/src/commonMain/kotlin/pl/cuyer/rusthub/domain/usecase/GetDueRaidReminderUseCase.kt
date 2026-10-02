@file:OptIn(kotlin.time.ExperimentalTime::class)

package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.repository.auth.AuthSessionDataSource
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import kotlin.time.Clock

/** Recheck persisted state at delivery, including edits made after the broadcast was queued. */
class GetDueRaidReminderUseCase(
    private val raids: RaidDataSource,
    private val auth: AuthSessionDataSource,
) {
    suspend operator fun invoke(id: String): Raid? {
        if (auth.getUserOnce()?.subscribed != true) return null
        return raids.observeRaids().first().firstOrNull { raid ->
            raid.id == id && raid.raidStartReminderEnabled &&
                raid.dateTime.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds() <=
                    Clock.System.now().toEpochMilliseconds()
        }
    }
}
