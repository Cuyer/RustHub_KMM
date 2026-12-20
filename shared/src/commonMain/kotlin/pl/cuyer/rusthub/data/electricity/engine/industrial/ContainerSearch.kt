package pl.cuyer.rusthub.data.electricity.engine.industrial

import pl.cuyer.rusthub.data.electricity.engine.IoEntity
import pl.cuyer.rusthub.data.electricity.engine.entity.IndustrialStorageAdaptor
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys

/**
 * IOEntity.ContainerInputOutput: a storage found through pipes, and the stack size a move to
 * it may take.
 */
data class ContainerInputOutput(val storage: IndustrialStorageAdaptor, val maxStackSize: Int)

/**
 * IOEntity.FindContainerSource (doc §11.3): the storages reached through this entity's
 * industrial inputs or outputs. [ignore] is the game's ignoreList, shared by the whole walk.
 */
fun IoEntity.findContainerSource(
    found: MutableList<ContainerInputOutput>,
    depth: Int,
    input: Boolean,
    ignore: MutableSet<IoEntity> = mutableSetOf(),
    maxStackSize: Int = 0,
) {
    val rules = host.rules
    if (depth <= 0 || found.size >= rules.param(RuleKeys.CONTAINER_SOURCE_MAX_FOUND).toInt()) {
        return
    }
    val maxPerStorage = rules.param(RuleKeys.CONTAINER_SOURCE_MAX_PER_STORAGE).toInt()
    // Walking outputs, every industrial output divides the stack size, connected or not.
    val divisor = if (input) 1 else outputs.count { it.kind == IoKind.INDUSTRIAL }
    val share = maxStackSize / divisor.coerceAtLeast(1)
    for (slot in if (input) inputs else outputs) {
        if (slot.kind != IoKind.INDUSTRIAL) continue
        val next = slot.connectedTo ?: continue
        if (next in ignore) continue
        if (next is IndustrialStorageAdaptor) {
            if (found.count { it.storage === next } < maxPerStorage) {
                found += ContainerInputOutput(next, share)
            }
        } else {
            ignore += next
        }
        // Every stage 1 storage is an adaptor, which the walk goes on through.
        if (next.spec.component.shortName != IndustrialParts.CONVEYOR) {
            next.findContainerSource(found, depth - 1, input, ignore, share)
        }
    }
}
