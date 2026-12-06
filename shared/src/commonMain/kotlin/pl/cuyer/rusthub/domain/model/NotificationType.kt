package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

@Immutable
enum class NotificationType {
    /**
     * A server's own upcoming wipe. `MapWipe` used to sit beside this, fed by
     * the backend's `rust_next_wipe_map`, but that field only ever mirrored
     * `rust_next_wipe` — the two types described one event. The backend
     * retired it (thedome, 2026-08-29) and nothing in the upstream feed
     * separates a map wipe from a full one, so this type deliberately does
     * not claim which kind it is. Keep the copy neutral.
     */
    Wipe,
    RaidPresenceOnline,
    RaidPresenceOffline,

    /**
     * Monthly force wipe reminder. Unlike the others this is a topic
     * broadcast: identical for every subscriber, so it carries no per-user or
     * per-server payload beyond how long is left.
     */
    ForceWipe,

    /**
     * A followed Rust Console server just wiped, detected server-side from a seed or
     * world-size change. Past tense, unlike [Wipe]: D11 publishes no schedule, so the
     * alert can only follow the wipe. `consoleServerId` (D11 hashId) opens its details.
     */
    ConsoleWipe,
}
