package pl.cuyer.rusthub.presentation.features.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.sync.ElectricityPlanEditGuard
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
 *
 * It also holds the editor's plans open in [guard], so plan sync sends the editor's saves to a
 * conflict copy instead of over another phone's version; [onReleased] asks for a sync once an
 * editor lets its plan go.
 */
class ElectricityPlanAutosaver(
    private val save: SaveElectricityPlanUseCase,
    private val scope: CoroutineScope,
    private val debounceMs: Long = DEFAULT_DEBOUNCE_MS,
    private val guard: ElectricityPlanEditGuard = ElectricityPlanEditGuard(),
    private val onReleased: () -> Unit = {},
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

    /** The editor opened [planId]: hold it open until [release]. */
    suspend fun open(planId: String) {
        guard.open(planId)
    }

    /**
     * The editor let [planId] go: writes its pending plan (drops it when [discard], for a plan
     * being deleted), frees the plan, then asks for a sync unless discarded. Runs in [scope],
     * so it finishes after the editor is gone.
     */
    fun release(planId: String, discard: Boolean = false) {
        scope.launch {
            if (discard) discard(planId) else write(planId, only = null)
            guard.close(planId)
            if (!discard) onReleased()
        }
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
