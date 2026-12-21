package pl.cuyer.rusthub.presentation.features.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.ConveyorFilter
import pl.cuyer.rusthub.domain.model.electricity.ConveyorMode
import pl.cuyer.rusthub.domain.model.electricity.ConveyorSettings
import pl.cuyer.rusthub.domain.model.electricity.ElectricityRules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConveyorEditsTest {

    private val rules = ElectricityRules.Default

    @Test
    fun `filters stop at thirty and limits clamp`() {
        var settings: ConveyorSettings? = null
        repeat(31) { settings = ConveyorEdits.addItem(settings, "item$it", rules) }

        assertEquals(30, settings!!.filters.size)
        assertFalse(ConveyorEdits.canAdd(settings, rules))
        val clamped = ConveyorEdits.setLimits(settings, 0, -5, 100_000_000, 7)
        assertEquals(
            ConveyorFilter("item0", maxInDestination = 0, buffer = ConveyorEdits.LIMIT_MAX,
                keepInSource = 7),
            clamped.filters.first(),
        )
    }

    @Test
    fun `the same item or category is added once`() {
        val first = ConveyorEdits.addItem(null, "metal.ore", rules)
        val once = ConveyorEdits.addItem(first, "metal.ore", rules)
        val category = ConveyorEdits.addCategory(
            ConveyorEdits.addCategory(once, "Resources", rules),
            "Resources",
            rules,
        )

        assertEquals(
            listOf(ConveyorFilter("metal.ore"), ConveyorFilter(category = "Resources")),
            category.filters,
        )
        assertTrue(ConveyorEdits.canAdd(category, rules))
    }

    @Test
    fun `removing a filter keeps the order of the rest and the mode`() {
        val three = listOf("a", "b", "c").fold(ConveyorEdits.setMode(null, ConveyorMode.EXCEPT)) {
            acc, item -> ConveyorEdits.addItem(acc, item, rules)
        }

        val removed = ConveyorEdits.remove(three, 1)

        assertEquals(ConveyorMode.EXCEPT, removed.mode)
        assertEquals(listOf("a", "c"), removed.filters.map { it.item })
    }
}
