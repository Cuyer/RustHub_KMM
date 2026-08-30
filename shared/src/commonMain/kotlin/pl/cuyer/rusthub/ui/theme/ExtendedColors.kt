package pl.cuyer.rusthub.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Semantic colors with no Material color-scheme role. Single source of truth —
// never inline these hex values in screens.

// Legacy single-theme values (both measured ~3.9:1 on the card surfaces of
// BOTH schemes). Kept for any non-composable callers; composables use the
// theme-aware accessors below.
val StatusOnline = Color(0xFF008939)
val StatusOffline = Color(0xFFEA1B0C)

private val StatusOnlineLight = Color(0xFF3E6B21)   // 4.5:1 on sand cards
private val StatusOnlineDark = Color(0xFF8FC255)    // 8.4:1 on charcoal cards
private val StatusOfflineLight = Color(0xFFB3170B)  // 5.0:1 on sand cards
private val StatusOfflineDark = Color(0xFFFF7B66)   // 6.9:1 on charcoal cards

@Composable
fun statusOnlineColor(): Color =
    if (isSystemInDarkTheme()) StatusOnlineDark else StatusOnlineLight

@Composable
fun statusOfflineColor(): Color =
    if (isSystemInDarkTheme()) StatusOfflineDark else StatusOfflineLight

// Steam persona states (PresenceTimelineBar / raid feature).
val PersonaOnline = Color(0xFF4CAF50)
val PersonaBusy = Color(0xFFF44336)
val PersonaAway = Color(0xFFFFC107)
val PersonaSnooze = Color(0xFFFFB74D)
val PersonaLookingToTrade = Color(0xFF64B5F6)
val PersonaLookingToPlay = Color(0xFF9575CD)
val PersonaOffline = Color(0xFF757575)

val SubscriptionGold = Color(0xFFFDDA0D)
val LabelAccent = Color(0xFFAB2915)
val VkBrand = Color(0xFF0077FF)

// Server-supplied rich text: the <t> tag highlight in server descriptions.
val RichTextHighlight = Color(0xFF008578)

// Farming gene chips. Deliberately fixed instead of mapped onto the primary and
// error roles: under Material You those follow the user's wallpaper, so a
// "good" gene would render in an arbitrary hue while a "bad" one stayed red —
// losing the green-good / red-bad reading the game itself uses. These are dark
// enough to carry [GeneOnContainer] in both the light and dark scheme.
val GeneBeneficialContainer = Color(0xFF2E6F40)
val GeneBeneficialContainerSelected = Color(0xFF3F9557)
val GeneHarmfulContainer = Color(0xFF8E2A22)
val GeneHarmfulContainerSelected = Color(0xFFB33A30)
val GeneOnContainer = Color(0xFFF5F5F5)
