package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.NotificationDeepLink
import pl.cuyer.rusthub.domain.model.NotificationType
import pl.cuyer.rusthub.domain.model.RaidPresenceSummary

expect class NotificationPresenter {
    fun show(
        name: String,
        type: NotificationType,
        timestamp: String,
        deepLink: NotificationDeepLink? = null,
    )

    fun showRaidPresence(
        raidName: String,
        playerNames: List<String>,
        type: NotificationType,
        presenceSummary: RaidPresenceSummary,
        deepLink: NotificationDeepLink? = null,
    )
}
