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

    private fun List<Genome>.symbols(): List<String> = map { it.symbols }
}
