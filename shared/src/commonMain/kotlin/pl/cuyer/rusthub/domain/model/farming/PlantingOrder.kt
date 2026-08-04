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
 * Which is why this is advice and **not** a probability. [decidedSlots] says how
 * many ties this order would settle if planting order is what the query returns;
 * `BreedingStep.successProbability` keeps costing every tie as an even roll. If
 * the reading holds the player does better than the plan promised, and if it
 * does not the plan is still honest. Wiring it into the odds would make the app
 * quote numbers it cannot stand behind.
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

    /** True when this order is worth showing at all. */
    val isWorthShowing: Boolean get() = decidedSlots > 0 && plants.size > 1
}
