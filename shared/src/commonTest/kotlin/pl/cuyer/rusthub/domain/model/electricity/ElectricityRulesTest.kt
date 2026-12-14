package pl.cuyer.rusthub.domain.model.electricity

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ElectricityRulesTest {

    @Test
    fun `override replaces a known key`() {
        val rules = ElectricityRules.Default
            .withOverrides(mapOf(RuleKeys.FRAMES_PER_SECOND to 5.0))

        assertEquals(5.0, rules.param(RuleKeys.FRAMES_PER_SECOND))
    }

    @Test
    fun `override drops a negative value`() {
        val rules = ElectricityRules.Default
            .withOverrides(mapOf(RuleKeys.FRAMES_PER_SECOND to -1.0))

        assertEquals(60.0, rules.param(RuleKeys.FRAMES_PER_SECOND))
    }

    @Test
    fun `override drops zero for a key the engine divides or repeats by`() {
        val rules = ElectricityRules.Default.withOverrides(
            mapOf(
                RuleKeys.FRAMES_PER_SECOND to 0.0,
                RuleKeys.TIMER_ADVANCE_SECONDS to 0.0,
                RuleKeys.BATTERY_INPUT_HISTORY_SIZE to 0.0,
                "water.purifier.freshWaterRatio" to 0.0,
            ),
        )

        assertEquals(60.0, rules.param(RuleKeys.FRAMES_PER_SECOND))
        assertEquals(0.1, rules.param(RuleKeys.TIMER_ADVANCE_SECONDS))
        assertEquals(5.0, rules.param(RuleKeys.BATTERY_INPUT_HISTORY_SIZE))
        assertEquals(4.0, rules.param("water.purifier.freshWaterRatio"))
    }

    @Test
    fun `override accepts zero for a flag the game sets`() {
        val rules = ElectricityRules.Default
            .withOverrides(mapOf("water.barrel.autofillOutputs" to 0.0))

        assertEquals(0.0, rules.param("water.barrel.autofillOutputs"))
    }

    @Test
    fun `override accepts zero for a delay, a jitter and a minimum`() {
        val rules = ElectricityRules.Default.withOverrides(
            mapOf(
                RuleKeys.ROOT_START_DELAY_SECONDS to 0.0,
                RuleKeys.SOLAR_SUN_UPDATE_JITTER_SECONDS to 0.0,
                RuleKeys.BATTERY_OUTPUT_MINIMUM_CHARGE to 0.0,
            ),
        )

        assertEquals(0.0, rules.param(RuleKeys.ROOT_START_DELAY_SECONDS))
        assertEquals(0.0, rules.param(RuleKeys.SOLAR_SUN_UPDATE_JITTER_SECONDS))
        assertEquals(0.0, rules.param(RuleKeys.BATTERY_OUTPUT_MINIMUM_CHARGE))
    }

    @Test
    fun `override accepts a positive value where the game value is zero`() {
        val rules = ElectricityRules.Default
            .withOverrides(mapOf(RuleKeys.WATER_CONTAINERS_LEAVE_WATER_BEHIND to 1.0))

        assertEquals(1.0, rules.param(RuleKeys.WATER_CONTAINERS_LEAVE_WATER_BEHIND))
    }

    @Test
    fun `override drops an unknown key`() {
        val rules = ElectricityRules.Default.withOverrides(mapOf("Nope.x" to 1.0))

        assertEquals(ElectricityRules.Default.params, rules.params)
    }

    @Test
    fun `override drops a value that is not finite`() {
        val rules = ElectricityRules.Default.withOverrides(
            mapOf(
                RuleKeys.FRAMES_PER_SECOND to Double.NaN,
                RuleKeys.DAY_SECONDS to Double.POSITIVE_INFINITY,
            ),
        )

        assertEquals(ElectricityRules.Default.params, rules.params)
    }

    @Test
    fun `missing key names itself`() {
        val error = assertFailsWith<IllegalStateException> {
            ElectricityRules(emptyMap()).param("A.b")
        }

        assertTrue(error.message.orEmpty().contains("A.b"))
    }

    @Test
    fun `default rules carry the documented core values`() {
        val rules = ElectricityRules.Default

        assertEquals(60.0, rules.param(RuleKeys.FRAMES_PER_SECOND))
        assertEquals(0.1, rules.param(RuleKeys.RESPONSE_TIME_SECONDS))
        assertEquals(1.0, rules.param(RuleKeys.ROOT_START_DELAY_SECONDS))
        assertEquals(5.0, rules.param(RuleKeys.FLICKER_CHANGES))
        assertEquals(1.0, rules.param(RuleKeys.FLICKER_WINDOW_SECONDS))
        assertEquals(2700.0, rules.param(RuleKeys.DAY_SECONDS))
        assertEquals(900.0, rules.param(RuleKeys.NIGHT_SECONDS))
        assertEquals(6.0, rules.param(RuleKeys.SUNRISE_HOUR))
        assertEquals(18.0, rules.param(RuleKeys.SUNSET_HOUR))
    }
}
