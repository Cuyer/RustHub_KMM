package pl.cuyer.rusthub.data.network.item.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A recipe this item is an ingredient of.
 *
 * [amount] is how many of *this* item the recipe consumes; [outputAmount] is
 * how many of [name] it yields.
 */
@Serializable
data class UsedInCraftingDto(
    val name: String? = null,
    val image: String? = null,
    val amount: Int? = null,
    @SerialName("output_amount") val outputAmount: Int? = null,
)
