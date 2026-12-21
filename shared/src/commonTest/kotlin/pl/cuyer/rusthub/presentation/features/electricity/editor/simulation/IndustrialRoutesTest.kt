package pl.cuyer.rusthub.presentation.features.electricity.editor.simulation

import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.ItemTransfer
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.Wire
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class IndustrialRoutesTest {

    private fun element(id: String, shortName: String) = PlacedElement(id, shortName, 0f, 0f)

    private fun pipe(id: String, from: String, out: String, to: String, input: String) =
        Wire(id, from, out, to, input, IoKind.INDUSTRIAL)

    private fun plan(vararg wires: Wire) = ElectricityPlan(
        id = "p",
        name = "p",
        createdAtMs = 0,
        updatedAtMs = 0,
        elements = listOf(
            element("a", "box.wooden"),
            element("cv", "industrial.conveyor"),
            element("sp", "industrial.splitter"),
            element("cb", "industrial.combiner"),
            element("f1", "furnace"),
            element("f2", "furnace"),
        ),
        wires = wires.toList(),
    )

    private fun moved(from: String, to: String) =
        ItemTransfer(5.0, "cv", from, to, "metal.ore", 64)

    @Test
    fun `a route runs from the source box through the splitter to its furnace`() {
        val furnaces = plan(
            pipe("w1", "a", "Industrial Out", "cv", "Industrial Input"),
            pipe("w2", "cv", "Industrial Output", "sp", "Industrial In"),
            pipe("w3", "sp", "Industrial Out 1", "f1", "Industrial In"),
            pipe("w4", "sp", "Industrial Out 2", "f2", "Industrial In"),
        )

        assertEquals(listOf("w1", "w2", "w4"), industrialRoute(furnaces, moved("a", "f2")))
        assertEquals(listOf("w1", "w2", "w3"), industrialRoute(furnaces, moved("a", "f1")))
    }

    @Test
    fun `a route runs through a chained container, as the conveyor pulls through it`() {
        val chained = plan(
            pipe("w1", "f1", "Industrial Out", "a", "Industrial In"),
            pipe("w2", "a", "Industrial Out", "cv", "Industrial Input"),
            pipe("w3", "cv", "Industrial Output", "f2", "Industrial In"),
        )

        assertEquals(listOf("w1", "w2", "w3"), industrialRoute(chained, moved("f1", "f2")))
    }

    @Test
    fun `a looped or open route yields no token path`() {
        val looped = plan(
            pipe("w1", "a", "Industrial Out", "cb", "Industrial In 1"),
            pipe("w2", "cb", "Industrial Out", "cv", "Industrial Input"),
            pipe("w3", "cv", "Industrial Output", "sp", "Industrial In"),
            pipe("w4", "sp", "Industrial Out 1", "cb", "Industrial In 2"),
        )

        assertNull(industrialRoute(looped, moved("a", "f1")))
        assertNull(industrialRoute(plan(), moved("a", "f1")))
    }

    @Test
    fun `tokens are capped per route and expire`() {
        val route = listOf("w1", "w2")
        val other = listOf("w1", "w3")
        val five = (1L..5L).map { ItemToken(it, route, "metal.ore", startMs = 0L) }
        val flying = flyTokens(emptyList(), five + ItemToken(6, other, "wood", 0L), nowMs = 100L)

        assertEquals(listOf(1L, 2L, 3L, 6L), flying.map { it.id })
        // A full route keeps its tokens in flight to the end and drops new arrivals.
        val later = flyTokens(flying, listOf(ItemToken(7, route, "metal.ore", 50L)), nowMs = 100L)
        assertEquals(listOf(1L, 2L, 3L, 6L), later.map { it.id })
        assertEquals(emptyList(), flyTokens(flying, emptyList(), nowMs = TOKEN_FLIGHT_MS))
    }
}
