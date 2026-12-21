package pl.cuyer.rusthub.ui.feature.electricity.editor

import kotlin.test.Test
import kotlin.test.assertEquals

class SheetEditsTest {

    @Test
    fun `a read-only sheet offers no edits`() {
        assertEquals(
            SheetEdits(duplicate = false, delete = false, settings = false),
            sheetEdits(editable = false, known = true),
        )
    }

    @Test
    fun `an editable sheet offers every edit, and only Delete for an unknown part`() {
        assertEquals(
            SheetEdits(duplicate = true, delete = true, settings = true),
            sheetEdits(editable = true, known = true),
        )
        assertEquals(
            SheetEdits(duplicate = false, delete = true, settings = false),
            sheetEdits(editable = true, known = false),
        )
    }
}
