package pl.cuyer.rusthub.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

// Semantic colors with no Material color-scheme role. Single source of truth —
// never inline these hex values in screens.
//
// Contrast ratios in the comments below are WCAG 2.1 (relative luminance,
// sRGB) against this app's own scheme values from Color.kt:
//   light  surface #F5EFE4  surfaceContainer #E9E1D1  surfaceContainerLow #EFE8DA
//          surfaceContainerHigh #E3DAC8  primaryContainer #F5C4B5
//   dark   surface #12100D  surfaceContainer #1C1913  surfaceContainerLow #171410
//          surfaceContainerHigh #232014  primaryContainer #7A2917
// Text targets 4.5:1 (WCAG 1.4.3); meaningful graphics target 3:1 (1.4.11).

/**
 * Whether the *app* is currently rendering its dark scheme.
 *
 * Deliberately not `isSystemInDarkTheme()`: the theme is a user preference
 * (Theme.LIGHT / DARK / SYSTEM) resolved before [RustHubTheme], so on a
 * light-mode phone with Dark forced in Settings the OS flag is the opposite of
 * what is actually on screen — which used to hand every accessor below the
 * wrong variant and put a light-theme colour on a charcoal card. Reading it
 * back off the resolved scheme is correct under a forced theme and under
 * Material You dynamic colour alike.
 */
@Composable
internal fun isAppInDarkTheme(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < 0.5f

// Legacy single-theme values (both measured ~3.9:1 on the card surfaces of
// BOTH schemes). Kept for any non-composable callers; composables use the
// theme-aware accessors below.
val StatusOnline = Color(0xFF008939)
val StatusOffline = Color(0xFFEA1B0C)

private val StatusOnlineLight = Color(0xFF336019)   // 5.25:1 on surfaceContainer, 4.67:1 on surfaceContainerHigh (light ladder widened 2026-09-02)
private val StatusOnlineDark = Color(0xFF8FC255)    // 8.4:1 on charcoal cards
private val StatusOfflineLight = Color(0xFFA8150A)  // 5.35:1 on surfaceContainer, 4.76:1 on surfaceContainerHigh
private val StatusOfflineDark = Color(0xFFFF7B66)   // 6.9:1 on charcoal cards

@Composable
fun statusOnlineColor(): Color =
    if (isAppInDarkTheme()) StatusOnlineDark else StatusOnlineLight

@Composable
fun statusOfflineColor(): Color =
    if (isAppInDarkTheme()) StatusOfflineDark else StatusOfflineLight

// Steam persona states (PresenceTimelineBar / raid feature). Rendered both as a
// 12dp timeline band and as the state label's text colour inside AppListItem,
// whose container is surfaceContainerHigh — so every value here clears 4.5:1 on
// surfaceContainerHigh in its own scheme, not just the 3:1 graphics floor.
//
// The seven states cannot also be 3:1 from EACH OTHER: colours that all sit
// between 4.5:1 and ~10:1 against one background are at most ~2.2:1 apart. The
// non-colour alternative is what actually carries the meaning — the bar exposes
// a collapsed run-by-run contentDescription (PresenceTimelineBar), the legend
// spells every state out, and the summary line repeats the totals as text. What
// the pairs below do fix is the two worst confusions: Away vs Snooze went from
// 1.15:1 to 1.65:1 (light) / 2.03:1 (dark), and the deuteranopia-prone
// Online/Busy pair from 1.00:1 to 1.36:1 (light) / 1.77:1 (dark), where red is
// now consistently the darker of the two.
@Immutable
data class PersonaColors(
    val online: Color,
    val busy: Color,
    val away: Color,
    val snooze: Color,
    val lookingToTrade: Color,
    val lookingToPlay: Color,
    val offline: Color,
)

private val PersonaColorsLight = PersonaColors(
    online = Color(0xFF1E6B33),          // 4.72:1 on surfaceContainerHigh (was #4CAF50, 2.00:1)
    busy = Color(0xFF8F1D16),            // 6.42:1 on surfaceContainerHigh (was #F44336, 2.65:1)
    away = Color(0xFF7A5000),            // 5.09:1 on surfaceContainerHigh (was #FFC107, 1.17:1)
    snooze = Color(0xFF5E2A00),          // 8.37:1 on surfaceContainerHigh (was #FFB74D, 1.25:1)
    lookingToTrade = Color(0xFF14568F),  // 5.49:1 on surfaceContainerHigh (was #64B5F6, 1.60:1)
    lookingToPlay = Color(0xFF5B3FA8),   // 5.56:1 on surfaceContainerHigh (was #9575CD, 2.65:1)
    offline = Color(0xFF5C574E),         // 5.17:1 on surfaceContainerHigh (was #757575, 3.32:1)
)

private val PersonaColorsDark = PersonaColors(
    online = Color(0xFF8FE39B),          // 10.58:1 on surfaceContainerHigh
    busy = Color(0xFFFF6F61),            //  5.98:1 on surfaceContainerHigh
    away = Color(0xFFF5C542),            // 10.05:1 on surfaceContainerHigh
    snooze = Color(0xFFC97B33),          //  4.94:1 on surfaceContainerHigh
    lookingToTrade = Color(0xFF7FC2FF),  //  8.59:1 on surfaceContainerHigh
    lookingToPlay = Color(0xFFC3A9FF),   //  8.10:1 on surfaceContainerHigh
    offline = Color(0xFFA79C8B),         //  6.03:1 on surfaceContainerHigh
)

@Composable
fun personaColors(): PersonaColors =
    if (isAppInDarkTheme()) PersonaColorsDark else PersonaColorsLight

// The word naming the paid tier on the paywall. The single bright gold was
// unreadable on the light scheme — 1.06:1 on the unselected card and 1.13:1 on
// the selected one, i.e. invisible. Dark keeps the original gold, which already
// measured well; light drops to the same hue at bronze value.
private val SubscriptionGoldLight = Color(0xFF6B4E00) // 5.95:1 on surfaceContainer, 4.95:1 on primaryContainer
private val SubscriptionGoldDark = Color(0xFFFDDA0D)  // 12.70:1 on surfaceContainer, 7.05:1 on primaryContainer

@Composable
fun subscriptionGoldColor(): Color =
    if (isAppInDarkTheme()) SubscriptionGoldDark else SubscriptionGoldLight

// The 3-4dp rust rail on section headings and [AppLabel]. Decorative, so the
// 3:1 graphics floor applies rather than 4.5:1 — but the single value read as
// near-black on the charcoal scheme (2.67:1 and falling), so dark gets a lifted
// rust that still reads as the same accent.
private val LabelAccentLight = Color(0xFFAB2915) // 5.43:1 on surfaceContainerLow, 4.32:1 on surfaceContainerHigh
private val LabelAccentDark = Color(0xFFE5644B)  // 5.47:1 on surfaceContainerLow, 4.86:1 on surfaceContainerHigh

@Composable
fun labelAccentColor(): Color =
    if (isAppInDarkTheme()) LabelAccentDark else LabelAccentLight

// Server-supplied rich text: the <t> tag highlight in server descriptions. This
// is body text, so 4.5:1 — the old single teal measured 3.72:1 light / 4.04:1
// dark on surfaceContainerLow and failed in both.
private val RichTextHighlightLight = Color(0xFF006052) // 5.94:1 on surfaceContainerLow
private val RichTextHighlightDark = Color(0xFF4FD6C4)  // 10.27:1 on surfaceContainerLow

@Composable
fun richTextHighlightColor(): Color =
    if (isAppInDarkTheme()) RichTextHighlightDark else RichTextHighlightLight

// Farming gene chips. Deliberately fixed instead of mapped onto the primary and
// error roles: under Material You those follow the user's wallpaper, so a
// "good" gene would render in an arbitrary hue while a "bad" one stayed red —
// losing the green-good / red-bad reading the game itself uses. These are dark
// enough to carry [GeneOnContainer] in both the light and dark scheme.
val GeneBeneficialContainer = Color(0xFF2E6F40)          // 5.56:1 with GeneOnContainer
// Was #3F9557, which carried GeneOnContainer at only 3.41:1 — the one selected
// chip state below the 4.5:1 text floor. Same hue, one step darker.
val GeneBeneficialContainerSelected = Color(0xFF337B47)  // 4.74:1 with GeneOnContainer
val GeneHarmfulContainer = Color(0xFF8E2A22)             // 7.69:1 with GeneOnContainer
val GeneHarmfulContainerSelected = Color(0xFFB33A30)     // 5.40:1 with GeneOnContainer
val GeneOnContainer = Color(0xFFF5F5F5)

val VkBrand = Color(0xFF0077FF)
