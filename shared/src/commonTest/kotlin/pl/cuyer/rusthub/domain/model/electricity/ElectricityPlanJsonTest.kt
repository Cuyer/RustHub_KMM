package pl.cuyer.rusthub.domain.model.electricity

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ElectricityPlanJsonTest {

    private val plan = ElectricityPlan(
        id = "plan-1",
        name = "Garden",
        createdAtMs = 1L,
        updatedAtMs = 2L,
        startHour = 6.5,
        elements = listOf(
            PlacedElement(
                id = "e1",
                shortName = "electric.battery.rechargable.large",
                x = 10f,
                y = 20f,
                settings = ElementSettings(label = "Main", startLevelPercent = 80),
            ),
            PlacedElement(
                id = "e2",
                shortName = "waterpump",
                x = 30f,
                y = 40f,
                settings = ElementSettings(waterSource = WaterSource.SALT, switchedOn = true),
            ),
        ),
        wires = listOf(
            Wire(
                id = "w1",
                fromElementId = "e1",
                fromPort = "Power Out",
                toElementId = "e2",
                toPort = "Power In",
                kind = IoKind.ELECTRIC,
                color = WireColor.RED,
            ),
        ),
    )

    @Test
    fun `round trips through json`() {
        val json = ElectricityPlanJson.encodeToString(ElectricityPlan.serializer(), plan)

        assertEquals(plan, ElectricityPlanJson.decodeFromString(ElectricityPlan.serializer(), json))
    }

    @Test
    fun `ignores unknown fields`() {
        val decoded = ElectricityPlanJson.decodeFromString(
            ElectricityPlan.serializer(),
            """{"id":"p","name":"n","createdAtMs":0,"updatedAtMs":0,"extra":1}""",
        )

        assertTrue(decoded.elements.isEmpty())
        assertEquals(12.0, decoded.startHour)
    }

    @Test
    fun `schema version is always written`() {
        val json = ElectricityPlanJson.encodeToString(ElectricityPlan.serializer(), plan)

        // Even at its default value, so a reader never has to guess.
        assertTrue(""""schemaVersion":${ElectricityPlan.BASE_SCHEMA}""" in json)
    }

    @Test
    fun `newer schema is not supported`() {
        assertTrue(plan.isSupportedVersion)
        assertFalse(
            plan.copy(schemaVersion = ElectricityPlan.CURRENT_SCHEMA + 1).isSupportedVersion,
        )
    }
}
