package pl.cuyer.rusthub.presentation.features.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan

/**
 * The editor's undo and redo, kept in memory for one editor session (spec §2). [past] holds
 * the plans before each edit, oldest first and at most [capacity] of them; [future] the plans
 * undone, most recent last. A new edit clears [future].
 */
data class EditHistory(
    val past: List<ElectricityPlan> = emptyList(),
    val future: List<ElectricityPlan> = emptyList(),
    val capacity: Int = DEFAULT_CAPACITY,
) {
    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    /** Records [before], the plan as it was before the edit just made. */
    fun record(before: ElectricityPlan): EditHistory =
        copy(past = (past + before).takeLast(capacity), future = emptyList())

    /** The history after undoing, and the plan to show; null with nothing to undo. */
    fun undo(current: ElectricityPlan): Pair<EditHistory, ElectricityPlan>? {
        val previous = past.lastOrNull() ?: return null
        return copy(past = past.dropLast(1), future = future + current) to previous
    }

    /** The history after redoing, and the plan to show; null with nothing to redo. */
    fun redo(current: ElectricityPlan): Pair<EditHistory, ElectricityPlan>? {
        val next = future.lastOrNull() ?: return null
        return copy(past = (past + current).takeLast(capacity), future = future.dropLast(1)) to next
    }

    companion object {
        const val DEFAULT_CAPACITY = 50
    }
}
