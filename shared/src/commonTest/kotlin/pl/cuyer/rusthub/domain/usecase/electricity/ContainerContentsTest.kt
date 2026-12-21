package pl.cuyer.rusthub.domain.usecase.electricity

import pl.cuyer.rusthub.data.electricity.TestStorage
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import pl.cuyer.rusthub.domain.model.electricity.RuleKeys
import pl.cuyer.rusthub.domain.model.electricity.SlotStack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContainerContentsTest {

    private val rules = ElectricityRules.Default
    private val storage = TestStorage.catalog

    @Test
    fun `adding to a furnace refuses stones and a full box takes what fits`() {
        val stones = ContainerContents.add("furnace", emptyList(), "stones", 100, storage, rules)
        assertTrue(stones.refused)
        assertEquals(0, stones.added)
        assertEquals(emptyList(), stones.contents)

        val almostFull = (0 until 17).map { SlotStack(it, "stones", 1000) }
        val ore = ContainerContents.add("box.wooden", almostFull, "metal.ore", 2500, storage, rules)
        assertFalse(ore.refused)
        assertEquals(1000, ore.added)
        assertEquals(almostFull + SlotStack(17, "metal.ore", 1000), ore.contents)
    }

    @Test
    fun `adding tops up a stack before taking new slots`() {
        val start = listOf(SlotStack(0, "metal.ore", 600))
        val added = ContainerContents.add("box.wooden", start, "metal.ore", 900, storage, rules)

        assertEquals(900, added.added)
        assertEquals(
            listOf(SlotStack(0, "metal.ore", 1000), SlotStack(1, "metal.ore", 500)),
            added.contents,
        )
    }

    @Test
    fun `fill adds whole stacks to every free slot that takes the item`() {
        val box = ContainerContents.fill("box.wooden", emptyList(), "wood", storage, rules)
        assertEquals(18_000, box.added)
        assertEquals(18, box.contents.size)

        val furnace = ContainerContents.fill("furnace", emptyList(), "metal.ore", storage, rules)
        val inputs = rules.param(RuleKeys.FURNACE_INPUT_SLOTS).toInt()
        assertEquals(inputs * 1000, furnace.added)
    }
}
