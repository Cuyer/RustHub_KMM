package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.domain.model.electricity.IoKind

/** Port of the game's `IOEntity.IOSlot` (docs/electricity-planner.md §3.1). */
class IoSlot(val index: Int, val name: String, val kind: IoKind) {
    var connectedTo: IoEntity? = null
    var connectedToSlot: Int = -1
    var wireId: String? = null

    /** What `updateOutputs` last sent through this output. */
    var lastSent: Int = 0
}
