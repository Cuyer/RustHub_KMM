package pl.cuyer.rusthub.domain.model.electricity

import kotlin.test.Test
import kotlin.test.assertEquals

class ElectricityRuleOverridesTest {

    @Test
    fun `reads numbers by key`() {
        assertEquals(
            mapOf(RuleKeys.FRAMES_PER_SECOND to 30.0, "water.barrel.maxStackSize" to 25_000.0),
            parseRuleOverrides(
                """{"Engine.framesPerSecond": 30, "water.barrel.maxStackSize": 25000}""",
            ),
        )
    }

    @Test
    fun `skips values that are not numbers`() {
        assertEquals(
            mapOf("f" to 2.5),
            parseRuleOverrides("""{"a":"30","b":true,"c":null,"d":{"x":1},"e":[1],"f":2.5}"""),
        )
    }

    @Test
    fun `blank or malformed text means no overrides`() {
        for (text in listOf("", "  ", "{", "[1,2]", "42", "null")) {
            assertEquals(emptyMap(), parseRuleOverrides(text), text)
        }
    }
}
