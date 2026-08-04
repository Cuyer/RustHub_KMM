package pl.cuyer.rusthub.domain.model.farming

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

/**
 * The order to put the donors in the ground, and what that order buys.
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
 * ### Why only a clean sweep is shown
 *
 * Under this reading a round is not six independent rolls — it is one order,
 * walked once per slot, so the whole result is a deterministic function of it.
 * That cuts both ways, and the direction matters:
 *
 * - An order settling **every** tie the plan's way makes the round come out at
 *   the aimed genome. `BreedingStep.successProbability` still prices each tie as
 *   an even roll, so the quoted chance is a floor: follow the order and the
 *   reading pays, ignore it or the reading is wrong and the round is the gamble
 *   the plan already costed.
 * - An order settling **some** of them is not a better gamble, it is a different
 *   certainty — and under the reading a partially-settled round lands on one
 *   fixed genome that may miss the target outright, where the quoted chance
 *   would have been a real chance. Printing it next to a percentage would be
 *   advice that can make the round worse.
 *
 * So [isWorthShowing] requires [settlesEverything], and a partial order is
 * carried here for tests and diagnostics without ever reaching the player. The
 * odds stay out of it either way: tying planting time to the sphere query's
 * order is the one step the game's code does not hand us, so the app does not
 * quote a number that depends on it.
 */
@Immutable
data class PlantingOrder(
    /** Individual plants, in the order to place them around the middle. */
    val plants: ImmutableList<Genome>,
    /** Tied slots this order settles in the plan's favour. */
    val decidedSlots: Int,
    /** Tied slots in the round, settled or not. */
    val tiedSlots: Int,
) {

    init {
        require(decidedSlots in 0..tiedSlots) {
            "Cannot settle $decidedSlots of $tiedSlots tied slots"
        }
    }

    /** True when every tie in the round goes the plan's way. */
    val settlesEverything: Boolean get() = tiedSlots > 0 && decidedSlots == tiedSlots

    /**
     * True when this order is worth handing the player.
     *
     * Needs [settlesEverything], not merely a win somewhere — see the class doc.
     * A second plant is the other half of it: one plant has no order, and copies
     * of one clone are the same plant, so [plants] having two distinct entries is
     * what makes "first" mean anything.
     */
    val isWorthShowing: Boolean
        get() = settlesEverything && plants.distinctBy { it.symbols }.size > 1
}
