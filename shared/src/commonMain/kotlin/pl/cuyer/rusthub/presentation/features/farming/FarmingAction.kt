package pl.cuyer.rusthub.presentation.features.farming

import pl.cuyer.rusthub.domain.model.farming.Gene
import pl.cuyer.rusthub.domain.model.farming.GeneTarget

sealed interface FarmingAction {
    data class OnDraftSlotChange(val slot: Int, val gene: Gene?) : FarmingAction
    data object OnClearDraft : FarmingAction
    data object OnAddDraft : FarmingAction
    data class OnRawInputChange(val value: String) : FarmingAction
    data object OnAddRawInput : FarmingAction
    data class OnDeleteClone(val id: String) : FarmingAction
    data class OnQuantityChange(val id: String, val quantity: Int) : FarmingAction
    data class OnTargetPreset(val target: GeneTarget) : FarmingAction
    data class OnTargetCountChange(val gene: Gene, val count: Int) : FarmingAction
    data object OnCalculate : FarmingAction
    data object OnCancelCalculation : FarmingAction
    data object OnSavePlanResult : FarmingAction
}
