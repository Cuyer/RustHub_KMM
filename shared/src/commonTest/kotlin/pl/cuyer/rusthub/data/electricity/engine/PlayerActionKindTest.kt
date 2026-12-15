package pl.cuyer.rusthub.data.electricity.engine

import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.data.electricity.PlanBuilder
import pl.cuyer.rusthub.data.electricity.simOf
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind.PRESS
import pl.cuyer.rusthub.domain.model.electricity.PlayerActionKind.TOGGLE
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a tap on each part does in simulation mode (doc §10.9). */
class PlayerActionKindTest {

    @Test
    fun `switches, sensors, turrets, phones and generators toggle, buttons and targets press`() {
        val expected: Map<ElectricityComponent, PlayerActionKind?> = with(CatalogFixtures) {
            mapOf(
                electricSwitch to TOGGLE,
                smartSwitch to TOGGLE,
                fluidSwitch to TOGGLE,
                electricHbhfsensor to TOGGLE,
                electricLaserdetector to TOGGLE,
                electricPressurepad to TOGGLE,
                electricSeismicsensor to TOGGLE,
                autoturret to TOGGLE,
                samsite to TOGGLE,
                telephone to TOGGLE,
                electricFuelgeneratorSmall to TOGGLE,
                generatorBiofuel to TOGGLE,
                electricButton to PRESS,
                electricTimer to PRESS,
                targetReactive to PRESS,
                paintabletargetReactive to PRESS,
                storageMonitor to PRESS,
                ceilinglight to null,
                electricBatteryRechargableSmall to null,
            )
        }
        val plan = PlanBuilder().apply {
            expected.keys.forEachIndexed { index, item -> add(item, "e$index") }
        }.build()

        val kinds = simOf(plan).actionKinds()

        expected.keys.forEachIndexed { index, item ->
            assertEquals(expected.getValue(item), kinds["e$index"], item.shortName)
        }
        assertEquals(expected.values.count { it != null }, kinds.size)
    }
}
