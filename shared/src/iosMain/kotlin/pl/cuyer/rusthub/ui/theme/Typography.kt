package pl.cuyer.rusthub.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import dev.icerock.moko.resources.compose.asFont
import pl.cuyer.rusthub.SharedRes

/**
 * Kanit, matching Android. moko exposes fonts to Compose through `asFont()`,
 * which is a composable returning null until the font is loaded — so this is a
 * @Composable function rather than the top-level `val` the Android side uses.
 * Android reaches the same fonts through `fontResourceId`, which is an Android
 * resource id and has no iOS equivalent.
 */
@Composable
private fun kanitFontFamily(): FontFamily {
    val fonts = listOfNotNull(
        SharedRes.fonts.kanit_thin.asFont(),
        SharedRes.fonts.kanit_light.asFont(),
        SharedRes.fonts.kanit_regular.asFont(),
        SharedRes.fonts.kanit_medium.asFont(),
        SharedRes.fonts.kanit_semibold.asFont(),
        SharedRes.fonts.kanit_bold.asFont(),
        SharedRes.fonts.kanit_extrabold.asFont(),
        SharedRes.fonts.kanit_black.asFont(),
    )
    // Before the fonts resolve, fall back rather than construct an empty family,
    // which throws.
    return if (fonts.isEmpty()) FontFamily.Default else FontFamily(fonts)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun rustHubTypography(): Typography {
    val kanit = kanitFontFamily()
    val baseline = Typography()
    return baseline.copy(
        displayLarge = baseline.displayLarge.copy(fontFamily = kanit),
        displayMedium = baseline.displayMedium.copy(fontFamily = kanit),
        displaySmall = baseline.displaySmall.copy(fontFamily = kanit),
        headlineLarge = baseline.headlineLarge.copy(fontFamily = kanit),
        headlineMedium = baseline.headlineMedium.copy(fontFamily = kanit),
        headlineSmall = baseline.headlineSmall.copy(fontFamily = kanit),
        titleLarge = baseline.titleLarge.copy(fontFamily = kanit),
        titleMedium = baseline.titleMedium.copy(fontFamily = kanit),
        titleSmall = baseline.titleSmall.copy(fontFamily = kanit),
        bodyLarge = baseline.bodyLarge.copy(fontFamily = kanit),
        bodyMedium = baseline.bodyMedium.copy(fontFamily = kanit),
        bodySmall = baseline.bodySmall.copy(fontFamily = kanit),
        labelLarge = baseline.labelLarge.copy(fontFamily = kanit),
        labelMedium = baseline.labelMedium.copy(fontFamily = kanit),
        labelSmall = baseline.labelSmall.copy(fontFamily = kanit),
        // The expressive *Emphasized slots are separate; without these they keep
        // the platform default font instead of Kanit.
        displayLargeEmphasized = baseline.displayLargeEmphasized.copy(fontFamily = kanit),
        displayMediumEmphasized = baseline.displayMediumEmphasized.copy(fontFamily = kanit),
        displaySmallEmphasized = baseline.displaySmallEmphasized.copy(fontFamily = kanit),
        headlineLargeEmphasized = baseline.headlineLargeEmphasized.copy(fontFamily = kanit),
        headlineMediumEmphasized = baseline.headlineMediumEmphasized.copy(fontFamily = kanit),
        headlineSmallEmphasized = baseline.headlineSmallEmphasized.copy(fontFamily = kanit),
        titleLargeEmphasized = baseline.titleLargeEmphasized.copy(fontFamily = kanit),
        titleMediumEmphasized = baseline.titleMediumEmphasized.copy(fontFamily = kanit),
        titleSmallEmphasized = baseline.titleSmallEmphasized.copy(fontFamily = kanit),
        bodyLargeEmphasized = baseline.bodyLargeEmphasized.copy(fontFamily = kanit),
        bodyMediumEmphasized = baseline.bodyMediumEmphasized.copy(fontFamily = kanit),
        bodySmallEmphasized = baseline.bodySmallEmphasized.copy(fontFamily = kanit),
        labelLargeEmphasized = baseline.labelLargeEmphasized.copy(fontFamily = kanit),
        labelMediumEmphasized = baseline.labelMediumEmphasized.copy(fontFamily = kanit),
        labelSmallEmphasized = baseline.labelSmallEmphasized.copy(fontFamily = kanit),
    )
}
