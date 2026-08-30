package pl.cuyer.rusthub.ui.designsystem

import androidx.compose.runtime.Composable

/**
 * The banner row anchored above the bottom bar. Android renders the AdMob
 * banner (plus the remove-ads offer dialog); iOS renders nothing until the
 * classic GMA SDK is wired there (W5).
 */
@Composable
expect fun GlobalBottomBannerAdSlot()
