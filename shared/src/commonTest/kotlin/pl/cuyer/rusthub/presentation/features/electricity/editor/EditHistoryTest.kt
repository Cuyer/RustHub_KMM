package pl.cuyer.rusthub.presentation.features.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.ElectricityPlan
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EditHistoryTest {

    private fun plan(name: String) =
        ElectricityPlan(id = "p", name = name, createdAtMs = 0, updatedAtMs = 0)

    @Test
    fun `undo returns the plan before the last edit and redo brings it back`() {
        val history = EditHistory().record(plan("a"))

        val (afterUndo, undone) = history.undo(current = plan("b"))!!
        val (afterRedo, redone) = afterUndo.redo(current = undone)!!

        assertEquals(plan("a"), undone)
        assertEquals(plan("b"), redone)
        assertTrue(afterRedo.canUndo)
        assertFalse(afterRedo.canRedo)
    }

    @Test
    fun `a new edit clears redo`() {
        val (undone, _) = EditHistory().record(plan("a")).undo(current = plan("b"))!!

        val edited = undone.record(plan("a"))

        assertFalse(edited.canRedo)
        assertNull(edited.redo(current = plan("c")))
    }

    @Test
    fun `history keeps at most capacity steps, dropping the oldest`() {
        var history = EditHistory(capacity = 3)
        listOf("a", "b", "c", "d", "e").forEach { history = history.record(plan(it)) }

        assertEquals(listOf("c", "d", "e"), history.past.map { it.name })
    }

    @Test
    fun `undo with no past is null`() {
        assertNull(EditHistory().undo(current = plan("a")))
        assertFalse(EditHistory().canUndo)
    }
}
