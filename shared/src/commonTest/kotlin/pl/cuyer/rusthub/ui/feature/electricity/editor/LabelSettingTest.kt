package pl.cuyer.rusthub.ui.feature.electricity.editor

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LabelSettingTest {

    @Test
    fun `a part without a label shows the add button`() =
        assertFalse(showsLabelField(label = null, editing = false))

    @Test
    fun `a blank label shows the add button`() =
        assertFalse(showsLabelField(label = "  ", editing = false))

    @Test
    fun `a labelled part shows the field`() =
        assertTrue(showsLabelField(label = "Kitchen", editing = false))

    @Test
    fun `tapping add shows the field`() =
        assertTrue(showsLabelField(label = null, editing = true))
}
