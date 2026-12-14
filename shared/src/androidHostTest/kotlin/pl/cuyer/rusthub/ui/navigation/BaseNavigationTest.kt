package pl.cuyer.rusthub.ui.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import pl.cuyer.rusthub.domain.model.BaseSegment
import pl.cuyer.rusthub.presentation.navigation.ElectricityEditor
import pl.cuyer.rusthub.presentation.navigation.ElectricityPlans
import pl.cuyer.rusthub.presentation.navigation.FarmingCalculator
import pl.cuyer.rusthub.presentation.navigation.ItemList
import pl.cuyer.rusthub.presentation.navigation.ServerDetails
import pl.cuyer.rusthub.presentation.navigation.ServerList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BaseNavigationTest {

    /** A signed-in shell whose top-level stack holds [topLevel], every sub stack at its root. */
    private fun state(vararg topLevel: NavKey) = NavigationState(
        startKeyState = NavBackStack(ServerList),
        topLevelStack = NavBackStack(*topLevel),
        subStacks = topLevelNavKeys.associateWith { NavBackStack(it) },
    )

    @Test
    fun `switching segments replaces the top-level entry`() {
        val state = state(ServerList, ElectricityPlans)
        Navigator(state).switchSegment(FarmingCalculator)
        assertEquals(listOf<NavKey>(ServerList, FarmingCalculator), state.topLevelStack.toList())
    }

    @Test
    fun `Back from a segment skips the other segment`() {
        val state = state(ServerList, ElectricityPlans)
        val navigator = Navigator(state)
        navigator.switchSegment(FarmingCalculator)
        assertTrue(navigator.goBack())
        assertEquals(ServerList, state.currentTopLevelKey)
    }

    @Test
    fun `switching to the current segment changes nothing`() {
        val state = state(ServerList, ElectricityPlans)
        state.subStacks.getValue(ElectricityPlans).add(ElectricityEditor("p"))
        Navigator(state).switchSegment(ElectricityPlans)
        assertEquals(listOf<NavKey>(ServerList, ElectricityPlans), state.topLevelStack.toList())
        assertEquals(
            listOf<NavKey>(ElectricityPlans, ElectricityEditor("p")),
            state.subStacks.getValue(ElectricityPlans).toList(),
        )
    }

    @Test
    fun `a segment deeper in the stack is moved, never repeated`() {
        // Possible only across a restore that saw the flag change: a key shown twice crashes.
        val state = state(ServerList, ElectricityPlans, FarmingCalculator)
        Navigator(state).switchSegment(ElectricityPlans)
        assertEquals(listOf<NavKey>(ServerList, ElectricityPlans), state.topLevelStack.toList())
    }

    @Test
    fun `the bar shows Base in Farming's place only when enabled`() {
        assertEquals(
            listOf(
                BottomNavKey.Servers,
                BottomNavKey.Items,
                BottomNavKey.Monuments,
                BottomNavKey.Raids,
                BottomNavKey.Base,
            ),
            bottomNavItems(plannerEnabled = true),
        )
        assertEquals(
            listOf(
                BottomNavKey.Servers,
                BottomNavKey.Items,
                BottomNavKey.Monuments,
                BottomNavKey.Raids,
                BottomNavKey.Farming,
            ),
            bottomNavItems(plannerEnabled = false),
        )
    }

    @Test
    fun `both segments select Base when enabled, and Farming when disabled`() {
        assertEquals(BottomNavKey.Base, ElectricityPlans.toBottomNavKey(plannerEnabled = true))
        assertEquals(BottomNavKey.Base, FarmingCalculator.toBottomNavKey(plannerEnabled = true))
        assertEquals(BottomNavKey.Farming, ElectricityPlans.toBottomNavKey(plannerEnabled = false))
        assertEquals(BottomNavKey.Farming, FarmingCalculator.toBottomNavKey(plannerEnabled = false))
        assertEquals(BottomNavKey.Servers, ServerList.toBottomNavKey(plannerEnabled = true))
        assertEquals(
            BottomNavKey.Servers,
            ServerDetails(id = 1, name = "x").toBottomNavKey(plannerEnabled = false),
        )
    }

    @Test
    fun `every segment and tab root owns a stack`() {
        assertTrue(ElectricityPlans in topLevelNavKeys)
        assertTrue(FarmingCalculator in topLevelNavKeys)
        assertTrue(ItemList in topLevelNavKeys)
        assertEquals(topLevelNavKeys.size, topLevelNavKeys.toSet().size)
    }

    @Test
    fun `each segment opens its own root`() {
        assertEquals(ElectricityPlans, BaseSegment.ELECTRICITY.rootKey())
        assertEquals(FarmingCalculator, BaseSegment.FARMING.rootKey())
    }

    @Test
    fun `the editor hides the navigation bar`() {
        assertTrue(ElectricityEditor("p").hidesNavigationBar())
        assertFalse(ElectricityPlans.hidesNavigationBar())
        assertFalse(FarmingCalculator.hidesNavigationBar())
    }
}
