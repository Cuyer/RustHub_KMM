package pl.cuyer.rusthub.presentation.navigation

import kotlin.test.Test
import kotlin.test.assertEquals

class ElectricityDestinationsTest {

    @Test
    fun `planner screens have their own analytics names`() {
        assertEquals("ElectricityPlans", ElectricityPlans.toAnalyticsScreenName())
        assertEquals("ElectricityEditor", ElectricityEditor("x").toAnalyticsScreenName())
        assertEquals("FarmingCalculator", FarmingCalculator.toAnalyticsScreenName())
    }
}
