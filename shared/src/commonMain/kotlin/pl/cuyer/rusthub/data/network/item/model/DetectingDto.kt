package pl.cuyer.rusthub.data.network.item.model

import kotlinx.serialization.Serializable

/** What a metal detector turns up, grouped by the location it is used in. */
@Serializable
data class DetectingDto(
    val location: String? = null,
    val items: List<DetectingItemDto>? = null,
)

@Serializable
data class DetectingItemDto(
    val name: String? = null,
    val image: String? = null,
    val amount: LootAmountDto? = null,
)
