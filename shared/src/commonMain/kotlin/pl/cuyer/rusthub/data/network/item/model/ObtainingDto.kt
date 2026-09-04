package pl.cuyer.rusthub.data.network.item.model

import kotlinx.serialization.Serializable

/**
 * One source a resource is gathered from: an animal, a node, a quarry.
 *
 * `randomized` only ships when it is true, so absent reads as "the amount is
 * exact" rather than as unknown.
 */
@Serializable
data class ObtainingDto(
    val name: String? = null,
    val image: String? = null,
    val amount: LootAmountDto? = null,
    val randomized: Boolean? = null,
)
