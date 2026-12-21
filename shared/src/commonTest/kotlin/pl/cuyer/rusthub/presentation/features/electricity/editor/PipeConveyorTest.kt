package pl.cuyer.rusthub.presentation.features.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.Wire
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PipeConveyorTest {

    private fun element(id: String, shortName: String) = PlacedElement(id, shortName, 0f, 0f)

    private fun pipe(id: String, from: String, out: String, to: String, input: String) =
        Wire(id, from, out, to, input, IoKind.INDUSTRIAL)

    /** box a → cv → splitter → furnaces f1 and f2; box z piped to nothing that moves. */
    private val plan = ElectricityPlan(
        id = "p",
        name = "p",
        createdAtMs = 0,
        updatedAtMs = 0,
        elements = listOf(
            element("a", "box.wooden"),
            element("cv", "industrial.conveyor"),
            element("sp", "industrial.splitter"),
            element("f1", "furnace"),
            element("f2", "furnace"),
            element("z", "box.wooden"),
            element("y", "box.wooden"),
            element("b1", "box.wooden"),
            element("b2", "box.wooden"),
            element("cv2", "industrial.conveyor"),
        ),
        wires = listOf(
            pipe("w1", "a", "Industrial Out", "cv", "Industrial Input"),
            pipe("w2", "cv", "Industrial Output", "sp", "Industrial In"),
            pipe("w3", "sp", "Industrial Out 1", "f1", "Industrial In"),
            pipe("w4", "sp", "Industrial Out 2", "f2", "Industrial In"),
            pipe("w5", "z", "Industrial Out", "y", "Industrial In"),
            pipe("w6", "b1", "Industrial Out", "b2", "Industrial In"),
            pipe("w7", "b2", "Industrial Out", "cv2", "Industrial Input"),
        ),
    )

    @Test
    fun `a pipe names the filter of the nearest conveyor upstream`() {
        assertEquals("cv", pipeConveyor(plan, "w3"))
        assertEquals("cv", pipeConveyor(plan, "w2"))
        // Upstream of the conveyor: the conveyor that pulls through it.
        assertEquals("cv", pipeConveyor(plan, "w1"))
        assertNull(pipeConveyor(plan, "w5"))
    }

    @Test
    fun `a pipe between chained boxes names the conveyor that pulls through them`() {
        assertEquals("cv2", pipeConveyor(plan, "w6"))
    }
}
