package pl.cuyer.rusthub.util

import pl.cuyer.rusthub.domain.model.NotificationType
import pl.cuyer.rusthub.domain.model.RaidPresenceSummary

actual class NotificationPresenter {
    actual fun show(name: String, type: NotificationType, timestamp: String) { /* no-op */ }
    actual fun showRaidPresence(
        raidName: String,
        playerNames: List<String>,
        type: NotificationType,
        presenceSummary: RaidPresenceSummary,
    ) { /* no-op */ }
}
