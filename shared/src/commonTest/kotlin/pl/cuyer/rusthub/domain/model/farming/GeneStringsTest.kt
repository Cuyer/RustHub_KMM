package pl.cuyer.rusthub.domain.model.farming

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeneStringsTest {

    @Test
    fun oneGeneStringIsRead() {
        assertEquals(listOf("GGGYYY"), GeneStrings.parse("GGGYYY").symbols())
    }

    @Test
    fun severalGeneStringsAreReadInOrder() {
        val parsed = GeneStrings.parse("GYWXWG;WXGYWX;GGWYXW;YXWGWY")

        assertEquals(listOf("GYWXWG", "WXGYWX", "GGWYXW", "YXWGWY"), parsed.symbols())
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

    @Test
    fun aTrailingSeparatorIsHarmless() {
        assertEquals(listOf("GGGYYY"), GeneStrings.parse("GGGYYY;").symbols())
    }

    private fun ParsedGeneStrings.symbols(): List<String> = genomes.map { it.symbols }
}
