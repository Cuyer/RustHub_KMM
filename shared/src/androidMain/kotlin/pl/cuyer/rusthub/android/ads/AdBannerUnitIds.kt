package pl.cuyer.rusthub.android.ads

import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder

/**
 * Resolves the banner ad unit ID for this [AdPlacement] from the current
 * [AndroidEnvironmentConfigHolder]. Returns an empty string if the config has
 * not been initialised yet (which prevents [BannerAdFallbackCard] from trying
 * to load an ad prematurely), or if the placement is not a banner at all.
 *
 * Left deliberately exhaustive rather than defaulted: a new placement should
 * fail to compile here so it is a decision whether it carries a banner, not a
 * silent empty string at runtime.
 */
fun AdPlacement.bannerAdUnitId(): String {
    val config = AndroidEnvironmentConfigHolder.getConfigOrNull() ?: return ""
    return when (this) {
        AdPlacement.BANNER -> config.bannerAdUnitId
        // Interstitial-only placements; they have no banner creative to resolve.
        AdPlacement.FARMING_RESULT, AdPlacement.ELECTRICITY_PLAN -> ""
    }
}
