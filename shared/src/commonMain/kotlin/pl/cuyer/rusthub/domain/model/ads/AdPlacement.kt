package pl.cuyer.rusthub.domain.model.ads

import androidx.compose.runtime.Immutable

@Immutable
enum class AdPlacement(
    val analyticsName: String
) {
    /** The single banner anchored above the bottom navigation bar. */
    BANNER("banner"),

    /** The interstitial offered when a farming breeding plan is revealed. */
    FARMING_RESULT("farming_result"),

    /** The interstitial offered on leaving an engaged electricity editor session. */
    ELECTRICITY_PLAN("electricity_plan"),
}
