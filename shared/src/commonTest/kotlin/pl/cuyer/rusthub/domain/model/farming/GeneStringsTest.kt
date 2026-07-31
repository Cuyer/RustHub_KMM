package pl.cuyer.rusthub.domain.model.farming

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GeneStringsTest {

    @Test
    fun oneGeneStringIsNotABatch() {
        val parsed = GeneStrings.parse("GGGYYY")

        assertEquals(listOf("GGGYYY"), parsed.symbols())
        assertFalse(parsed.isBatch)
    }

    @Test
    fun severalGeneStringsAreReadInOrder() {
        val parsed = GeneStrings.parse("GYWXWG;WXGYWX;GGWYXW;YXWGWY")

        assertEquals(listOf("GYWXWG", "WXGYWX", "GGWYXW", "YXWGWY"), parsed.symbols())
        assertTrue(parsed.isBatch)
        assertTrue(parsed.rejected.isEmpty())
    }

    @Test
    fun spacingAroundSeparatorsIsTolerated() {
        val parsed = GeneStrings.parse("GGGYYY; GGYYHX ;  WWXXWX  ;HHHYYY")

        assertEquals(listOf("GGGYYY", "GGYYHX", "WWXXWX", "HHHYYY"), parsed.symbols())
    }

    @Test
    fun caseIsTolerated() {
        assertEquals(listOf("GGGYYY", "GGYYHX"), GeneStrings.parse("gggyyy;GgYyHx").symbols())
    }

    @Test
    fun emptySegmentsAreSkipped() {
        assertEquals(
            listOf("GGGYYY", "GGYYHX", "HHHYYY"),
            GeneStrings.parse(";GGGYYY;;GGYYHX;;;HHHYYY;").symbols(),
        )
    }

    /**
     * Whitespace is stripped inside a segment so a genome written out spaced
     * still reads as one — which is why a space cannot itself be a separator.
     */
    @Test
    fun aSpacedOutGenomeIsOneGenome() {
        assertEquals(listOf("GGGYYY", "GGYYHX"), GeneStrings.parse("G G G Y Y Y;GGYYHX").symbols())
    }

    /**
     * A list copied out of a note or a chat message arrives newline-separated.
     * Read as one segment it would be a twelve-letter run and both genomes would
     * be lost, which is the most common paste there is.
     */
    @Test
    fun newlinesAndCommasSeparateToo() {
        assertEquals(listOf("GGGYYY", "GGYYHX"), GeneStrings.parse("GGGYYY\nGGYYHX").symbols())
        assertEquals(listOf("GGGYYY", "GGYYHX"), GeneStrings.parse("GGGYYY, GGYYHX").symbols())
        assertTrue(GeneStrings.parse("GGGYYY\nGGYYHX").isBatch)
    }

    /**
     * Duplicates are kept, not folded. Three copies of a genome is the player
     * saying they hold three, and that count is what lets the solver plant two
     * of a kind against a `W` or `X`.
     */
    @Test
    fun duplicatesAreKept() {
        val parsed = GeneStrings.parse("GGGYYY;GGGYYY;GGYYHX;GGGYYY")

        assertEquals(listOf("GGGYYY", "GGGYYY", "GGYYHX", "GGGYYY"), parsed.symbols())
    }

    @Test
    fun anUnreadableSegmentIsReportedAndTheRestSurvive() {
        val parsed = GeneStrings.parse("GGGYYY;NOPE12;GGYYHX")

        assertEquals(listOf("GGGYYY", "GGYYHX"), parsed.symbols())
        assertEquals(listOf("NOPE12"), parsed.rejected)
    }

    @Test
    fun wrongLengthsAreRejected() {
        val parsed = GeneStrings.parse("GGGYY;GGGYYYY;GGGYYY")

        assertEquals(listOf("GGGYYY"), parsed.symbols())
        assertEquals(listOf("GGGYY", "GGGYYYY"), parsed.rejected)
    }

    @Test
    fun nothingUsableYieldsNothing() {
        assertTrue(GeneStrings.parse("").genomes.isEmpty())
        assertTrue(GeneStrings.parse(";;;").genomes.isEmpty())
        assertTrue(GeneStrings.parse("ABCDEF;123456").genomes.isEmpty())
        assertEquals(listOf("ABCDEF", "123456"), GeneStrings.parse("ABCDEF;123456").rejected)
    }

    /**
     * A separator anywhere means a list is being written, even one holding a
     * single genome — that is what stops a half-typed list being added out from
     * under the player on the sixth letter.
     */
    @Test
    fun aSeparatorAloneMakesItABatch() {
        val parsed = GeneStrings.parse("GGGYYY;")

        assertEquals(listOf("GGGYYY"), parsed.symbols())
        assertTrue(parsed.isBatch)
    }

    private fun ParsedGeneStrings.symbols(): List<String> = genomes.map { it.symbols }
}
