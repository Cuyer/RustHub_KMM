package pl.cuyer.rusthub.presentation.features.farming

import pl.cuyer.rusthub.domain.model.farming.Gene

sealed interface GeneScannerAction {
    data object OnRequestPermission : GeneScannerAction

    /** Retype one slot of the frozen proposal, for a letter the camera misread. */
    data class OnSlotChange(val slot: Int, val gene: Gene) : GeneScannerAction
    data object OnRetake : GeneScannerAction
    data object OnConfirm : GeneScannerAction

    /**
     * Re-checks the camera permission. Granting it from system settings does not
     * restart the process, so without this the denial panel never clears.
     */
    data object OnResume : GeneScannerAction
}
