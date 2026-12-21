package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.Wire
import pl.cuyer.rusthub.presentation.features.electricity.editor.PortRef
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardGeometryTest {

    @Test
    fun `a label backdrop covers the label and the value, padded`() {
        val rect = labelBackdrop(
            center = Offset(100f, 50f),
            top = 80f,
            label = IntSize(60, 12),
            value = IntSize(40, 10),
        )
        assertEquals(Rect(67f, 77f, 133f, 105f), rect)
    }

    private val catalog: Map<String, ElectricityComponent> = CatalogFixtures.all

    /** The memory cell: four inputs and two outputs. */
    private val cell = catalog.getValue("electrical.memorycell")

    private fun plan(vararg elements: PlacedElement, wires: List<Wire> = emptyList()) =
        ElectricityPlan(
            id = "p", name = "Plan", createdAtMs = 0, updatedAtMs = 0,
            elements = elements.toList(), wires = wires,
        )

    private fun assertNear(expected: Offset, actual: Offset, tolerance: Float = 1e-3f) {
        assertTrue(
            abs(expected.x - actual.x) <= tolerance && abs(expected.y - actual.y) <= tolerance,
            "expected $expected, was $actual",
        )
    }

    @Test
    fun `toBoard undoes toScreen`() {
        val transforms = listOf(
            BoardTransform(),
            BoardTransform(Offset(10f, -20f), 0.3f),
            BoardTransform(Offset(-500f, 300f), 2.5f),
        )
        val points = listOf(Offset.Zero, Offset(12.5f, -7f), Offset(1000f, 2000f))

        transforms.forEach { t -> points.forEach { assertNear(it, t.toBoard(t.toScreen(it))) } }
        val doubled = BoardTransform(Offset(10f, 20f), 2f)

        assertEquals(Offset(30f, 60f), doubled.toScreen(Offset(10f, 20f)))
    }

    @Test
    fun `zoom keeps the focus point still and clamps the scale`() {
        val before = BoardTransform(Offset(10f, 20f), 1f)
        val focus = Offset(100f, 100f)

        val after = before.zoomed(2f, focus = focus)

        assertNear(before.toBoard(focus), after.toBoard(focus))
        assertEquals(2f, after.scale)
        assertEquals(MAX_SCALE, BoardTransform(scale = 2f).zoomed(10f, Offset.Zero).scale)
        assertEquals(MIN_SCALE, BoardTransform(scale = 0.5f).zoomed(0.01f, Offset.Zero).scale)
        assertEquals(before, before.zoomed(Float.NaN, focus))
    }

    @Test
    fun `panning moves the offset`() {
        assertEquals(
            BoardTransform(Offset(15f, 15f), 2f),
            BoardTransform(Offset(10f, 20f), 2f).panned(Offset(5f, -5f)),
        )
    }

    @Test
    fun `inputs sit on the top half of the rim and outputs on the bottom half`() {
        val element = PlacedElement("m", cell.shortName, 100f, 200f)

        cell.inputs.forEach { assertTrue(portPosition(element, cell, it).y < 200f, it.name) }
        cell.outputs.forEach { assertTrue(portPosition(element, cell, it).y > 200f, it.name) }
    }

    @Test
    fun `ports spread evenly and stay on the rim, first on the left`() {
        val element = PlacedElement("m", cell.shortName, 100f, 200f)

        listOf(cell.inputs, cell.outputs).forEach { ports ->
            val positions = ports.map { portPosition(element, cell, it) - Offset(100f, 200f) }
            positions.forEach { assertEquals(NODE_RADIUS, it.getDistance(), 1e-3f) }
            val angles = positions.map { atan2(it.y, it.x) }
            val steps = angles.zipWithNext { a, b -> abs(b - a) }
            steps.forEach { assertEquals(steps.first(), it, 1e-3f) }
            assertEquals(positions.sortedBy { it.x }, positions)
        }
    }

    @Test
    fun `a port is hit within 24 dp of screen distance at any zoom`() {
        val element = PlacedElement("m", cell.shortName, 0f, 0f)
        val board = plan(element)
        val set = cell.inputs[1]
        val port = portPosition(element, cell, set)

        listOf(0.5f, 1f, 2f).forEach { scale ->
            val outward = (port / NODE_RADIUS)
            val near = port + outward * (23f / scale)
            val far = port + outward * (25f / scale)
            assertEquals(PortRef("m", set.name), hitPort(board, catalog, near, scale), "$scale")
            assertNull(hitPort(board, catalog, far, scale), "$scale")
        }
    }

    @Test
    fun `the nearest port wins where touch targets overlap`() {
        val element = PlacedElement("m", cell.shortName, 0f, 0f)
        val first = portPosition(element, cell, cell.inputs[0])
        val second = portPosition(element, cell, cell.inputs[1])
        val nearSecond = first + (second - first) * 0.6f

        assertEquals(
            PortRef("m", cell.inputs[1].name),
            hitPort(plan(element), catalog, nearSecond, 1f),
        )
    }

    @Test
    fun `an element is hit inside its circle, the last drawn first`() {
        val under = PlacedElement("a", "ceilinglight", 0f, 0f)
        val over = PlacedElement("b", "ceilinglight", 20f, 0f)

        assertEquals("b", hitElement(plan(under, over), Offset(10f, 0f)))
        assertEquals("a", hitElement(plan(under, over), Offset(-20f, 0f)))
        assertNull(hitElement(plan(under, over), Offset(0f, 40f)))
    }

    @Test
    fun `a wire leaves its output downwards and enters its input from above`() {
        val curve = wireCurve(Offset(0f, 0f), Offset(200f, 150f))

        assertEquals(Offset(0f, 0f), curve.point(0f))
        assertEquals(Offset(200f, 150f), curve.point(1f))
        assertEquals(0f, curve.control1.x)
        assertTrue(curve.control1.y > 0f)
        assertEquals(200f, curve.control2.x)
        assertTrue(curve.control2.y < 150f)
    }

    @Test
    fun `a wire's ends reach out with its length, within limits`() {
        fun reach(length: Float) = wireCurve(Offset.Zero, Offset(0f, length)).control1.y

        assertEquals(40f, reach(20f))
        assertTrue(reach(300f) > reach(200f))
        assertEquals(120f, reach(2_000f))
    }

    @Test
    fun `a wire into an input above its output loops out to the side`() {
        val curve = wireCurve(Offset(0f, 300f), Offset(0f, 0f))

        assertTrue((1..9).all { curve.point(it / 10f).x > 0f })
    }

    @Test
    fun `a wire into one of two inputs keeps clear of the other`() {
        val branch = PlacedElement("br", "test.source", 0f, 190f)
        val blocker = PlacedElement("bl", "test.blocker", 250f, 380f)
        val catalog = mapOf(
            "test.source" to CatalogFixtures.genericSource,
            "test.blocker" to CatalogFixtures.electricBlocker,
        )
        val wire = Wire("w", "br", "Power Out B", "bl", "Block Passthrough", IoKind.ELECTRIC)
        val board = plan(branch, blocker, wires = listOf(wire))
        val curve = assertNotNull(wireCurve(board, catalog, wire))
        val otherInput = portPosition(
            blocker,
            CatalogFixtures.electricBlocker,
            CatalogFixtures.electricBlocker.inputs.first { it.name == "Power In" },
        )

        val nearest = (0..100).minOf { (curve.point(it / 100f) - otherInput).getDistance() }
        assertTrue(nearest > 24f, "$nearest")
    }

    @Test
    fun `a wire is hit near its curve, not near its straight chord`() {
        val source = PlacedElement("s", "test.source", 0f, 0f)
        val lamp = PlacedElement("c", "test.consumer", 600f, 0f)
        val wire = Wire("w1", "s", "Power Out A", "c", "Power In", IoKind.ELECTRIC)
        val board = plan(source, lamp, wires = listOf(wire))
        val curve = assertNotNull(wireCurve(board, catalog, wire))
        val onCurve = curve.point(0.25f)
        val onChord = curve.start * 0.75f + curve.end * 0.25f

        assertEquals("w1", hitWire(board, catalog, onCurve + Offset(0f, 8f), 1f))
        assertNull(hitWire(board, catalog, onChord, 1f))
        assertNull(hitWire(board, catalog, onCurve + Offset(0f, 20f), 2f))
    }

    @Test
    fun `a wire to an unknown element or a vanished port still has a curve from the rim`() {
        val source = PlacedElement("s", "test.source", 0f, 0f)
        val gone = PlacedElement("x", "gone.item", 300f, 0f)
        val lamp = PlacedElement("c", "test.consumer", 0f, 300f)
        val toGone = Wire("w1", "s", "Power Out A", "x", "Power In", IoKind.ELECTRIC)
        val toVanished = Wire("w2", "s", "Power Out B", "c", "Old Port", IoKind.ELECTRIC)
        val dangling = Wire("w3", "s", "Power Out C", "nope", "Power In", IoKind.ELECTRIC)
        val board = plan(source, gone, lamp, wires = listOf(toGone, toVanished, dangling))

        assertEquals(Offset(300f, -NODE_RADIUS), wireCurve(board, catalog, toGone)?.end)
        assertEquals(Offset(0f, 300f - NODE_RADIUS), wireCurve(board, catalog, toVanished)?.end)
        assertNull(wireCurve(board, catalog, dangling))
    }

    @Test
    fun `fit to view shows every element with the padding`() {
        val board = plan(
            PlacedElement("a", "ceilinglight", -200f, 50f),
            PlacedElement("b", "ceilinglight", 900f, 700f),
        )
        val viewport = Size(1_000f, 800f)

        val t = fitTransform(board, viewport, padding = 48f)

        val margin = NODE_RADIUS + LABEL_MARGIN
        board.elements.forEach { e ->
            val topLeft = t.toScreen(Offset(e.x - margin, e.y - margin))
            val bottomRight = t.toScreen(Offset(e.x + margin, e.y + margin))
            assertTrue(topLeft.x >= 48f - 1e-3f && topLeft.y >= 48f - 1e-3f, "$topLeft")
            assertTrue(
                bottomRight.x <= 952f + 1e-3f && bottomRight.y <= 752f + 1e-3f,
                "$bottomRight",
            )
        }
        assertNear(Offset(500f, 400f), t.toScreen(Offset(350f, 375f)))
        assertEquals(MAX_SCALE, fitTransform(plan(board.elements[0]), viewport).scale)
    }

    @Test
    fun `fit to a subset centres only those elements`() {
        val near = PlacedElement("e1", "ceilinglight", 0f, 0f)
        val far = PlacedElement("e2", "ceilinglight", 10_000f, 0f)
        val viewport = Size(1_000f, 800f)

        val t = fitTransform(listOf(far), viewport)

        assertNear(Offset(500f, 400f), t.toScreen(Offset(far.x, far.y)))
        assertNotEquals(fitTransform(listOf(near, far), viewport), t)
    }

    @Test
    fun `an empty plan fits to the default transform`() {
        assertEquals(BoardTransform(), fitTransform(plan(), Size(1_000f, 800f)))
        assertEquals(
            BoardTransform(),
            fitTransform(plan(PlacedElement("a", "ceilinglight", 0f, 0f)), Size.Zero),
        )
    }

    @Test
    fun `culling keeps an element whose label reaches into the view`() {
        val view = visibleRect(BoardTransform(), Size(400f, 300f))
        val labelInView = PlacedElement("a", "ceilinglight", 200f, -NODE_RADIUS - 10f)
        val farAbove = PlacedElement("b", "ceilinglight", 200f, -NODE_RADIUS - 60f)

        assertEquals(Rect(0f, 0f, 400f, 300f), view)
        assertTrue(isVisible(labelInView, view))
        assertFalse(isVisible(farAbove, view))
        assertTrue(isVisible(wireCurve(Offset(-50f, 10f), Offset(500f, 10f)), view))
        assertFalse(isVisible(wireCurve(Offset(-50f, 600f), Offset(500f, 600f)), view))
    }

    // The view runs 0..600 dp and keeps a 16 dp margin, so a node must sit within 16..584.
    @Test
    fun `a node under the sheet rises just above it`() = assertEquals(
        BoardTransform(offset = Offset(0f, -184f)),
        revealTransform(BoardTransform(), Offset(100f, 700f), viewTop = 0f, viewBottom = 600f),
    )

    @Test
    fun `a node in view stays where it is`() = assertNull(
        revealTransform(BoardTransform(), Offset(100f, 300f), viewTop = 0f, viewBottom = 600f),
    )

    @Test
    fun `a node above the view comes down into it`() = assertEquals(
        BoardTransform(offset = Offset(0f, 54f)),
        revealTransform(BoardTransform(), Offset(100f, 0f), viewTop = 0f, viewBottom = 600f),
    )

    @Test
    fun `the board's scale sizes the node`() = assertEquals(
        BoardTransform(offset = Offset(0f, -112f), scale = 2f),
        revealTransform(
            BoardTransform(scale = 2f),
            Offset(100f, 280f),
            viewTop = 0f,
            viewBottom = 600f,
        ),
    )

    @Test
    fun `a view too short for the node leaves the board where it is`() = assertNull(
        revealTransform(BoardTransform(), Offset(100f, 300f), viewTop = 0f, viewBottom = 60f),
    )

    @Test
    fun `closing a sheet takes the board back unless the player moved it`() {
        val start = BoardTransform()
        val shown = start.panned(Offset(0f, -300f))
        val next = shown.panned(Offset(0f, 50f))
        val moved = next.panned(Offset(40f, 0f))

        val memory = RevealMemory()
        memory.reveal(from = start, to = shown)
        assertEquals(start, memory.close(shown))
        assertNull(memory.close(shown), "nothing to go back to twice")

        // Another part tapped while the sheet is up: the way back is still the first place.
        memory.reveal(from = start, to = shown)
        memory.reveal(from = shown, to = next)
        assertEquals(start, memory.close(next))

        // The player panned in between: the board stays where they left it.
        memory.reveal(from = start, to = shown)
        assertNull(memory.close(moved))
        memory.reveal(from = moved, to = next)
        assertEquals(moved, memory.close(next))
    }
}
