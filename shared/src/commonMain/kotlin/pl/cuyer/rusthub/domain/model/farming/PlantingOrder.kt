package pl.cuyer.rusthub.domain.model.farming

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

/**
 * The order to put the donors in the ground, and what that order makes of the
 * round.
 *
 * ### Why order is a lever at all
 *
 * A tied slot is not a coin flip. The game walks its neighbours once, keeping a
 * running best, and only replaces it on a **strict** improvement:
 *
 * ```csharp
 * float num = (neighbourWeights[(int)type].Weighting += crossBreedingWeight);
 * if (num > dominant.Weighting) { dominant.Weighting = num; dominant.GeneType = type; }
 * ```
 *
 * So when two genes finish level, the one that **reached that total first** is
 * the one that lands — the later one never strictly exceeds it. There is no RNG
 * anywhere in the routine.
 *
 * The walk is over the neighbour list a sphere query returned, not over planting
 * time, so tying the two together is a step this app does not have from the
 * game's own code. It is `rustbreeder.com`'s reading, stated in its planner —
 * *"plant the Surrounding Plants labeled 1st, 2nd, and so on before the others,
 * in that order. Which planter slot you use does not matter — only the order you
 * place them around the center"* — and it is the only published account of tie
 * behaviour that matches the decompiled code rather than assuming a dice roll.
 *
 * ### Why only an order that lands is shown
 *
 * Under this reading a round is not six independent rolls — it is one order,
 * walked once per slot, so the whole round is a deterministic function of it.
 * That function is [result]: the genome the round comes out at when the donors
 * go in this order. It cuts both ways, and the direction matters:
 *
 * - An order whose [result] is a success makes the round a certainty.
 *   `BreedingStep.successProbability` still prices it as a gamble, so the quoted
 *   chance is a floor: follow the order and the reading pays, ignore it or the
 *   reading is wrong and the round is the gamble the plan already costed.
 * - An order whose [result] misses is not a better gamble, it is a different
 *   certainty — one fixed genome that is not what the round was for, where the
 *   quoted chance would have been a real chance at one. Printing it next to a
 *   percentage would be advice that can make the round worse.
 *
 * So [isWorthShowing] requires [landsOnPlan], and an order that misses is
 * carried here for tests and diagnostics without ever reaching the player. The
 * odds stay out of it either way: tying planting time to the sphere query's
 * order is the one step the game's code does not hand us, so the app does not
 * quote a number that depends on it.
 *
 * ### Why only the first few plants are an instruction
 *
 * A tie is settled the moment its winning gene strictly exceeds every rival, and
 * because the comparison is strict nothing planted afterwards can overturn it —
 * a later plant that only draws level leaves the incumbent alone. So the order
 * is an instruction up to the last slot's settling point and free after it, and
 * [decisive] is where that line falls. Numbering every donor past it reads as a
 * requirement the game does not impose, and sends the player back to the planter
 * to fix an ordering that was never wrong.
 */
@Immutable
data class PlantingOrder(
    /** Individual plants, in the order to place them around the middle. */
    val plants: ImmutableList<Genome>,
    /** The genome the round comes out at when its donors go in this order. */
    val result: Genome,
    /**
     * True when [result] is one the round's own odds count as a success.
     *
     * That is the target's whole composition on the round which finishes a plan,
     * and one named genome on a round breeding a donor for the next — the two
     * readings in [PredictedGenome], and the same split `successProbability` is
     * quoted under. `PlantingOrderPlanner` is where it is made.
     */
    val landsOnPlan: Boolean,
    /**
     * How many of the leading [plants] the player actually has to obey.
     *
     * One past the latest position at which a tied slot settled — see the class
     * doc. Everything from here on contributes its weight whenever it goes in,
     * so those plants are a set rather than a sequence and the planter leaves
     * them unnumbered. Always at least 1: a round with nothing to settle has no
     * order at all, and `PlantingOrderPlanner` returns `null` for it.
     */
    val decisive: Int,
) {

    init {
        require(plants.size >= 2) {
            "An order needs at least two plants to be an order, got ${plants.size}"
        }
        require(decisive in 1..plants.size) {
            "Decisive count must be in 1..${plants.size}, got $decisive"
        }
    }

    /**
     * True when this order is worth handing the player.
     *
     * Needs [landsOnPlan], not merely a tie going the plan's way — see the class
     * doc. Two distinct plants is the other half of it: copies of one clone are
     * the same plant, so [plants] holding two different genomes is what makes
     * "first" mean anything.
     */
    val isWorthShowing: Boolean
        get() = landsOnPlan && plants.distinctBy { it.symbols }.size > 1
}
