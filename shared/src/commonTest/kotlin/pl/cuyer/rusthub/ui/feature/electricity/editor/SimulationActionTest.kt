package pl.cuyer.rusthub.ui.feature.electricity.editor

import kotlinx.collections.immutable.persistentMapOf
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.SimulationClock
import pl.cuyer.rusthub.presentation.features.electricity.editor.EditorSelection
import pl.cuyer.rusthub.presentation.features.electricity.editor.ElectricityEditorAction
import pl.cuyer.rusthub.presentation.features.electricity.editor.PortRef
import pl.cuyer.rusthub.presentation.features.electricity.editor.SimulationUiState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SimulationActionTest {

    private val simulation = SimulationUiState(
        clock = SimulationClock(0.0, 12.0, day = 1, night = false),
        actionKinds = persistentMapOf("switch" to PlayerActionKind.TOGGLE),
    )

    private fun select(id: String) = BoardOutcome.Select(EditorSelection.Element(id))

    @Test
    fun `a tap on a part that takes an action acts on it`() {
        assertEquals(
            ElectricityEditorAction.PlayerTap("switch"),
            simulationAction(select("switch"), simulation),
        )
    }

    @Test
    fun `a tap on any other part, a wire or bare board does nothing`() {
        assertNull(simulationAction(select("lamp"), simulation))
        assertNull(
            simulationAction(BoardOutcome.Select(EditorSelection.Wire("w")), simulation),
        )
        assertNull(simulationAction(BoardOutcome.Select(EditorSelection.None), simulation))
    }

    @Test
    fun `a move is still a move, and no edit gets through`() {
        val move = ElectricityEditorAction.MoveElement("lamp", 10f, 20f)
        assertEquals(move, simulationAction(BoardOutcome.Act(move), simulation))
        val connect = ElectricityEditorAction.Connect(PortRef("a", "Out"), PortRef("b", "In"))
        assertNull(simulationAction(BoardOutcome.Act(connect), simulation))
    }
}
