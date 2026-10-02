package pl.cuyer.rusthub.util

/** Deferrable account raid refresh; precise delivery remains owned by AlarmScheduler. */
expect class RaidReminderScheduler {
    fun refresh()
}
