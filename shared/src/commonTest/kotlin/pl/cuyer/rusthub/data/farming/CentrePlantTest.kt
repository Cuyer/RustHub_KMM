package pl.cuyer.rusthub.data.farming

import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneTarget
import pl.cuyer.rusthub.domain.model.farming.GeneticsRules
import pl.cuyer.rusthub.domain.model.farming.Genome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The plant in the middle defends its own genes.
 *
 * A slot changes only when the donors **outweigh** the gene already sitting in
 * it — not when they reach a fixed threshold. The bar is therefore per slot and
 * set by the middle plant: 3 where it holds a green, 5 where it holds a red.
 *
 * ### Why the model changed, and why it is now settled
 *
 * This file used to argue the opposite, and `commit 677ef20a` deleted the centre
 * plant on the strength of `wgn.si/genetics/genetics-worker.js` — donors only, a
 * flat 0.6 bar, and `>=` rather than `>`. That was thin evidence: wgn.si, its
 * four GitHub ports and rustmeta agree with each other on every vector, but they
 * are one codebase and its transcriptions.
 *
 * It is not a judgement call any more. `Assembly-CSharp/GrowableGenetics.cs`
 * compares the neighbours' heaviest gene against
 * `growable.Properties.Genes.Weights[(int)growableGene.Type].CrossBreedingWeight`
 * — the receiving plant's own gene — under a strict `>`, and excludes that plant
 * from the tally it is compared against. Defended bar, strict comparison, one
 * gene's worth of defence. `rustbreeder.com` had it right; the flat-bar family
 * did not.
 *
 * [GeneticsRules.centreDefends] stays a flag because the *weights* are still
 * asset data rather than code, so a patch could move them —
 * [theOldFlatBarModelIsStillOneFlagAway] pins that the old model is a config
 * flip rather than a revert.
 */
class CentrePlantTest {

    private val solver = CrossbreedSolver()

    // -------------------------------------------------------------- the bar

    @Test
    fun theBarIsTheGeneAlreadyInTheSlot() {
        val rules = GeneticsRules.Default

        assertTrue(rules.centreDefends)
        Gene.beneficial.forEach { green ->
            assertEquals(rules.greenWeight, rules.barFor(green))
        }
        assertEquals(rules.redWeight, rules.barFor(Gene.WATER))
        assertEquals(rules.redWeight, rules.barFor(Gene.EMPTY))
    }

    /**
     * The headline consequence, and the one that reverses the old model: a
     * single donor takes nothing from anybody. One green weighs 3, which ties a
     * green slot and loses to a red one.
     */
    @Test
    fun aSingleDonorTakesNothing() {
        LETTERS.forEach { donor ->
            LETTERS.forEach { held ->
                val centre = genome(held.repeat(Gene.SLOTS))
                val outcome = solver.crossbreed(listOf(genome(donor.repeat(Gene.SLOTS))), centre)

                val expected = if (donor == held) {
                    centre.symbols
                } else if (WEIGHT.getValue(donor) > WEIGHT.getValue(held)) {
                    donor.repeat(Gene.SLOTS)
                } else {
                    centre.symbols
                }
                assertEquals(expected, outcome.display, "$donor donor against a $held slot")
            }
        }
    }

    @Test
    fun twoOfAKindTakeAnySlot() {
        LETTERS.forEach { held ->
            val outcome = solver.crossbreed(
                listOf(genome("GGGGGG"), genome("GGGGGG")),
                genome(held.repeat(Gene.SLOTS)),
            )
            assertEquals("GGGGGG", outcome.display, "two greens against a $held slot")
        }
    }

    /** A tie among donors still rolls — once the tie has cleared the centre. */
    @Test
    fun tiesRollOnlyAfterClearingTheCentre() {
        // 3 apiece: beats nothing.
        assertEquals(
            "HHHHHH",
            solver.crossbreed(listOf(genome("GGGGGG"), genome("YYYYYY")), genome("HHHHHH")).display,
        )
        // 6 apiece: beats everything, and the game rolls between them.
        assertEquals(
            "[GY][GY][GY][GY][GY][GY]",
            solver.crossbreed(
                listOf(genome("GGGGGG"), genome("GGGGGG"), genome("YYYYYY"), genome("YYYYYY")),
                genome("WWWWWW"),
            ).display,
        )
    }

    /**
     * A slot the donors cannot take is not a `?`. The middle plant is chosen, so
     * what it keeps there is known — which is why a plan can rely on it.
     */
    @Test
    fun aSlotTheDonorsCannotTakeIsKnownNotUnknown() {
        val outcome = solver.crossbreed(listOf(genome("GGGGGG")), genome("GYHWXG"))

        assertEquals("GYHWXG", outcome.display)
        assertFalse(outcome.hasUnchangedSlots)
        assertTrue(outcome.isDeterministic)
        assertEquals("GYHWXG", assertNotNull(outcome.bestCase()).symbols)
    }

    // ------------------------------------------------- the middle is a choice

    /**
     * The decision the old model said could not exist.
     *
     * `GGGGGY` and `HHHHHY` disagree in five slots and agree in the sixth, so
     * the only slot they can take is the one that needed taking. Put a plant
     * that is already five-sixths right in the middle and the round is a
     * certainty; put a different plant there and the same two donors produce
     * something else entirely.
     */
    @Test
    fun theSameDonorsGiveDifferentAnswersForDifferentMiddlePlants() {
        val donors = listOf(genome("GGGGGY"), genome("HHHHHY"))

        val onTarget = solver.crossbreed(donors, genome("GGGYYW"))
        assertEquals("GGGYYY", onTarget.display)
        assertTrue(onTarget.isDeterministic)
        assertTrue(GeneTarget.Temperate.isSatisfiedBy(assertNotNull(onTarget.bestCase())))

        val elsewhere = solver.crossbreed(donors, genome("WWWWWW"))
        assertNotEquals(onTarget.display, elsewhere.display)
    }

    /** Every slot the donors cannot take comes back as the middle plant's gene. */
    @Test
    fun everySlotIsEitherTakenOrKept() {
        val donors = listOf(genome("GGGGGY"), genome("HHHHHY"))
        val centre = genome("GYHWXG")

        val outcome = solver.crossbreed(donors, centre)

        outcome.slots.forEachIndexed { slot, resolved ->
            val kept = resolved.candidates == listOf(centre.genes[slot])
            val taken = resolved.candidates.isNotEmpty() &&
                resolved.candidates != listOf(centre.genes[slot])
            assertTrue(kept || taken, "slot $slot resolved to nothing")
        }
    }

    // ------------------------------------------------ when it stops mattering

    /**
     * Past a point the middle plant is not a choice, it is a formality.
     *
     * Nothing a plant can hold weighs more than a red, so donors outweighing a
     * red in every slot resolve the round identically for all five genes the
     * middle could be holding. Asking for a particular clone there is then a
     * requirement the game does not impose — and an expensive one, because the
     * plant named is the one whose genes get overwritten.
     */
    @Test
    fun donorsOutweighingARedSettleTheSlotForEveryMiddlePlant() {
        val donors = listOf(genome("GGGGGG"), genome("GGGGGG"))

        val results = LETTERS.map { held ->
            solver.crossbreed(donors, genome(held.repeat(Gene.SLOTS))).display
        }

        assertEquals(listOf("GGGGGG"), results.distinct())
        // And asked with no middle plant at all, the same answer — which is what
        // makes the question answerable without naming one.
        assertEquals("GGGGGG", solver.crossbreed(donors, null).display)
    }

    /**
     * With no middle plant named, a slot the donors cannot settle is a `?`.
     *
     * That is the honest reading and the one the solver leans on: an
     * arrangement is only safe to describe without a middle plant when it has
     * no `?` in it, because a `?` is precisely a slot whose answer depends on
     * which plant is standing there.
     */
    @Test
    fun withNoMiddlePlantAnUnsettledSlotIsUnknown() {
        val outcome = solver.crossbreed(listOf(genome("GGGYYY")), null)

        assertEquals("??????", outcome.display)
        assertTrue(outcome.hasUnchangedSlots)
        assertNull(outcome.bestCase())
    }

    /** The bar with no middle plant is the heaviest one any plant could set. */
    @Test
    fun theBarWithNoMiddlePlantIsTheHeaviestAPlantCouldSet() {
        val rules = GeneticsRules.Default

        assertEquals(rules.redWeight, rules.highestBar)
        Gene.entries.forEach { gene ->
            assertTrue(rules.barFor(gene) <= rules.highestBar)
        }

        // One red donor ties that bar and takes nothing; two clear it.
        assertEquals("??????", solver.crossbreed(listOf(genome("WWWWWW")), null).display)
        assertEquals(
            "WWWWWW",
            solver.crossbreed(listOf(genome("WWWWWW"), genome("WWWWWW")), null).display,
        )
    }

    // ------------------------------------------------------------ exhaustive

    /**
     * Exhaustive over every per-slot situation a large planter can produce.
     *
     * Slots resolve independently, so a slot's answer is a function of two
     * things only: the multiset of genes the donors put there, and the gene the
     * middle plant holds. Every multiset of size 0..8 against every one of the
     * five genes is the whole space — 1287 × 5 — checked against the rule stated
     * in plain terms rather than against the solver's own arithmetic.
     */
    @Test
    fun theRuleHoldsForEveryPlanterAndEveryMiddlePlant() {
        var checked = 0

        forEachSlotMultiset { donors ->
            Gene.entries.forEach { held ->
                checked++
                val centre = Genome.of(held, held, held, held, held, held)
                val outcome = solver.crossbreed(donors, centre)

                val tally = Gene.entries.associateWith { gene ->
                    donors.count { it.genes[0] == gene } * GeneticsRules.Default.weightOf(gene)
                }
                val best = tally.values.max()
                val expected = if (best > GeneticsRules.Default.weightOf(held)) {
                    Gene.entries.filter { tally.getValue(it) == best }
                } else {
                    listOf(held)
                }

                assertEquals(
                    expected,
                    outcome.slots[0].candidates,
                    "${donors.joinToString("+") { it.symbols }} against $held",
                )
            }
        }

        assertEquals(SLOT_SITUATIONS, checked)
    }

    /** The model this replaced is a flag away, not a revert away. */
    @Test
    fun theOldFlatBarModelIsStillOneFlagAway() {
        val flat = CrossbreedSolver(GeneticsRules(centreDefends = false))

        // Under the flat bar a lone green takes every slot, whatever is there.
        assertEquals("GGGGGG", flat.crossbreed(listOf(genome("GGGGGG")), genome("WWWWWW")).display)
        assertEquals(
            "[GY][GY][GY][GY][GY][GY]",
            flat.crossbreed(listOf(genome("GGGGGG"), genome("YYYYYY")), genome("WWWWWW")).display,
        )
        // And the defended bar disagrees on exactly those.
        assertEquals("WWWWWW", solver.crossbreed(listOf(genome("GGGGGG")), genome("WWWWWW")).display)
    }

    // -------------------------------------------------------------- fixtures

    private fun genome(raw: String): Genome =
        Genome.parseOrNull(raw) ?: error("Not a genome: $raw")

    /**
     * Every multiset of 0..[GeneticsRules.DEFAULT_MAX_DONORS] genes one slot can
     * face, as donors carrying that gene in all six slots.
     */
    private fun forEachSlotMultiset(action: (List<Genome>) -> Unit) {
        val genes = Gene.entries

        fun walk(index: Int, used: Int, donors: List<Genome>) {
            if (index == genes.size) {
                action(donors)
                return
            }
            for (copies in 0..(GeneticsRules.DEFAULT_MAX_DONORS - used)) {
                val gene = genes[index]
                walk(index + 1, used + copies, donors + List(copies) {
                    Genome.of(gene, gene, gene, gene, gene, gene)
                })
            }
        }

        walk(0, 0, emptyList())
    }

    private companion object {
        val LETTERS = listOf("G", "Y", "H", "W", "X")
        val WEIGHT = mapOf("G" to 3, "Y" to 3, "H" to 3, "W" to 5, "X" to 5)

        /**
         * Multisets of size 0..8 over 5 genes, times the 5 genes the middle
         * plant can hold: `C(8 + 5, 5) × 5 = 1287 × 5`. The empty multiset is
         * kept here — with no donors the plant simply keeps what it had.
         */
        const val SLOT_SITUATIONS = 1287 * 5
    }
}
