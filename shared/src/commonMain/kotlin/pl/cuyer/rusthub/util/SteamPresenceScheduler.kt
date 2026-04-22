package pl.cuyer.rusthub.util

expect class SteamPresenceScheduler {
    fun schedule()
    fun startNow()
    fun ensureMonitoringScheduled()
    fun scheduleNextPresenceAlarm()
    fun startImmediatePresenceCheck()
    fun cancelPresenceMonitoring()
    fun cancel()
}
