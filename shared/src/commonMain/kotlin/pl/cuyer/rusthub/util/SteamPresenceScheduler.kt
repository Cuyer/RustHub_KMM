package pl.cuyer.rusthub.util

expect class SteamPresenceScheduler {
    fun schedule()
    fun startNow()
    fun cancel()
}

