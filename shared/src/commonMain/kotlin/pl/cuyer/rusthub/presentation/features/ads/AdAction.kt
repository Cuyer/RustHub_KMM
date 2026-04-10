package pl.cuyer.rusthub.presentation.features.ads

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.ads.AdPlacement

@Immutable
sealed interface AdAction {
    @Immutable
    data class LoadAd(
        val placement: AdPlacement,
        val forceRefresh: Boolean = false
    ) : AdAction
}
