package pl.cuyer.rusthub.presentation.features.farming

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import pl.cuyer.rusthub.data.farming.GeneScanDiagnostics
import pl.cuyer.rusthub.domain.model.farming.GeneScanResult
import pl.cuyer.rusthub.domain.model.farming.Genome

/**
 * [result] doubles as the scanner's mode: while it is null the camera is being
 * analysed, and the moment a row is read it freezes here as a proposal the
 * player confirms, corrects or retakes. Nothing reaches the library until they
 * say so, because a misread letter silently produces a wrong breeding plan.
 */
@Immutable
data class GeneScannerState(
    val isPermissionGranted: Boolean = false,
    val isPermissionDenied: Boolean = false,
    val result: GeneScanResult? = null,
    /**
     * Gene strings read as text rather than from the game's panel — usually
     * several at once, since that is how they get written down.
     */
    val batch: ImmutableList<Genome> = persistentListOf(),
    val isSaving: Boolean = false,
    /** A shot is being read. */
    val isAnalyzing: Boolean = false,
    /** The last shot held no genes — said out loud, since the player asked. */
    val notFound: Boolean = false,
    /**
     * What the last analysed frame contained. Shown while nothing has been
     * found so that an empty viewfinder says *why* it is empty instead of
     * leaving the player to guess at framing, lighting or distance.
     */
    val diagnostics: GeneScanDiagnostics = GeneScanDiagnostics(),
) {
    /** True while the viewfinder is up, i.e. nothing is awaiting review. */
    val isScanning: Boolean get() = result == null && batch.isEmpty()
}
