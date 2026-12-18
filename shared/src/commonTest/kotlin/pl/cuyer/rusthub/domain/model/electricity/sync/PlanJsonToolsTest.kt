package pl.cuyer.rusthub.domain.model.electricity.sync

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlanJsonToolsTest {
    @Test
    fun canonicalFormDropsWhitespaceAndKeepsKeyOrderAndNumbers() {
        assertEquals("""{"b":1,"a":12.0}""", canonicalPlanJson("{ \"b\": 1,\n \"a\": 12.0 }"))
    }

    @Test
    fun canonicalFormRefusesAnythingButAnObject() {
        assertNull(canonicalPlanJson("[]"))
        assertNull(canonicalPlanJson("1"))
        assertNull(canonicalPlanJson("oops"))
    }

    @Test
    fun hashIsStableAndSixteenHexCharacters() {
        assertEquals(planHash("{}"), planHash("{}"))
        assertTrue(Regex("[0-9a-f]{16}").matches(planHash("{}")), planHash("{}"))
        // FNV-1a 64 of the empty input is its offset basis.
        assertEquals("cbf29ce484222325", planHash(""))
    }

    @Test
    fun hashDiffersForDifferentPlans() {
        assertNotEquals(planHash("""{"name":"a"}"""), planHash("""{"name":"b"}"""))
    }

    @Test
    fun headerReadsAPlanFromANewerSchema() {
        assertEquals(
            PlanHeader(name = "X", updatedAtMs = 0, elementCount = 2),
            planHeaderOf("""{"schemaVersion":99,"name":"X","elements":[{},{}]}"""),
        )
        assertEquals(
            PlanHeader(name = "Y", updatedAtMs = 7, elementCount = 0),
            planHeaderOf("""{"name":"Y","updatedAtMs":7}"""),
        )
        assertNull(planHeaderOf("[]"))
        assertNull(planHeaderOf("""{"elements":[]}"""))
    }

    @Test
    fun idAndNameAreReplacedAndNothingElse() {
        assertEquals(
            """{"id":"new","name":"Copy","elements":[1],"x":{"y":2}}""",
            withIdAndName("""{"id":"old","name":"Base","elements":[1],"x":{"y":2}}""", "new", "Copy"),
        )
        assertNull(withIdAndName("[]", "new", "Copy"))
    }

    @Test
    fun aLongNameKeepsTheWholeConflictSuffix() {
        val name = conflictCopyName("x".repeat(60)) { "$it (conflict)" }

        assertTrue(name.length <= 60, name)
        assertTrue(name.endsWith(" (conflict)"), name)
        assertEquals("Base (conflict)", conflictCopyName("Base") { "$it (conflict)" })
    }

    @Test
    fun aConflictNameNeverSplitsAnEmoji() {
        val name = conflictCopyName("🔌".repeat(30)) { "$it (conflict)" }

        assertTrue(name.length <= 60, name)
        val base = name.removeSuffix(" (conflict)")
        assertTrue(base.isNotEmpty())
        assertTrue(!base.last().isHighSurrogate(), name)
    }
}
