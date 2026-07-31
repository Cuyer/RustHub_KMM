package pl.cuyer.rusthub.data.farming

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import pl.cuyer.rusthub.domain.model.farming.GeneScanResult
import pl.cuyer.rusthub.domain.model.farming.Genome

/** What a frame turned out to hold. */
@Immutable
sealed interface GeneScan {

    /**
     * The in-game panel: one plant, read slot by slot, with the fill colour
     * backing up each letter.
     */
    @Immutable
    data class Panel(val result: GeneScanResult) : GeneScan

    /**
     * Gene strings read as plain text — a note, a spreadsheet, a message on a
     * screen. Usually several at once, which is the quick way to enter a whole
     * library, and it is also what answers a panel the box detector could not
     * make sense of, since text needs no colour model.
     */
    @Immutable
    data class Batch(val genomes: ImmutableList<Genome>) : GeneScan
}

/**
 * What the last frame produced, for the viewfinder to report back.
 *
 * Without this the scanner is a black box: a frame that yields nothing looks
 * exactly like a frame that was never analysed, which leaves "it does not work"
 * with nowhere to go. Showing how many coloured regions were found, and how
 * much text, says immediately whether the problem is lighting, framing, or the
 * panel simply not looking the way the detector expects.
 */
@Immutable
data class GeneScanDiagnostics(
    val colouredRegions: Int = 0,
    val charactersRead: Int = 0,
    val geneStringsFound: Int = 0,
)
