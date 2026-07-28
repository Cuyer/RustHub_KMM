package pl.cuyer.rusthub.android.theme

import androidx.compose.ui.graphics.Color

// Semantic colors with no Material color-scheme role. Single source of truth —
// never inline these hex values in screens.

val StatusOnline = Color(0xFF008939)
val StatusOffline = Color(0xFFEA1B0C)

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
