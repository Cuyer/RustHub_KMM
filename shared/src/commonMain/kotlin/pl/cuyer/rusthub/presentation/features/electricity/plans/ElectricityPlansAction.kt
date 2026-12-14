package pl.cuyer.rusthub.presentation.features.electricity.plans

sealed interface ElectricityPlansAction {
    /** Downloads the parts list again. */
    data object Retry : ElectricityPlansAction
    data object NewPlan : ElectricityPlansAction
    data class OpenPlan(val id: String) : ElectricityPlansAction

    /** Debug builds only: adds the 100-element test plan (Ruling 13). */
    data object AddStressPlan : ElectricityPlansAction
}
