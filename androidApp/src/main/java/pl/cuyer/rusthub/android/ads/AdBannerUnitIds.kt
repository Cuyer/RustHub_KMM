package pl.cuyer.rusthub.android.ads

import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.presentation.di.AndroidEnvironmentConfigHolder

/**
 * Resolves the banner ad unit ID for this [AdPlacement] from the current
 * [AndroidEnvironmentConfigHolder]. Returns an empty string if the config has
 * not been initialised yet (which prevents [BannerAdFallbackCard] from trying
 * to load an ad prematurely).
 */
fun AdPlacement.bannerAdUnitId(): String {
    val config = AndroidEnvironmentConfigHolder.getConfigOrNull() ?: return ""
    return when (this) {
        AdPlacement.BANNER -> config.bannerAdUnitId
    }
}
