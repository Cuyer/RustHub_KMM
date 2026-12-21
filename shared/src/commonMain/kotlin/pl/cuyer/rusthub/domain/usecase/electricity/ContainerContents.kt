package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.data.electricity.engine.industrial.ItemContainer
import pl.cuyer.rusthub.data.electricity.engine.industrial.ovenSlotsFor
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import pl.cuyer.rusthub.domain.model.electricity.StorageCatalog

/** What the container sheet's "Add" did: the new start contents and what of the amount fit. */
data class ContainerAdd(val contents: List<SlotStack>, val added: Int, val refused: Boolean)

/**
 * The container sheet's start contents (doc §10.13), placed by the engine's own container: an
 * item tops up its stacks, then takes the first free slots the container accepts it in, a
 * stack at a time. [ContainerAdd.refused] when the container never takes the item (a furnace
 * and Stones). Like [ReadElectricityPlanUseCase], it drives the data-layer engine directly.
 */
object ContainerContents {

    fun add(
        shortName: String,
        contents: List<SlotStack>,
        item: String,
        amount: Int,
        storage: StorageCatalog,
        rules: ElectricityRules,
    ): ContainerAdd {
        val container = container(shortName, contents, storage, rules)
            ?: return ContainerAdd(contents, added = 0, refused = true)
        if (container.allowedSlots(item) == null) {
            return ContainerAdd(contents, added = 0, refused = true)
        }
        var left = amount.coerceAtLeast(0)
        while (left > 0) {
            val moved = container.insert(item, left, 0 until container.capacity)
            if (moved <= 0) break
            left -= moved
        }
        return ContainerAdd(container.stacks(), added = amount - left, refused = false)
    }

    /** As many whole stacks of [item] as the container has slots for it. */
    fun fill(
        shortName: String,
        contents: List<SlotStack>,
        item: String,
        storage: StorageCatalog,
        rules: ElectricityRules,
    ): ContainerAdd {
        val slots = storage.containers[shortName]?.slots ?: 0
        val stack = storage.items[item]?.stackSize?.coerceAtLeast(1) ?: 1
        return add(shortName, contents, item, slots * stack, storage, rules)
    }

    private fun container(
        shortName: String,
        contents: List<SlotStack>,
        storage: StorageCatalog,
        rules: ElectricityRules,
    ): ItemContainer? {
        val slots = storage.containers[shortName]?.slots ?: return null
        val oven = ovenSlotsFor(IndustrialParts.containers[shortName], rules)
        return ItemContainer(slots, oven, storage.items).apply { load(contents) }
    }
}
