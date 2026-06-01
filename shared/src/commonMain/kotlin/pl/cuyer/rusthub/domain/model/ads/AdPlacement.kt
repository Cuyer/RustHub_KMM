package pl.cuyer.rusthub.domain.model.ads

import androidx.compose.runtime.Immutable

@Immutable
enum class AdPlacement(
    val analyticsName: String
) {
    /** The single banner anchored above the bottom navigation bar. */
    BANNER("banner"),
}
