package pl.cuyer.rusthub.presentation.features.electricity.editor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.PlanWriteResult
import pl.cuyer.rusthub.domain.usecase.electricity.SaveElectricityPlanUseCase

/** How one write of [planId] ended, for the editor that has it open. */
data class AutosaveResult(val planId: String, val result: PlanWriteResult)

/**
 * Saves the editor's plans once edits go quiet (docs/electricity-planner.md §10.3).
 *
 * It lives as long as the app and writes from its own [scope], so a save outlives the editor
 * that asked for it, and a caller that is cancelled mid-write never cancels the write. It keeps
 * only the newest plan per id; a write sends whatever is newest when it starts, and [writes]
 * keeps two writes from running at once, so an older plan never lands after a newer one.
 */
class ElectricityPlanAutosaver(
    private val save: SaveElectricityPlanUseCase,
    private val scope: CoroutineScope,
    private val debounceMs: Long = DEFAULT_DEBOUNCE_MS,
) {
    /** One schedule's plan; its identity tells a timer whether a newer plan replaced it. */
    private class Pending(val plan: ElectricityPlan)

    private val pending = MutableStateFlow<Map<String, Pending>>(emptyMap())
    private val writes = Mutex()
    private val _results = MutableSharedFlow<AutosaveResult>(extraBufferCapacity = RESULTS_BUFFER)

    /** Every write's result, for whichever editor has that plan open. */
    val results: SharedFlow<AutosaveResult> = _results.asSharedFlow()

    /** Holds [plan] as its id's newest and writes it after [debounceMs] with no newer one. */
    fun schedule(plan: ElectricityPlan) {
        val entry = Pending(plan)
        pending.update { it + (plan.id to entry) }
        scope.launch {
            delay(debounceMs)
            write(plan.id, only = entry)
        }
    }

    /** Writes [planId]'s pending plan now; null when nothing is pending. */
    suspend fun flush(planId: String): PlanWriteResult? =
        scope.async { write(planId, only = null) }.await()

    /** [flush], without waiting: for an editor that is going away. */
    fun flushAsync(planId: String) {
        scope.launch { write(planId, only = null) }
    }

    /** Drops [planId]'s pending plan; its timer then finds nothing to write. */
    fun discard(planId: String) {
        pending.update { it - planId }
    }

    private suspend fun write(planId: String, only: Pending?): PlanWriteResult? {
        val result = writes.withLock {
            val plan = take(planId, only) ?: return null
            save(plan)
        }
        _results.emit(AutosaveResult(planId, result))
        return result
    }

    /** Takes [planId]'s pending plan; with [only], just while that one is still the newest. */
    private fun take(planId: String, only: Pending?): ElectricityPlan? {
        while (true) {
            val current = pending.value
            val entry = current[planId] ?: return null
            if (only != null && entry !== only) return null
            if (pending.compareAndSet(current, current - planId)) return entry.plan
        }
    }

    private companion object {
        const val DEFAULT_DEBOUNCE_MS = 600L
        const val RESULTS_BUFFER = 16
    }
}
