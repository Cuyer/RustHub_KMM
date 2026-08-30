package pl.cuyer.rusthub.ui.util

import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable

/**
 * Window size class without an Activity in the signature: the CMP artifact is a
 * passthrough to androidx on Android, where calculateWindowSizeClass still
 * demands one — iOS has the zero-arg variant.
 */
@Composable
expect fun rememberWindowSizeClass(): WindowSizeClass
