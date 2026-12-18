package pl.cuyer.rusthub.domain.model.electricity

/**
 * Where a stored plan stands against the server (docs/superpowers/specs/
 * 2026-12-18-electricity-plan-sync-design.md §6.2). Every player write makes a plan [PENDING].
 */
enum class PlanSyncState {
    /** The server holds exactly this plan. */
    SYNCED,

    /** Changed on this phone and not yet confirmed by the server. */
    PENDING,

    /** Refused because the account already holds its limit of plans; retried when room appears. */
    OVER_LIMIT,

    /** Refused as malformed; kept on the phone and not retried until the player edits it. */
    INVALID,
}
