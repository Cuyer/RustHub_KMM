package pl.cuyer.rusthub.presentation.features.ads

import androidx.compose.runtime.Immutable

@Immutable
data class AdPlacementState(
    /**
     * Whether the banner may be shown (consent + entitlement + remote-config
     * gating all satisfied). The host renders its banner directly off this flag.
     */
    val showAds: Boolean = false,
    /**
     * True while the "remove ads" offer dialog should be shown. Confirming it
     * always resolves — the remove-ads chain falls back across ad formats and
     * grants the window outright when no ad can be delivered — so no
     * readiness flag gates the CTA.
     */
    val showRemoveAdsOffer: Boolean = false,
    /**
     * True from the "Watch ad" tap until a creative is on screen or the chain
     * has resolved without one: the dialog shows a wait, because the ad is
     * loaded on demand rather than kept warm all session.
     */
    val isFindingAd: Boolean = false,
)
