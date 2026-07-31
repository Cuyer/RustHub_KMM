package pl.cuyer.rusthub.data.farming

import pl.cuyer.rusthub.domain.model.farming.Genome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeneTextExtractorTest {

    private val extractor = GeneTextExtractor()

    @Test
    fun aBareGeneStringIsRead() {
        assertEquals(listOf("GGGYYY"), extractor.extract("GGGYYY").symbols())
    }

    @Test
    fun caseAndSurroundingSpaceAreTolerated() {
        assertEquals(listOf("GGGYYY"), extractor.extract("  gggyyy  ").symbols())
    }

    @Test
    fun severalGeneStringsInOneSentenceAreAllRead() {
        val text = "My clones: GGGYYY, GGYYHX and WWXXWX."

        assertEquals(listOf("GGGYYY", "GGYYHX", "WWXXWX"), extractor.extract(text).symbols())
    }

    @Test
    fun aNumberedListIsRead() {
        val text = "1. GGGYYY\n2. GGYYHX\n3. HHHYYY"

        assertEquals(listOf("GGGYYY", "GGYYHX", "HHHYYY"), extractor.extract(text).symbols())
    }

    @Test
    fun repeatsAreReportedOnce() {
        assertEquals(listOf("GGGYYY"), extractor.extract("GGGYYY GGGYYY").symbols())
    }

    @Test
    fun aRunOfTheWrongLengthIsIgnored() {
        assertTrue(extractor.extract("GGGYY").isEmpty())
        assertTrue(extractor.extract("GGGYYYY").isEmpty())
    }

    /**
     * Twelve valid letters could be two genomes typed together or it could be
     * noise, and nothing in the text says which — so it is skipped rather than
     * split. An invented genome silently corrupts the library and every plan
     * built on it, where a dropped one costs a retype.
     */
    @Test
    fun anOverlongRunIsSkippedRatherThanSplit() {
        assertTrue(extractor.extract("GGGYYYGGYYHX").isEmpty())
    }

    /**
     * The whole reason the alphabet is not loosened: full-page recognition
     * surfaces thousands of characters of ordinary prose.
     */
    @Test
    fun ordinaryWordsAreNotMistakenForGenes() {
        assertTrue(extractor.extract("HIGH WHY THE").isEmpty())
        assertTrue(extractor.extract("Growth Yield Hardiness").isEmpty())
        assertTrue(extractor.extract("nothing to see here").isEmpty())
    }

    @Test
    fun lettersSplitAcrossWordsAreNotJoined() {
        assertTrue(extractor.extract("GGG YYY").isEmpty())
    }

    @Test
    fun punctuationDelimitsGeneStrings() {
        assertEquals(listOf("GHWXYG", "YGHWXG"), extractor.extract("GHWXYG|YGHWXG").symbols())
    }

    @Test
    fun aWholePageYieldsEveryDistinctGenome() {
        val page = """
            Rust farm log - week 3
            Planter 1:  GGGYYY   (keeper)
            Planter 2:  GGYYHX   swap out
            Planter 3:  WWXXWX   bin it
            Spares: HHHYYY, YGHWXG, GGGYYY (dupe)
            Notes: growth is high, yield was low, nothing here should match.
        """.trimIndent()

        assertEquals(
            listOf("GGGYYY", "GGYYHX", "WWXXWX", "HHHYYY", "YGHWXG"),
            extractor.extract(page).symbols(),
        )
    }

    // --------------------------------------------- the game's own panel

    /**
     * How the plant panel actually renders it: six single letters joined by
     * dashes, with the rest of the panel's text around them. This is the form
     * the scanner meets in practice, and the one it originally could not read.
     */
    @Test
    fun theInGamePanelFormatIsRead() {
        val panel = "GENETICS  G - Y - G - W - Y - W"

        assertEquals(listOf("GYGWYW"), extractor.extract(panel).symbols())
    }

    @Test
    fun separatedLettersAreReadWhateverJoinsThem() {
        assertEquals(listOf("GYGWYW"), extractor.extract("G-Y-G-W-Y-W").symbols())
        assertEquals(listOf("GYGWYW"), extractor.extract("G · Y · G · W · Y · W").symbols())
        assertEquals(listOf("GYGWYW"), extractor.extract("G Y G W Y W").symbols())
    }

    @Test
    fun theWholePanelYieldsOnlyItsGeneRow() {
        val panel = """
            HEMP
            GENETICS G - Y - G - W - Y - W
            HEALTH 100
            AGE 5h 10m
            STAGE MATURE (0%)
            WATER INTAKE 6ml per 60 sec.
        """.trimIndent()

        assertEquals(listOf("GYGWYW"), extractor.extract(panel).symbols())
    }

    /**
     * A line break is not a separator, so two panels read one after another stay
     * two genomes instead of welding into a twelve-letter run that would be
     * thrown away as ambiguous, losing both.
     */
    @Test
    fun genomesOnSeparateLinesStaySeparate() {
        val text = "G - Y - G - W - Y - W\nH - H - H - Y - Y - Y"

        assertEquals(listOf("GYGWYW", "HHHYYY"), extractor.extract(text).symbols())
    }

    @Test
    fun aSeparatedRunOfTheWrongLengthIsRefused() {
        assertTrue(extractor.extract("G - Y - G - W - Y").isEmpty())
        assertTrue(extractor.extract("G - Y - G - W - Y - W - G").isEmpty())
    }

    @Test
    fun spacedOutProseIsNotMistakenForGenes() {
        assertTrue(extractor.extract("a b c d e f").isEmpty())
        assertTrue(extractor.extract("W A T E R  I N T A K E").isEmpty())
    }

    private fun List<Genome>.symbols(): List<String> = map { it.symbols }
}
