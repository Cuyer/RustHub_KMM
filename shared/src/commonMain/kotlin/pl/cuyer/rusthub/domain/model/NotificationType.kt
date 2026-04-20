package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

@Immutable
enum class NotificationType {
    MapWipe,
    Wipe,
    RaidPresenceOnline,
    RaidPresenceOffline,
}
