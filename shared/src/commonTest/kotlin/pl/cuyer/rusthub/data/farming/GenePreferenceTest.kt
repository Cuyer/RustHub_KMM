package pl.cuyer.rusthub.data.farming

import kotlinx.coroutines.runBlocking
import pl.cuyer.rusthub.domain.model.farming.CloneEntry
import pl.cuyer.rusthub.domain.model.farming.GeneTarget
import pl.cuyer.rusthub.domain.model.farming.Genome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Which of two clones the app calls better, when the target does not settle it.
 *
 * Reported from the screen: a library holding `GGGGGG`, `YYYYYY` and `HHHHHH`
 * with every target count stepped down to zero was told *"no breeding needed —
 * this is already the best clone your library can reach"* over `HHHHHH`. It is
 * not. Growth and yield are what a plant is farmed for; hardiness only softens
 * the biome, and it does that about as well at two copies as at six, so six of
 * it is a plant that grows slowly and gives little.
 *
 * Two separate things produced that answer and both are pinned here.
 *
 * 1. Every beneficial gene scored the same in a slot the target had no opinion
 *    on, so all three clones tied outright.
 * 2. The tie was then broken by **library order** — `solve` took the first
 *    entry satisfying the target rather than the best — and `HHHHHH` happened
 *    to have been entered first.
 *
 * The second one bites well beyond the unconstrained case, because a target is
 * an "at least": `GGGGHH` and `HHHHHH` both clear `2H`, and which one the
 * player was shown depended on the order they typed them in.
 */
class GenePreferenceTest {

    private val solver = CrossbreedSolver()

    /**
     * The reported library, as it was on screen, aimed at nothing in particular.
     *
     * Every count at zero is still a target — "six good genes, I do not mind
     * which" — so all three god clones satisfy it and the answer is decided
     * purely by which is worth more.
     */
    @Test
    fun sixHardinessIsNotTheBestCloneALibraryCanReach() = runBlocking {
        val plan = assertNotNull(solver.solve(reportedLibrary(), GeneTarget()))

        assertTrue(plan.reachesTarget)
        assertTrue(plan.steps.isEmpty(), "three god clones are already on target")
        assertEquals("GGGGGG", plan.finalGenome?.symbols)
    }

    /**
     * With nothing asked for, the balanced clone is the answer.
     *
     * `GGGYYY` is what the whole community means by a god clone and what a
     * player who stated no preference actually wants: six growth is a plant
     * that comes back fast and gives almost nothing, six yield is the reverse.
     * An unconstrained target used to rank all three the same, because it names
     * no gene and so had no composition to be close to.
     */
    @Test
    fun anUnconstrainedTargetPrefersTheBalancedClone() = runBlocking {
        val pool = listOf(clone("GGGGGG"), clone("HHHHHH"), clone("GGGYYY"), clone("YYYYYY"))

        val plan = assertNotNull(solver.solve(pool, GeneTarget()))

        assertTrue(plan.reachesTarget)
        assertEquals("GGGYYY", plan.finalGenome?.symbols)
    }

    /**
     * And it prefers *closer* to balanced, not just balanced exactly.
     *
     * The ranking has to be a gradient rather than a single favourite genome,
     * because it also points the search: a solve that only recognised `GGGYYY`
     * would have nothing to say about which of two imperfect rounds gets nearer
     * to it.
     */
    @Test
    fun anUnconstrainedTargetRanksByHowBalancedAGenomeIs() = runBlocking {
        val pool = listOf(clone("GGGGGG"), clone("GGGGYY"))

        val plan = assertNotNull(solver.solve(pool, GeneTarget()))

        assertEquals("GGGGYY", plan.finalGenome?.symbols)
    }

    /**
     * Balance decides the ranking, never whether the player is finished.
     *
     * An unconstrained target is still satisfied by any clean genome — the
     * player asked for six good genes and holds six good genes, and sending
     * them back to the planter for twenty minutes to rearrange a clone they
     * already own is not advice. So `GGGGGG` alone is a finished plan, and it
     * is only against a `GGGYYY` in the same library that it comes second.
     */
    @Test
    fun balanceRanksCloneItDoesNotWithholdTheAnswer() = runBlocking {
        val plan = assertNotNull(solver.solve(listOf(clone("GGGGGG")), GeneTarget()))

        assertTrue(plan.reachesTarget)
        assertTrue(plan.steps.isEmpty(), "a god clone in hand is a finished plan")
        assertEquals("GGGGGG", plan.finalGenome?.symbols)
    }

    /**
     * `G` and `Y` are worth the same, and the tie is broken by the gene rather
     * than by the library.
     *
     * Nothing separates six growth from six yield — they are different farms,
     * not better and worse ones — so the pick has to come from somewhere, and
     * coming from insertion order is what made this report possible. It settles
     * on `G` because that is the order `PredictedGenome.bestCase` has always
     * preferred them in, and consistency between the two is worth more than the
     * choice itself.
     */
    @Test
    fun growthAndYieldTieAndTheAnswerDoesNotDependOnEntryOrder() = runBlocking {
        val orders = listOf(
            listOf(clone("HHHHHH"), clone("YYYYYY"), clone("GGGGGG")),
            listOf(clone("GGGGGG"), clone("HHHHHH"), clone("YYYYYY")),
            listOf(clone("YYYYYY"), clone("GGGGGG"), clone("HHHHHH")),
        )

        orders.forEach { pool ->
            val plan = assertNotNull(solver.solve(pool, GeneTarget()))
            assertEquals(
                "GGGGGG",
                plan.finalGenome?.symbols,
                "entered as ${pool.map { it.genome.symbols }}",
            )
        }
    }

    /**
     * A target of `2H` means two hardiness and four of whatever else is good —
     * so the four should be good for something.
     *
     * Both clones clear the target. `HHHHHH` used to win it: the scoring paid
     * for a wanted gene in every slot it appeared in, uncapped, so the four
     * surplus `H` each scored as much as the two the player actually asked for.
     * The reward for the requested composition is capped at the requested count
     * now, and the four spare slots are judged on what they are worth — which
     * is more as growth than as more hardiness.
     */
    @Test
    fun surplusHardinessDoesNotBeatGenesTheTargetLeftFree() = runBlocking {
        val pool = listOf(clone("HHHHHH"), clone("GGGGHH"))

        val plan = assertNotNull(solver.solve(pool, GeneTarget(hardiness = 2)))

        assertTrue(plan.reachesTarget)
        assertEquals("GGGGHH", plan.finalGenome?.symbols)
    }

    /**
     * Hardiness is still a good gene, and still what a cold-biome target wants.
     *
     * The fix ranks the beneficial genes; it does not make one of them bad. A
     * player who asks for hardiness gets it, and gets it ahead of a clone that
     * carries none — which is what separates this from simply preferring `G`.
     */
    @Test
    fun hardinessStillWinsWhenTheTargetAsksForIt() = runBlocking {
        val pool = listOf(clone("GGGGGG"), clone("HHHHHH"))

        val plan = assertNotNull(solver.solve(pool, GeneTarget(hardiness = 2)))

        assertTrue(plan.reachesTarget)
        assertEquals("HHHHHH", plan.finalGenome?.symbols)
    }

    /**
     * And a target naming `H` alongside the rest is unmoved by any of this.
     *
     * `GGYYHH` is the cold-biome clone. It has to stay the answer over `GGGGGG`,
     * which is closer to nothing the player asked for, and over `HHHHHH`, which
     * has three times the hardiness and none of the growth or yield.
     */
    @Test
    fun aColdBiomeTargetIsStillServedByItsOwnComposition() = runBlocking {
        val pool = listOf(clone("GGGGGG"), clone("HHHHHH"), clone("GGYYHH"))

        val plan = assertNotNull(solver.solve(pool, GeneTarget.Cold))

        assertTrue(plan.reachesTarget)
        assertEquals("GGYYHH", plan.finalGenome?.symbols)
    }

    // -------------------------------------------------------------- fixtures

    /**
     * The library from the report, in the order it was entered.
     *
     * Seven part-red clones the player is working through, then the three god
     * clones — `HHHHHH` first, which is the detail that decided the old answer.
     */
    private fun reportedLibrary(): List<CloneEntry> = listOf(
        clone("GGYYXX"),
        clone("GWWYYY"),
        clone("HGWGGW"),
        clone("YWWYGH"),
        clone("GWGWWY"),
        clone("WYGWGW"),
        clone("WWGWYW"),
        clone("HHHHHH"),
        clone("YYYYYY", quantity = 2),
        clone("GGGGGG", quantity = 2),
    )

    private fun genome(raw: String): Genome =
        Genome.parseOrNull(raw) ?: error("Not a genome: $raw")

    private fun clone(raw: String, quantity: Int = 1): CloneEntry =
        CloneEntry(id = raw, genome = genome(raw), quantity = quantity)
}
