package pl.cuyer.rusthub.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The app's spacing scale.
 *
 * - [none]: 0.dp
 * - [xxsmall]: 2.dp
 * - [xsmall]: 4.dp
 * - [small]: 6.dp
 * - [xxmedium]: 8.dp
 * - [xmedium]: 12.dp
 * - [medium]: 16.dp
 * - [large]: 32.dp
 * - [extraLarge]: 64.dp
 *
 * There used to be an `xxxsmall` as well, documented as 1.dp but actually
 * declared 2.dp — the same value as [xxsmall]. Two names for one step is an
 * invitation to drift, so it is gone and its call sites moved to [xxsmall],
 * which is what they were already rendering.
 */
@Immutable
data class Spacing(
    val none: Dp = 0.dp,
    val xxsmall: Dp = 2.dp,
    val xsmall: Dp = 4.dp,
    val small: Dp = 6.dp,
    val xxmedium: Dp = 8.dp,
    val xmedium: Dp = 12.dp,
    val medium: Dp = 16.dp,
    val large: Dp = 32.dp,
    val extraLarge: Dp = 64.dp
)

val LocalSpacing = compositionLocalOf { Spacing() }

val spacing: Spacing
    @Composable
    @ReadOnlyComposable
    get() = LocalSpacing.current
