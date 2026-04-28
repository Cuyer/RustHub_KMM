package pl.cuyer.rusthub.presentation.features.ads

import androidx.compose.runtime.Immutable
import pl.cuyer.rusthub.domain.model.ads.AdPlacement
import pl.cuyer.rusthub.domain.model.ads.PRIMARY_AD_SLOT

@Immutable
sealed interface AdAction {
    @Immutable
    data class WarmUp(
        val placement: AdPlacement,
        val forceRefresh: Boolean = false,
    ) : AdAction

    @Immutable
    data class Acquire(
        val placement: AdPlacement,
        val slotKey: String = PRIMARY_AD_SLOT,
        val forceRefresh: Boolean = false,
    ) : AdAction

    @Immutable
    data class Release(
        val placement: AdPlacement,
        val slotKey: String = PRIMARY_AD_SLOT,
        val adInstanceId: String?,
        val destroy: Boolean,
    ) : AdAction

    @Immutable
    data class Refresh(
        val placement: AdPlacement,
    ) : AdAction

    @Immutable
    data class OnInlineFeedSnapshot(
        val placement: AdPlacement,
        val organicItemCount: Int,
        val refreshNotLoading: Boolean,
    ) : AdAction
}
