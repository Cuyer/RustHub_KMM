package pl.cuyer.rusthub.domain.model.electricity.sync

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Which plans the editor has open, and where their saves go once sync replaced or deleted the
 * plan underneath (docs/superpowers/specs/2026-12-18-electricity-plan-sync-design.md §6.4).
 *
 * Sync answers and editor saves both run inside [withLock], so a save never lands between a
 * pull's check and its write. The lock is not reentrant: [open] and [close] take it too, so
 * never call them from inside [withLock].
 */
class ElectricityPlanEditGuard {
    private val mutex = Mutex()
    private val openCounts = HashMap<String, Int>()
    private val redirects = HashMap<String, String>()

    suspend fun <T> withLock(block: suspend () -> T): T = mutex.withLock { block() }

    /** The editor opened [planId]; counted, so two editors on one plan both need [close]. */
    suspend fun open(planId: String) {
        mutex.withLock { openCounts[planId] = (openCounts[planId] ?: 0) + 1 }
    }

    /** The editor let [planId] go; the last close also drops its redirect. */
    suspend fun close(planId: String) {
        mutex.withLock {
            val left = (openCounts[planId] ?: 0) - 1
            if (left > 0) {
                openCounts[planId] = left
            } else {
                openCounts.remove(planId)
                redirects.remove(planId)
            }
        }
    }

    /** Inside [withLock] only. */
    fun isOpen(planId: String): Boolean = planId in openCounts

    /** Inside [withLock] only: the conflict copy the editor's saves of [planId] now go to. */
    fun copyIdFor(planId: String): String? = redirects[planId]

    /** Inside [withLock] only: from now on the editor's saves of [planId] go to [copyId]. */
    fun redirect(planId: String, copyId: String) {
        if (isOpen(planId)) redirects[planId] = copyId
    }
}
