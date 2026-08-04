package pl.cuyer.rusthub.data.farming

import pl.cuyer.rusthub.domain.model.farming.DonorPlacement
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneticsRules
import pl.cuyer.rusthub.domain.model.farming.Genome
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * A round is one walk, not six rolls.
 *
 * `GrowableGenetics` builds the neighbour list once and reuses it for every
 * slot, so all six are decided by a single ordering. [WalkOrderOutcomes] is the
 * distribution that follows from that, and these tests pin it against the only
 * thing worth pinning it against: brute force over every arrangement of the
 * donors, replayed through a separate transcription of the game's loop.
 *
 * That matters more here than usual, because the fast path is two non-obvious
 * reductions — only each donor's last copy counts, and donors carrying no
 * contested gene drop out of the draw entirely. Either one being subtly wrong
 * would show up as plausible odds rather than as a failure.
 */
class WalkOrderOutcomesTest {

    private val rules = GeneticsRules.Default
    private val solver = CrossbreedSolver()
    private val walkOrders = WalkOrderOutcomes()

    // --------------------------------------------------- the cases that bit us

    /**
     * The arrangement that exposed the bug. Four donors, every slot tied between
     * `G` and `Y`, and all four carrying the same gene in all six slots — so the
     * round comes out `GGGGGG` or `YYYYYY` and there is no third possibility.
     *
     * Read slot by slot it looks like 64 equally likely genomes, which is what
     * had the planner quoting 23% and an hour for a `4G/2Y` target that no
     * planting of these donors can ever produce.
     */
    @Test
    fun correlatedSlotsCannotProduceAMixture() {
        val outcomes = assertNotNull(outcomesFor(listOf("GGGGGG" to 2, "YYYYYY" to 2)))

        assertEquals(
            setOf("GGGGGG", "YYYYYY"),
            outcomes.chances.keys.mapTo(mutableSetOf()) { it.symbols },
        )
        outcomes.chances.forEach { (genome, chance) ->
            assertClose(0.5, chance, "chance of ${genome.symbols}")
        }
        // The whole point: the target the slot-by-slot reading priced at 23%.
        assertEquals(
            0.0,
            outcomes.chanceOf { it.composition[Gene.GROWTH.ordinal] >= 4 &&
                it.composition[Gene.YIELD.ordinal] >= 2 },
        )
    }

    /** The same shape one step subtler — two mixed clones, still only two results. */
    @Test
    fun twoMixedClonesStillProduceOnlyThemselves() {
        val outcomes = assertNotNull(outcomesFor(listOf("GGGYYY" to 2, "YYYGGG" to 2)))

        assertEquals(
            setOf("GGGYYY", "YYYGGG"),
            outcomes.chances.keys.mapTo(mutableSetOf()) { it.symbols },
        )
        // Four yield is out of reach: both results carry exactly three.
        assertEquals(0.0, outcomes.chanceOf { it.composition[Gene.YIELD.ordinal] >= 4 })
    }

    /** More copies means the last word more often, which is not a uniform draw. */
    @Test
    fun copiesWeightTheDraw() {
        val outcomes = assertNotNull(outcomesFor(listOf("GGGGGG" to 3, "YYYYYY" to 3)))
        assertClose(0.5, assertNotNull(chanceOf(outcomes, "GGGGGG")), "even copies")

        // `YYYYYY` needs two copies to tie at all, and with three of one clone
        // against two of the other the majority finishes last more often — which
        // is the clone that *loses*, because finishing last means getting there
        // second.
        val lopsided = assertNotNull(outcomesFor(listOf("GGGGGG" to 3, "YYYYYY" to 2)))
        val growth = assertNotNull(chanceOf(lopsided, "GGGGGG"))
        assertTrue(growth > 0.5, "expected the two-copy clone to finish last less often, got $growth")
    }

    // ------------------------------------------------------------- brute force

    /**
     * Every arrangement in a spread of shapes, checked against walking all
     * permutations of the donors through a transcription of the game's loop.
     *
     * Deliberately includes repeated clones, a `W`/`X` carrier, and donors that
     * contest nothing — the three things the reductions are allowed to exploit.
     */
    @Test
    fun theDistributionMatchesEveryPermutation() {
        val shapes = listOf(
            listOf("GGGGGG" to 2, "YYYYYY" to 2),
            listOf("GGGYYY" to 2, "YYYGGG" to 2),
            listOf("GGGYYY" to 2, "YYYGGG" to 2, "HHHHHH" to 2),
            listOf("GYHGYH" to 2, "HGYHGY" to 2, "YHGYHG" to 2),
            listOf("GGGGGG" to 3, "YYYYYY" to 2, "HHHHHH" to 1),
            listOf("GYWGHY" to 2, "YGGWXH" to 2, "HYGYWG" to 2),
            listOf("GGGYYY" to 1, "YYYGGG" to 1, "GYGYGY" to 1, "YGYGYG" to 1),
            listOf("WWWWWW" to 2, "XXXXXX" to 2, "GGGGGG" to 1),
        )

        shapes.forEach { shape ->
            val outcomes = outcomesFor(shape) ?: return@forEach
            val expected = bruteForce(shape)

            assertEquals(
                expected.keys,
                outcomes.chances.keys.mapTo(mutableSetOf()) { it.symbols },
                "reachable genomes for $shape",
            )
            outcomes.chances.forEach { (genome, chance) ->
                assertClose(
                    assertNotNull(expected[genome.symbols]),
                    chance,
                    "chance of ${genome.symbols} for $shape",
                )
            }
            assertClose(1.0, outcomes.chances.values.sum(), "total for $shape")
        }
    }

    // ------------------------------------------------------------- fixtures

    private fun outcomesFor(shape: List<Pair<String, Int>>): RoundOutcomes? {
        val donors = shape.map { (symbols, count) -> DonorPlacement(genome(symbols), count) }
        val plants = donors.flatMap { placement -> List(placement.count) { placement.genome } }
        val outcome = solver.crossbreed(plants, null)
        return walkOrders.of(donors, outcome)
    }

    private fun chanceOf(outcomes: RoundOutcomes, symbols: String): Double? =
        outcomes.chances.entries.firstOrNull { it.key.symbols == symbols }?.value

    /** Every ordering of the donors, replayed and tallied. The slow, obvious way. */
    private fun bruteForce(shape: List<Pair<String, Int>>): Map<String, Double> {
        val plants = shape.flatMap { (symbols, count) -> List(count) { genome(symbols) } }
        val outcome = solver.crossbreed(plants, null)
        val fixed = (0 until Gene.SLOTS).map { slot ->
            outcome.slots[slot].candidates.singleOrNull()
        }

        val tally = HashMap<String, Int>()
        var total = 0
        permutations(plants).forEach { order ->
            val produced = (0 until Gene.SLOTS).map { slot ->
                fixed[slot] ?: dominantGene(order.map { it.genes[slot] })
            }
            val symbols = produced.joinToString("") { it.symbol.toString() }
            tally[symbols] = (tally[symbols] ?: 0) + 1
            total++
        }
        return tally.mapValues { (_, count) -> count.toDouble() / total }
    }

    /**
     * `GrowableGenetics.GetDominantGeneWeighting`, transcribed — a running tally
     * per gene, a running best, and a strict `>` so a level score leaves the
     * incumbent standing.
     */
    private fun dominantGene(genes: List<Gene>): Gene {
        val weights = mutableMapOf<Gene, Int>()
        var dominantWeight = 0
        var dominant = genes.first()
        genes.forEach { gene ->
            val total = weights.getOrElse(gene) { 0 } + rules.weightOf(gene)
            weights[gene] = total
            if (total > dominantWeight) {
                dominantWeight = total
                dominant = gene
            }
        }
        return dominant
    }

    private fun <T> permutations(items: List<T>): List<List<T>> {
        if (items.size <= 1) return listOf(items)
        return items.indices.flatMap { index ->
            val rest = items.toMutableList().apply { removeAt(index) }
            permutations(rest).map { listOf(items[index]) + it }
        }
    }

    private fun assertClose(expected: Double, actual: Double, what: String) {
        assertTrue(
            abs(expected - actual) < 1e-9,
            "$what: expected $expected but was $actual",
        )
    }

    private fun genome(raw: String): Genome =
        Genome.parseOrNull(raw) ?: error("Not a genome: $raw")
}
