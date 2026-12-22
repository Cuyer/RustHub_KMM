package pl.cuyer.rusthub.ui.theme
import androidx.compose.ui.graphics.Color

/**
 * Rust-the-game palette (owner directive 2026-08-30). The game is dark, gritty,
 * post-apocalyptic: its identity colour is the rust red of the logo, set
 * against warm charcoal, weathered olive and torchlight amber. Dark theme is
 * the canonical in-game look; light theme is the same world sun-bleached —
 * sand, bone and faded canvas, since the game itself has no light mode.
 *
 * The contrast of both schemes is held by ColorSchemeContrastTest: text and accent roles
 * 4.5:1 on every surface tier, outlines 3:1, and each accent container one ladder step off
 * the surfaces it sits on. Change a value here and run it.
 */

val Seed = Color(0xFFCE422B) // Rust logo red

// ————— Light: sun-bleached wasteland —————
val PrimaryLight = Color(0xFF8F2D1A)
val OnPrimaryLight = Color(0xFFFFF8F4)
val PrimaryContainerLight = Color(0xFFF0B5A3)
val OnPrimaryContainerLight = Color(0xFF5A1505)
val InversePrimaryLight = Color(0xFFFFB4A0)
val SecondaryLight = Color(0xFF4F5137)
val OnSecondaryLight = Color(0xFFFBFAF0)
val SecondaryContainerLight = Color(0xFFC1C592)
val OnSecondaryContainerLight = Color(0xFF43462B)
val TertiaryLight = Color(0xFF674B00)
val OnTertiaryLight = Color(0xFFFFF8EE)
val TertiaryContainerLight = Color(0xFFEABD53)
val OnTertiaryContainerLight = Color(0xFF574000)
val BackgroundLight = Color(0xFFF5EFE4)
val OnBackgroundLight = Color(0xFF241F19)
val SurfaceLight = Color(0xFFF5EFE4)
val OnSurfaceLight = Color(0xFF241F19)
val SurfaceVariantLight = Color(0xFFDED4C0)
val OnSurfaceVariantLight = Color(0xFF4E463B)
val SurfaceTintLight = Color(0xFF8F2D1A)
val InverseSurfaceLight = Color(0xFF2A251E)
val InverseOnSurfaceLight = Color(0xFFF1E9DC)
val ErrorLight = Color(0xFF9E1616)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFBB0AB)
val OnErrorContainerLight = Color(0xFF40100A)
val OutlineLight = Color(0xFF72695A)
val OutlineVariantLight = Color(0xFFA99D85)
val ScrimLight = Color(0xFF000000)
// The light surface ladder was widened 2026-09-02 (owner: "very bad contrast
// between components"). The tiers used to step ~1.07:1 each, so a card on the
// sand background read as the same colour; they now step 1.10 to 1.12:1 and
// the highest tier sits 1.55:1 off the background. Text on that tier, the
// darkest: onSurface 9.18:1, onSurfaceVariant 5.22:1.
//
// The accents followed on 2026-12-22. Until then secondary, tertiary and error
// text measured 3.6 to 4.4:1 on the darker tiers, and the containers had been
// left at the tone of the cards: a selected row, a tonal button or an error card
// differed from the card under it by 1.01 to 1.09:1. Now every accent is at least
// 4.5:1 and outline 3:1 on every tier, and a container is 1.11:1 or more off each
// tier up to High.
val SurfaceBrightLight = Color(0xFFF5EFE4)
val SurfaceContainerLight = Color(0xFFE2D8C4)
val SurfaceContainerHighLight = Color(0xFFD8CCB4)
val SurfaceContainerHighestLight = Color(0xFFCEC1A6)
val SurfaceContainerLowLight = Color(0xFFECE4D4)
val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceDimLight = Color(0xFFC8BBA0)
val ShadowLight = Color(0xFF000000)
val ControlActivatedLight = Color(0xFFF5C4B5)
val ControlNormalLight = Color(0xFF4E463B)
val ControlHighlightLight = Color(0x1F000000)
val TextPrimaryInverseLight = Color(0xFFF1E9DC)
val TextSecondaryAndTertiaryInverseLight = Color(0xFFB4A992)
val TextPrimaryInverseDisableOnlyLight = Color(0xFFD8D0C0)
val TextSecondaryAndTertiaryInverseDisabledLight = Color(0xFFD8D0C0)
val TextHintInverseLight = Color(0xFFD8D0C0)

// ————— Dark: the in-game night —————
val PrimaryDark = Color(0xFFFFB4A0)
val OnPrimaryDark = Color(0xFF571F0E)
val PrimaryContainerDark = Color(0xFF7A2917)
val OnPrimaryContainerDark = Color(0xFFFFDBD0)
val InversePrimaryDark = Color(0xFF8F2D1A)
val SecondaryDark = Color(0xFFC4C89C)
val OnSecondaryDark = Color(0xFF2E3117)
val SecondaryContainerDark = Color(0xFF44482B)
val OnSecondaryContainerDark = Color(0xFFE0E4B8)
val TertiaryDark = Color(0xFFF2C14B)
val OnTertiaryDark = Color(0xFF3F2E00)
val TertiaryContainerDark = Color(0xFF5B4300)
val OnTertiaryContainerDark = Color(0xFFFFDF9E)
val BackgroundDark = Color(0xFF12100D)
val OnBackgroundDark = Color(0xFFE8E0D0)
val SurfaceDark = Color(0xFF12100D)
val OnSurfaceDark = Color(0xFFE8E0D0)
val SurfaceVariantDark = Color(0xFF221E18)
val OnSurfaceVariantDark = Color(0xFFC6BBA6)
val SurfaceTintDark = Color(0xFFFFB4A0)
val InverseSurfaceDark = Color(0xFFE8E0D0)
val InverseOnSurfaceDark = Color(0xFF33302A)
val ErrorDark = Color(0xFFFFB4AB)
val OnErrorDark = Color(0xFF690005)
val ErrorContainerDark = Color(0xFF93000A)
val OnErrorContainerDark = Color(0xFFFFDAD4)
val OutlineDark = Color(0xFF958A75)
val OutlineVariantDark = Color(0xFF4E463B)
val ScrimDark = Color(0xFF000000)
val SurfaceBrightDark = Color(0xFF3A352C)
val SurfaceContainerDark = Color(0xFF1C1913)
val SurfaceContainerHighDark = Color(0xFF232014)
val SurfaceContainerHighestDark = Color(0xFF2A2519)
val SurfaceContainerLowDark = Color(0xFF171410)
val SurfaceContainerLowestDark = Color(0xFF0A0908)
val SurfaceDimDark = Color(0xFF12100D)
val ShadowDark = Color(0xFF000000)
val ControlActivatedDark = Color(0xFF7A2917)
val ControlNormalDark = Color(0xFFC6BBA6)
val ControlHighlightDark = Color(0x33FFFFFF)
val TextPrimaryInverseDark = Color(0xFF33302A)
val TextSecondaryAndTertiaryInverseDark = Color(0xFF4E463B)
val TextPrimaryInverseDisableOnlyDark = Color(0xFF221E18)
val TextSecondaryAndTertiaryInverseDisabledDark = Color(0xFF221E18)
val TextHintInverseDark = Color(0xFF221E18)

// ————— Fixed roles (same in both schemes) —————
val PrimaryFixed = Color(0xFFFFDBD0)
val PrimaryFixedDim = Color(0xFFFFB4A0)
val OnPrimaryFixed = Color(0xFF3A0A02)
val OnPrimaryFixedVariant = Color(0xFF7A2917)
val SecondaryFixed = Color(0xFFE0E4B8)
val SecondaryFixedDim = Color(0xFFC4C89C)
val OnSecondaryFixed = Color(0xFF191D04)
val OnSecondaryFixedVariant = Color(0xFF44482B)
val TertiaryFixed = Color(0xFFFFDF9E)
val TertiaryFixedDim = Color(0xFFF2C14B)
val OnTertiaryFixed = Color(0xFF261A00)
val OnTertiaryFixedVariant = Color(0xFF5B4300)
val PrimaryPaletteKeyColor = Color(0xFFCE422B)
val SecondaryPaletteKeyColor = Color(0xFF6B6E4C)
val TertiaryPaletteKeyColor = Color(0xFFC9971C)
val NeutralPaletteKeyColor = Color(0xFF8A8272)
val NeutralVariantPaletteKeyColor = Color(0xFF7A7060)
val ErrorPaletteKeyColor = Color(0xFFD93A2B)
