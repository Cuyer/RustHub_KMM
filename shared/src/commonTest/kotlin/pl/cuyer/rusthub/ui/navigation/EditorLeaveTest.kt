package pl.cuyer.rusthub.ui.navigation

import pl.cuyer.rusthub.presentation.navigation.ElectricityEditor
import pl.cuyer.rusthub.presentation.navigation.ElectricityPlans
import pl.cuyer.rusthub.presentation.navigation.FarmingCalculator
import pl.cuyer.rusthub.presentation.navigation.ServerList
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EditorLeaveTest {

    @Test
    fun `editor to the plans list is leaving`() {
        assertTrue(leftElectricityEditor(ElectricityEditor("a"), ElectricityPlans))
    }

    @Test
    fun `editor to another tab's key is leaving`() {
        assertTrue(leftElectricityEditor(ElectricityEditor("a"), ServerList))
    }

    @Test
    fun `editor to editor (a duplicate) is not leaving`() {
        assertFalse(leftElectricityEditor(ElectricityEditor("a"), ElectricityEditor("b")))
    }

    @Test
    fun `list to editor is not leaving`() {
        assertFalse(leftElectricityEditor(ElectricityPlans, ElectricityEditor("a")))
    }

    @Test
    fun `farming to farming is not leaving`() {
        assertFalse(leftElectricityEditor(FarmingCalculator, FarmingCalculator))
    }

    @Test
    fun `the first key seen is never leaving`() {
        assertFalse(leftElectricityEditor(null, ElectricityPlans))
    }
}
