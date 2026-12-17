package pl.cuyer.rusthub.presentation.features.farming

import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneTarget

sealed interface FarmingAction {
    data class OnDraftSlotChange(val slot: Int, val gene: Gene?) : FarmingAction

    /** Name a gene for the next empty slot of the draft. */
    data class OnDraftGeneEntered(val gene: Gene) : FarmingAction

    /** Clear the slot before the next empty one, as a text field's backspace would. */
    data object OnDraftBackspace : FarmingAction
    data class OnRawInputChange(val value: String) : FarmingAction
    data object OnAddRawInput : FarmingAction
    data class OnDeleteClone(val id: String) : FarmingAction
    data object OnClearAllClones : FarmingAction

    /**
     * Advance one slot of a clone already in the library to the next gene.
     *
     * The screen reports the tap, not the gene it landed on: what "next" means
     * is a rule about the alphabet, and deciding it in a composable would leave
     * every host to reimplement it.
     */
    data class OnCloneGeneCycle(val id: String, val slot: Int) : FarmingAction
    data class OnQuantityChange(val id: String, val quantity: Int) : FarmingAction
    data class OnTargetPreset(val target: GeneTarget) : FarmingAction
    data class OnTargetCountChange(val gene: Gene, val count: Int) : FarmingAction
    data object OnCalculate : FarmingAction
    data object OnCancelCalculation : FarmingAction
    data object OnSavePlanResult : FarmingAction

    /** Automated runs only (store screenshots): fill an empty library, then solve it. */
    data object SeedDemoClones : FarmingAction
}
