package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

@Immutable
enum class NotificationType {
    MapWipe,
    Wipe,
    RaidPresenceOnline,
    RaidPresenceOffline,

    /**
     * Monthly force wipe reminder. Unlike the others this is a topic
     * broadcast: identical for every subscriber, so it carries no per-user or
     * per-server payload beyond how long is left.
     */
    ForceWipe,
}
