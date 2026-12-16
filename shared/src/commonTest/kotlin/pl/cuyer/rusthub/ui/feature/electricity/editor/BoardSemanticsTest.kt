package pl.cuyer.rusthub.ui.feature.electricity.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableMap
import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import pl.cuyer.rusthub.domain.model.electricity.PlacedElement
import pl.cuyer.rusthub.domain.model.electricity.PlanProblem
import pl.cuyer.rusthub.domain.model.electricity.PlanProblemType
import pl.cuyer.rusthub.domain.model.electricity.PlanReadings
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.SimulationClock
import pl.cuyer.rusthub.domain.model.electricity.SimulationSnapshot
import pl.cuyer.rusthub.presentation.features.electricity.editor.EditorStatus
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorState
import pl.cuyer.rusthub.presentation.features.electricity.editor.PortRef
import pl.cuyer.rusthub.presentation.features.electricity.editor.SimulationUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardSemanticsTest {

    private val catalog: Map<String, ElectricityComponent> = CatalogFixtures.all

    private val source = PlacedElement("s", "test.source", 0f, 0f)
    private val consumer = PlacedElement("c", "test.consumer", 200f, 0f)
    private val unknown = PlacedElement("u", "gone.item", 100f, 150f)
    private val far = PlacedElement("f", "test.consumer", 2_000f, 2_000f)

    private val plan = ElectricityPlan(
        id = "p",
        name = "Plan",
        createdAtMs = 0,
        updatedAtMs = 0,
        elements = listOf(source, consumer, unknown, far),
        wires = emptyList(),
    )

    private val visible = Rect(left = -100f, top = -100f, right = 400f, bottom = 300f)

    private fun state(
        wireMode: Boolean = false,
        problems: List<PlanProblem> = emptyList(),
    ) = ElectricityEditorState(
        status = EditorStatus.READY,
        plan = plan,
        catalog = catalog.toImmutableMap(),
        wireMode = wireMode,
        readings = PlanReadings(
            snapshot = SimulationSnapshot(
                gameSeconds = 2.0,
                hourOfDay = 12.0,
                raining = false,
                elements = emptyMap(),
                wires = emptyMap(),
            ),
            problems = problems,
        ),
    )

    @Test
    fun `every visible element gets one target and hidden ones none`() {
        val targets = semanticTargets(state(), visible)

        // The unknown element still gets one: it can be selected and deleted.
        assertEquals(listOf("s", "c", "u"), targets.map { it.elementId })
        assertTrue(targets.all { it.port == null })
        assertEquals(Offset(200f, 0f), targets[1].center)
        assertEquals(NODE_RADIUS, targets[1].radius)
        assertEquals(targets.size, targets.map { it.key }.toSet().size)
    }

    @Test
    fun `wire mode adds a target for each port of a visible element`() {
        val targets = semanticTargets(state(wireMode = true), visible)

        val expected = listOf(source, consumer).flatMap { element ->
            val component = catalog.getValue(element.shortName)
            component.ports.map { port ->
                PortRef(element.id, port.name) to portPosition(element, component, port)
            }
        }
        val ports = targets.mapNotNull { target -> target.port?.let { it to target.center } }
        assertEquals(expected.toSet(), ports.toSet())
        assertEquals(expected.size, ports.size)
        // Still one target per element, and none for the far one or the unknown one's ports.
        assertEquals(listOf("s", "c", "u"), targets.filter { it.port == null }.map { it.elementId })
        assertTrue(targets.none { it.elementId == "f" })
        assertEquals(targets.size, targets.map { it.key }.toSet().size)
    }

    @Test
    fun `a tappable part offers its action to screen readers while simulating`() {
        val simulating = state().copy(
            simulation = SimulationUiState(
                clock = SimulationClock(0.0, 12.0, day = 1, night = false),
                actionKinds = persistentMapOf("s" to PlayerActionKind.TOGGLE),
            ),
        )

        val targets = semanticTargets(simulating, visible)

        assertEquals(PlayerActionKind.TOGGLE, targets.single { it.elementId == "s" }.action)
        assertNull(targets.single { it.elementId == "c" }.action)
    }

    @Test
    fun `no part offers an action in edit mode`() {
        assertTrue(semanticTargets(state(wireMode = true), visible).all { it.action == null })
    }

    @Test
    fun `a target carries its element's problems`() {
        val problems = listOf(
            PlanProblem(PlanProblemType.INPUT_UNCONNECTED, elementId = "c"),
            PlanProblem(PlanProblemType.INVALID_WIRE, wireId = "w9"),
            PlanProblem(PlanProblemType.UNDERPOWERED, elementId = "c"),
            PlanProblem(PlanProblemType.UNKNOWN_ELEMENT, elementId = "u"),
        )

        val targets = semanticTargets(state(problems = problems), visible)
            .associateBy { it.elementId }

        assertEquals(
            listOf(PlanProblemType.INPUT_UNCONNECTED, PlanProblemType.UNDERPOWERED),
            targets.getValue("c").problems,
        )
        assertEquals(listOf(PlanProblemType.UNKNOWN_ELEMENT), targets.getValue("u").problems)
        assertEquals(emptyList(), targets.getValue("s").problems)
    }
}
