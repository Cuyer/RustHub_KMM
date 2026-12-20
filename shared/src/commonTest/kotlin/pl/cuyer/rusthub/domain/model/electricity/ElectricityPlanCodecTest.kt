package pl.cuyer.rusthub.domain.model.electricity

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
        val newer = ElectricityPlan.CURRENT_SCHEMA + 1
        assertEquals(
            PlanDecodeResult.NewerSchema(newer),
            decode("""{"schemaVersion":$newer,"elements":"from the future"}"""),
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

    private fun planOf(
        elements: List<PlacedElement>,
        wires: List<Wire> = emptyList(),
    ) = ElectricityPlan(
        id = "p",
        name = "N",
        createdAtMs = 1,
        updatedAtMs = 2,
        elements = elements,
        wires = wires,
    )

    @Test
    fun `a plan without industrial content encodes as schema 1`() {
        val json = ElectricityPlanCodec.encode(
            planOf(listOf(PlacedElement("e1", "ceilinglight", 0f, 0f))),
        )
        assertTrue(json.contains("\"schemaVersion\":1"), json)
    }

    @Test
    fun `a conveyor makes a plan schema 2`() {
        val json = ElectricityPlanCodec.encode(
            planOf(listOf(PlacedElement("e1", IndustrialParts.CONVEYOR, 0f, 0f))),
        )
        assertTrue(json.contains("\"schemaVersion\":2"), json)
    }

    @Test
    fun `a pipe makes a plan schema 2`() {
        val json = ElectricityPlanCodec.encode(
            planOf(
                elements = listOf(PlacedElement("e1", "ceilinglight", 0f, 0f)),
                wires = listOf(Wire("w1", "e1", "Out", "e2", "In", IoKind.INDUSTRIAL)),
            ),
        )
        assertTrue(json.contains("\"schemaVersion\":2"), json)
    }

    @Test
    fun `start contents make a plan schema 2`() {
        val json = ElectricityPlanCodec.encode(
            planOf(
                listOf(
                    PlacedElement(
                        "e1",
                        "ceilinglight",
                        0f,
                        0f,
                        ElementSettings(contents = listOf(SlotStack(0, "wood", 10))),
                    ),
                ),
            ),
        )
        assertTrue(json.contains("\"schemaVersion\":2"), json)
    }

    @Test
    fun `a plan whose industrial parts were removed encodes as schema 1`() {
        val stored = """{"id":"p","name":"N","schemaVersion":2,"createdAtMs":1,""" +
            """"updatedAtMs":2,"elements":[""" +
            """{"id":"e1","shortName":"industrial.conveyor","x":0,"y":0},""" +
            """{"id":"e2","shortName":"box.wooden.large","x":200,"y":0},""" +
            """{"id":"e3","shortName":"ceilinglight","x":0,"y":200}],""" +
            """"wires":[{"id":"w1","fromElementId":"e1","fromPort":"Industrial Out",""" +
            """"toElementId":"e2","toPort":"Industrial In","kind":"INDUSTRIAL"}]}"""
        val decoded = (decode(stored) as PlanDecodeResult.Decoded).plan
        assertEquals(2, decoded.schemaVersion)

        val stripped = decoded.copy(
            elements = decoded.elements.filter { it.id == "e3" },
            wires = emptyList(),
        )

        val json = ElectricityPlanCodec.encode(stripped)
        assertTrue(json.contains("\"schemaVersion\":1"), json)
    }

    @Test
    fun `industrial settings round-trip and omit defaults`() {
        val plan = planOf(
            listOf(
                PlacedElement(
                    "e1",
                    IndustrialParts.CONVEYOR,
                    0f,
                    0f,
                    ElementSettings(
                        conveyor = ConveyorSettings(
                            ConveyorMode.EXCEPT,
                            listOf(ConveyorFilter(item = "metal.ore", maxInDestination = 1000)),
                        ),
                        contents = listOf(SlotStack(0, "wood", 1000)),
                    ),
                ),
            ),
        )

        val json = ElectricityPlanCodec.encode(plan)

        assertFalse(json.contains("\"buffer\""), json)
        assertFalse(json.contains("\"keepInSource\""), json)
        assertFalse(json.contains("\"category\""), json)
        assertEquals(PlanDecodeResult.Decoded(plan.copy(schemaVersion = 2)), decode(json))
    }

    @Test
    fun `thirty full large boxes stay under the sync cap`() {
        val boxes = (1..30).map { index ->
            PlacedElement(
                "e$index",
                "box.wooden.large",
                index * 200f,
                0f,
                ElementSettings(
                    contents = (0 until 48).map { SlotStack(it, "metal.fragments", 1000) },
                ),
            )
        }

        val bytes = ElectricityPlanCodec.encode(planOf(boxes)).encodeToByteArray().size

        assertTrue(bytes < 262_144, "$bytes bytes")
    }
}
