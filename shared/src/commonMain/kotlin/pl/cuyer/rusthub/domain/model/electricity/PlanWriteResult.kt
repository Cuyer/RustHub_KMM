package pl.cuyer.rusthub.domain.model.electricity

/**
 * What became of a change to a stored plan, so the editor can tell a plan the player deleted
 * from a write that failed, and neither from one that worked.
 */
enum class PlanWriteResult {
    /** The change is stored. */
    SAVED,

    /** No plan has this id: the player deleted it. Nothing was written. */
    GONE,

    /** Nothing was written: a blank name, or a stored plan this app cannot read. */
    REFUSED,

    /** The database failed and nothing was written; the error went to Crashlytics. */
    FAILED,
}
