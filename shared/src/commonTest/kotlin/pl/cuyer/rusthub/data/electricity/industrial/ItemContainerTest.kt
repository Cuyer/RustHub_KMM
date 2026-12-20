package pl.cuyer.rusthub.data.electricity.industrial

import pl.cuyer.rusthub.data.electricity.TestStorage
import pl.cuyer.rusthub.data.electricity.engine.industrial.ItemContainer
import pl.cuyer.rusthub.data.electricity.engine.industrial.OvenSlots
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Doc §11.1. */
class ItemContainerTest {
    private fun box(capacity: Int = 48) = ItemContainer(capacity, null, TestStorage.catalog.items)
    private fun furnace() = ItemContainer(6, OvenSlots(1, 2, 3), TestStorage.catalog.items)
    private fun largeFurnace() = ItemContainer(17, OvenSlots(2, 5, 10), TestStorage.catalog.items)

    @Test
    fun `an item stacks onto its own stack before taking a free slot`() {
        val box = box()
        box.load(listOf(SlotStack(3, "wood", 500)))

        assertEquals(100, box.insert("wood", 100, 0..47))
        assertEquals(listOf(SlotStack(3, "wood", 600)), box.stacks())
    }

    @Test
    fun `a full stack spills into the next free slot in range`() {
        val box = box()
        box.load(listOf(SlotStack(0, "wood", 1000)))

        assertEquals(100, box.insert("wood", 100, 0..47))
        assertEquals(listOf(SlotStack(0, "wood", 1000), SlotStack(1, "wood", 100)), box.stacks())
    }

    @Test
    fun `insert stops at the end of the range and returns what fit`() {
        val box = box()
        box.load(listOf(SlotStack(0, "stones", 10), SlotStack(1, "wood", 950)))

        assertEquals(50, box.insert("wood", 100, 0..1))
        assertEquals(SlotStack(1, "wood", 1000), box.stacks()[1])
        assertEquals(0, box.insert("wood", 100, 0..1))
        assertEquals(2, box.usedSlots)
    }

    @Test
    fun `topping up a stack leaves the rest with the caller`() {
        val box = box()
        box.load(listOf(SlotStack(1, "wood", 950)))

        assertEquals(50, box.insert("wood", 100, 0..47))
        assertEquals(listOf(SlotStack(1, "wood", 1000)), box.stacks())
    }

    @Test
    fun `the stack that entered first is topped up first`() {
        val box = box()
        box.load(listOf(SlotStack(5, "wood", 100), SlotStack(2, "wood", 100)))

        box.insert("wood", 10, 0..47)

        assertEquals(listOf(SlotStack(2, "wood", 100), SlotStack(5, "wood", 110)), box.stacks())
    }

    @Test
    fun `a furnace takes wood only in its fuel slot`() {
        val furnace = furnace()
        assertEquals(0..0, furnace.allowedSlots("wood"))

        assertEquals(100, furnace.insert("wood", 100, 0..2))
        assertEquals(listOf(SlotStack(0, "wood", 100)), furnace.stacks())

        furnace.load(listOf(SlotStack(0, "wood", 1000)))
        assertEquals(0, furnace.insert("wood", 100, 0..2))
    }

    @Test
    fun `a furnace takes ore only in its input slots and refuses stones`() {
        val furnace = furnace()
        assertEquals(1..2, furnace.allowedSlots("metal.ore"))
        assertEquals(1..2, furnace.allowedSlots("sulfur.ore"))
        assertEquals(1..2, furnace.allowedSlots("hq.metal.ore"))
        assertNull(furnace.allowedSlots("stones"))

        assertEquals(100, furnace.insert("metal.ore", 100, 0..2))
        assertEquals(listOf(SlotStack(1, "metal.ore", 100)), furnace.stacks())
        assertEquals(0, furnace.insert("stones", 100, 0..5))
    }

    @Test
    fun `a furnace takes metal fragments only in its output slots`() {
        val furnace = furnace()
        assertEquals(3..5, furnace.allowedSlots("metal.fragments"))
        assertEquals(3..5, furnace.allowedSlots("charcoal"))

        assertEquals(0, furnace.insert("metal.fragments", 100, 0..2))
        assertEquals(100, furnace.insert("metal.fragments", 100, 0..5))
        assertEquals(listOf(SlotStack(3, "metal.fragments", 100)), furnace.stacks())
    }

    @Test
    fun `a large furnace has two fuel, five input and ten output slots`() {
        val large = largeFurnace()

        assertEquals(0..1, large.allowedSlots("wood"))
        assertEquals(2..6, large.allowedSlots("metal.ore"))
        assertEquals(7..16, large.allowedSlots("metal.fragments"))
    }

    @Test
    fun `an item the list does not know stacks to one`() {
        val box = box()
        assertEquals(1, box.stackSize("rifle.ak"))

        assertEquals(1, box.insert("rifle.ak", 5, 0..47))
        assertEquals(1, box.insert("rifle.ak", 5, 0..47))
        assertEquals(
            listOf(SlotStack(0, "rifle.ak", 1), SlotStack(1, "rifle.ak", 1)),
            box.stacks(),
        )
    }

    @Test
    fun `fill counts used slots of all slots`() {
        val box = box(capacity = 18)
        box.load(
            listOf(
                SlotStack(0, "wood", 1000),
                SlotStack(5, "stones", 1),
                SlotStack(17, "scrap", 20),
            ),
        )

        assertEquals(3, box.usedSlots)
        assertEquals(16, box.fillPercent())
        assertEquals(1, box.remove(5, 4))
        assertEquals(2, box.usedSlots)
    }

    @Test
    fun `start contents that do not fit are skipped or clamped`() {
        val furnace = furnace()

        furnace.load(
            listOf(
                SlotStack(6, "wood", 10),
                SlotStack(-1, "wood", 10),
                SlotStack(1, "metal.ore", 50),
                SlotStack(1, "sulfur.ore", 50),
                SlotStack(2, "sulfur.ore", 0),
                SlotStack(2, "sulfur.ore", -5),
                SlotStack(0, "wood", 5000),
                SlotStack(3, "metal.ore", 10),
                SlotStack(4, "stones", 10),
            ),
        )

        assertEquals(
            listOf(SlotStack(0, "wood", 1000), SlotStack(1, "metal.ore", 50)),
            furnace.stacks(),
        )
    }

    @Test
    fun `a copy holds the same stacks and moves on its own`() {
        val source = box()
        source.load(listOf(SlotStack(5, "wood", 100), SlotStack(2, "wood", 100)))
        val twin = box()

        twin.copyFrom(source)
        twin.insert("wood", 10, 0..47)

        assertEquals(listOf(SlotStack(2, "wood", 100), SlotStack(5, "wood", 110)), twin.stacks())
        assertEquals(listOf(SlotStack(2, "wood", 100), SlotStack(5, "wood", 100)), source.stacks())
    }
}
