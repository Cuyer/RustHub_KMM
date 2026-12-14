package pl.cuyer.rusthub.domain.model.electricity

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ElectricityPlanCodecTest {

    private val plan = ElectricityPlan(
        id = "p1",
        name = "Base",
        createdAtMs = 1,
        updatedAtMs = 2,
        elements = listOf(
            PlacedElement(
                "e1",
                "electric.andswitch",
                1f,
                2f,
                ElementSettings(waterSource = WaterSource.SALT),
            ),
        ),
        wires = listOf(
            Wire("w1", "e1", "Power Out", "e2", "Power In", IoKind.ELECTRIC, WireColor.RED),
        ),
    )

    private val encoded = ElectricityPlanCodec.encode(plan)

    private fun decode(json: String) = ElectricityPlanCodec.decode(json)

    @Test
    fun `round trips a plan`() {
        assertEquals(PlanDecodeResult.Decoded(plan), decode(encoded))
    }

    @Test
    fun `refuses a newer schema before reading the rest`() {
        assertEquals(
            PlanDecodeResult.NewerSchema(2),
            decode("""{"schemaVersion":2,"elements":"from the future"}"""),
        )
    }

    @Test
    fun `reads a plan that leaves the optional fields out`() {
        assertEquals(
            PlanDecodeResult.Decoded(
                ElectricityPlan(id = "p", name = "N", createdAtMs = 1, updatedAtMs = 2),
            ),
            decode("""{"id":"p","name":"N","schemaVersion":1,"createdAtMs":1,"updatedAtMs":2}"""),
        )
    }

    @Test
    fun `a plan without a schema version is invalid`() {
        assertEquals(
            PlanDecodeResult.Invalid,
            decode("""{"id":"p","name":"N","createdAtMs":1,"updatedAtMs":2}"""),
        )
    }

    @Test
    fun `a schema version written as text is invalid`() {
        assertEquals(
            PlanDecodeResult.Invalid,
            decode("""{"id":"p","name":"N","schemaVersion":"1","createdAtMs":1,"updatedAtMs":2}"""),
        )
    }

    @Test
    fun `a schema version below one is invalid`() {
        for (version in listOf("0", "-1", "1.5")) {
            val json = """{"id":"p","name":"N","schemaVersion":$version,"createdAtMs":1,""" +
                """"updatedAtMs":2}"""
            assertEquals(PlanDecodeResult.Invalid, decode(json), version)
        }
    }

    @Test
    fun `text that is not a plan is invalid`() {
        for (text in listOf("", "null", "[]", "{", "42", """{"schemaVersion":1}""")) {
            assertEquals(PlanDecodeResult.Invalid, decode(text), text)
        }
    }

    @Test
    fun `an unknown wire colour reads as no colour`() {
        val expected = plan.copy(wires = plan.wires.map { it.copy(color = null) })

        assertEquals(
            PlanDecodeResult.Decoded(expected),
            decode(encoded.replace("\"RED\"", "\"TEAL\"")),
        )
    }

    @Test
    fun `an unknown water source reads as none`() {
        val expected = plan.copy(
            elements = plan.elements.map { it.copy(settings = ElementSettings()) },
        )

        assertEquals(
            PlanDecodeResult.Decoded(expected),
            decode(encoded.replace("\"SALT\"", "\"BRACKISH\"")),
        )
    }

    @Test
    fun `an unknown wire kind makes the plan invalid`() {
        assertEquals(
            PlanDecodeResult.Invalid,
            decode(encoded.replace("\"ELECTRIC\"", "\"PNEUMATIC\"")),
        )
    }

    @Test
    fun `normalizeName folds whitespace and newlines`() {
        assertEquals("My base 2", ElectricityPlan.normalizeName("  My \n base\t 2 "))
    }

    @Test
    fun `normalizeName refuses a blank name`() {
        assertNull(ElectricityPlan.normalizeName(" \n "))
    }

    @Test
    fun `normalizeName caps the length`() {
        assertEquals("a".repeat(60), ElectricityPlan.normalizeName("a".repeat(70)))
    }

    @Test
    fun `normalizeName never splits an emoji at the cap`() {
        assertEquals("a".repeat(59), ElectricityPlan.normalizeName("a".repeat(59) + "🔋"))
    }
}
