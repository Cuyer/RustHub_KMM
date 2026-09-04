package pl.cuyer.rusthub.data.network.item.model

import kotlinx.serialization.Serializable

/**
 * A detector that turns this item up, and where.
 *
 * The reciprocal of [DetectingDto], but inverted rather than mirrored: that one
 * groups items under a location for the detector's own page, while this is one
 * flat row per (detector, location) pair for the found item's page. So
 * [location] is a field here and not a group header, and the same location
 * recurs once per detector. The two do not share a model.
 *
 * [chance] is a 0..1 fraction, not a percentage — the same reading
 * [LootingDto.chance] has.
 */
@Serializable
data class DetectedFromDto(
    val name: String? = null,
    val image: String? = null,
    val location: String? = null,
    val amount: LootAmountDto? = null,
    val chance: Double? = null,
)
