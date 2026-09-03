package pl.cuyer.rusthub.ui.feature.monument

import androidx.compose.ui.unit.dp

/**
 * Height every "preview image inside a card" slot on the monument detail pages reserves.
 *
 * The maps, the legend, the CCTV stills, the NPC photos, the vending-machine photos and the
 * rentable previews all fill the same role, so they share one height instead of the four
 * different hard-coded values (200/240/300 dp) they used to declare independently.
 */
internal val MonumentPreviewImageHeight = 240.dp
