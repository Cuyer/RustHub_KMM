package pl.cuyer.rusthub.domain.usecase

import kotlinx.coroutines.flow.first
import pl.cuyer.rusthub.domain.model.Raid
import pl.cuyer.rusthub.domain.repository.auth.AuthSessionDataSource
import pl.cuyer.rusthub.domain.repository.raid.local.RaidDataSource
import pl.cuyer.rusthub.util.AlarmScheduler

/** Replaces OS alarm state from persisted account data; safe to repeat after process death. */
class ReconcileRaidRemindersUseCase(
    private val raids: RaidDataSource,
    private val auth: AuthSessionDataSource,
    private val alarms: AlarmScheduler,
) {
    suspend operator fun invoke(previous: List<Raid> = emptyList()) {
        val current = raids.observeRaids().first()
        val ids = current.mapTo(mutableSetOf()) { it.id }
        previous.filter { it.id !in ids }.forEach(alarms::cancel)
        val eligible = auth.getUserOnce()?.subscribed == true
        current.forEach { raid ->
            if (eligible && raid.raidStartReminderEnabled) alarms.schedule(raid)
            else alarms.cancel(raid)
        }
    }
}
