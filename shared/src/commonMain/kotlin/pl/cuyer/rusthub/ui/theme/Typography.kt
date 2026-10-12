package pl.cuyer.rusthub.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.icerock.moko.resources.compose.asFont
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.kanit_black
import pl.cuyer.rusthub.kanit_bold
import pl.cuyer.rusthub.kanit_extrabold
import pl.cuyer.rusthub.kanit_light
import pl.cuyer.rusthub.kanit_medium
import pl.cuyer.rusthub.kanit_regular
import pl.cuyer.rusthub.kanit_semibold
import pl.cuyer.rusthub.kanit_thin

/**
 * Kanit for both platforms via moko `asFont()` — a composable returning null
 * until loaded, hence a @Composable function rather than a top-level val.
 */
@Composable
private fun kanitFontFamily(): FontFamily {
    // Each file must carry its weight: asFont() defaults to Normal, and eight
    // Normal-tagged fonts make every Medium/SemiBold request fall back to the
    // first file — which is why the weight bump initially changed nothing.
    val fonts = listOfNotNull(
        SharedRes.fonts.kanit_thin.asFont(weight = FontWeight.Thin),
        SharedRes.fonts.kanit_light.asFont(weight = FontWeight.Light),
        SharedRes.fonts.kanit_regular.asFont(weight = FontWeight.Normal),
        SharedRes.fonts.kanit_medium.asFont(weight = FontWeight.Medium),
        SharedRes.fonts.kanit_semibold.asFont(weight = FontWeight.SemiBold),
        SharedRes.fonts.kanit_bold.asFont(weight = FontWeight.Bold),
        SharedRes.fonts.kanit_extrabold.asFont(weight = FontWeight.ExtraBold),
        SharedRes.fonts.kanit_black.asFont(weight = FontWeight.Black),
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
    // Kanit renders visibly lighter than Roboto/SF at the same weight, which
    // made dense list text look washed out (UX audit 2026-08-30). Body and
    // label sit at Medium, titles at SemiBold, display and headline at Medium,
    // so data rows stay scannable on the pale-green surfaces of the light theme.
    //
    // The *Emphasized slots are a real step ABOVE their regular twin, one Kanit
    // weight each (audit 2026-09-02: they inherited Material's defaults, so
    // bodyMediumEmphasized weighed exactly what bodyMedium did and titles were
    // emphasized everywhere, which is no emphasis). Emphasized is for the
    // moments that carry a screen: a hero figure, a section header, the one
    // title in a card. Rows, labels and running text stay regular.
    return baseline.copy(
        displayLarge = baseline.displayLarge.copy(fontFamily = kanit, fontWeight = FontWeight.Medium),
        displayMedium = baseline.displayMedium.copy(fontFamily = kanit, fontWeight = FontWeight.Medium),
        displaySmall = baseline.displaySmall.copy(fontFamily = kanit, fontWeight = FontWeight.Medium),
        headlineLarge = baseline.headlineLarge.copy(fontFamily = kanit, fontWeight = FontWeight.Medium),
        headlineMedium = baseline.headlineMedium.copy(fontFamily = kanit, fontWeight = FontWeight.Medium),
        headlineSmall = baseline.headlineSmall.copy(fontFamily = kanit, fontWeight = FontWeight.Medium),
        titleLarge = baseline.titleLarge.copy(fontFamily = kanit, fontWeight = FontWeight.SemiBold),
        titleMedium = baseline.titleMedium.copy(fontFamily = kanit, fontWeight = FontWeight.SemiBold),
        titleSmall = baseline.titleSmall.copy(fontFamily = kanit, fontWeight = FontWeight.SemiBold),
        bodyLarge = baseline.bodyLarge.copy(fontFamily = kanit, fontWeight = FontWeight.Medium),
        bodyMedium = baseline.bodyMedium.copy(fontFamily = kanit, fontWeight = FontWeight.Medium),
        bodySmall = baseline.bodySmall.copy(fontFamily = kanit, fontWeight = FontWeight.Medium),
        labelLarge = baseline.labelLarge.copy(fontFamily = kanit, fontWeight = FontWeight.Medium),
        labelMedium = baseline.labelMedium.copy(fontFamily = kanit, fontWeight = FontWeight.Medium),
        labelSmall = baseline.labelSmall.copy(fontFamily = kanit, fontWeight = FontWeight.Medium),
        // Display and headline emphasis: Bold, with the tracking pulled in the
        // way Material's expressive display styles do, so a hero figure reads
        // as one shape rather than a row of digits.
        displayLargeEmphasized = baseline.displayLargeEmphasized.copy(
            fontFamily = kanit, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp,
        ),
        displayMediumEmphasized = baseline.displayMediumEmphasized.copy(
            fontFamily = kanit, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp,
        ),
        displaySmallEmphasized = baseline.displaySmallEmphasized.copy(
            fontFamily = kanit, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp,
        ),
        headlineLargeEmphasized = baseline.headlineLargeEmphasized.copy(fontFamily = kanit, fontWeight = FontWeight.Bold),
        headlineMediumEmphasized = baseline.headlineMediumEmphasized.copy(fontFamily = kanit, fontWeight = FontWeight.Bold),
        headlineSmallEmphasized = baseline.headlineSmallEmphasized.copy(fontFamily = kanit, fontWeight = FontWeight.Bold),
        titleLargeEmphasized = baseline.titleLargeEmphasized.copy(fontFamily = kanit, fontWeight = FontWeight.Bold),
        titleMediumEmphasized = baseline.titleMediumEmphasized.copy(fontFamily = kanit, fontWeight = FontWeight.Bold),
        titleSmallEmphasized = baseline.titleSmallEmphasized.copy(fontFamily = kanit, fontWeight = FontWeight.Bold),
        bodyLargeEmphasized = baseline.bodyLargeEmphasized.copy(fontFamily = kanit, fontWeight = FontWeight.SemiBold),
        bodyMediumEmphasized = baseline.bodyMediumEmphasized.copy(fontFamily = kanit, fontWeight = FontWeight.SemiBold),
        bodySmallEmphasized = baseline.bodySmallEmphasized.copy(fontFamily = kanit, fontWeight = FontWeight.SemiBold),
        labelLargeEmphasized = baseline.labelLargeEmphasized.copy(fontFamily = kanit, fontWeight = FontWeight.Bold),
        labelMediumEmphasized = baseline.labelMediumEmphasized.copy(fontFamily = kanit, fontWeight = FontWeight.Bold),
        labelSmallEmphasized = baseline.labelSmallEmphasized.copy(fontFamily = kanit, fontWeight = FontWeight.Bold),
    )
}
