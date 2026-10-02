package pl.cuyer.rusthub.data.network.item.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import pl.cuyer.rusthub.data.network.item.model.ItemCategoryDto
import pl.cuyer.rusthub.data.network.item.model.ItemLanguageDto
import pl.cuyer.rusthub.data.network.item.model.LootingDto
import pl.cuyer.rusthub.data.network.item.model.CraftingDto
import pl.cuyer.rusthub.data.network.item.model.RecyclerDto
import pl.cuyer.rusthub.data.network.item.model.RaidingDto
import pl.cuyer.rusthub.data.network.item.model.LootContentDto
import pl.cuyer.rusthub.data.network.item.model.WhereToFindDto
import pl.cuyer.rusthub.data.network.item.model.TableRecipeDto
import pl.cuyer.rusthub.data.network.item.model.ObtainingDto
import pl.cuyer.rusthub.data.network.item.model.UsedInCraftingDto
import pl.cuyer.rusthub.data.network.item.model.DetectingDto
import pl.cuyer.rusthub.data.network.item.model.DetectedFromDto
import pl.cuyer.rusthub.data.network.item.model.ItemStorageDto
import pl.cuyer.rusthub.data.network.item.model.ItemIoDto

@Serializable
data class RustItemDto(
    val slug: String? = null,
    val url: String? = null,
    val name: String? = null,
    val description: String? = null,
    val image: String? = null,
    @SerialName("stack_size") val stackSize: Int? = null,
    val health: Int? = null,
    val attributes: Map<String, String>? = null,
    val categories: List<ItemCategoryDto>? = null,
    val looting: List<LootingDto>? = null,
    @SerialName("loot_contents") val lootContents: List<LootContentDto>? = null,
    @SerialName("where_to_find") val whereToFind: List<WhereToFindDto>? = null,
    val crafting: CraftingDto? = null,
    @SerialName("table_recipe") val tableRecipe: TableRecipeDto? = null,
    /**
     * Keyed by recycler slug (`safezone_recycler`, `radtown_recycler`,
     * `shredder_powered`, ...). The set of recyclers is open-ended, so this is a
     * map rather than a fixed pair of fields. The previous payload shape
     * (`safezoneRecycler` / `radtownRecycler` object keys) decodes into the same
     * map, which keeps older cached responses readable.
     */
    val recycling: Map<String, RecyclerDto>? = null,
    val raiding: RaidingDto? = null,
    val obtaining: List<ObtainingDto>? = null,
    @SerialName("used_in_crafting") val usedInCrafting: List<UsedInCraftingDto>? = null,
    val detecting: List<DetectingDto>? = null,
    @SerialName("detected_from") val detectedFrom: List<DetectedFromDto>? = null,
    val storage: ItemStorageDto? = null,
    val io: ItemIoDto? = null,
    @SerialName("short_name") val shortName: String? = null,
    val id: Long? = null,
    @SerialName("icon_url") val iconUrl: String? = null,
    val mechanics: JsonElement? = null,
    val language: ItemLanguageDto? = null,
)
