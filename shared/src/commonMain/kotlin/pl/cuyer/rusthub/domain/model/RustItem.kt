package pl.cuyer.rusthub.domain.model

import kotlinx.serialization.Serializable
import androidx.compose.runtime.Immutable

@Serializable
@Immutable
data class RustItem(
    val slug: String? = null,
    val url: String? = null,
    val name: String? = null,
    val description: String? = null,
    val image: String? = null,
    val stackSize: Int? = null,
    val health: Int? = null,
    val attributes: List<ItemAttribute>? = null,
    val categories: List<ItemCategory>? = null,
    val looting: List<Looting>? = null,
    val lootContents: List<LootContent>? = null,
    val whereToFind: List<WhereToFind>? = null,
    val crafting: Crafting? = null,
    val tableRecipe: TableRecipe? = null,
    val recycling: List<Recycler>? = null,
    val raiding: Raiding? = null,
    val obtaining: List<Obtaining>? = null,
    val usedInCrafting: List<UsedInCrafting>? = null,
    val detecting: List<Detecting>? = null,
    val detectedFrom: List<DetectedFrom>? = null,
    val storage: ItemStorage? = null,
    val io: ItemIo? = null,
    val shortName: String? = null,
    val id: Long? = null,
    val iconUrl: String? = null,
    val mechanics: ReferenceMechanics? = null,
    val language: Language? = null,
)
