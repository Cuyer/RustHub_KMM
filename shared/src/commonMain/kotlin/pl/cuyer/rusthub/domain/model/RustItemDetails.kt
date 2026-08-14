package pl.cuyer.rusthub.domain.model

import kotlinx.serialization.Serializable
import androidx.compose.runtime.Immutable

@Serializable
@Immutable
data class LootAmount(val min: Int? = null, val max: Int? = null)

@Serializable
@Immutable
data class Looting(
    val from: String? = null,
    val image: String? = null,
    val chance: Double? = null,
    val amount: LootAmount? = null
)

@Serializable
@Immutable
data class LootContent(
    val spawn: String? = null,
    val image: String? = null,
    val stack: LootAmount? = null,
    val chance: Double? = null,
    val amount: LootAmount? = null,
)

@Serializable
@Immutable
data class WhereToFind(
    val place: String? = null,
    val image: String? = null,
    val amount: LootAmount? = null,
)

@Serializable
@Immutable
data class CraftingIngredient(
    val image: String? = null,
    val name: String? = null,
    val amount: Int? = null
)

@Serializable
@Immutable
data class CraftingRecipe(
    val ingredients: List<CraftingIngredient>? = null,
    val outputAmount: Int? = null,
    val outputImage: String? = null,
    val outputName: String? = null
)

@Serializable
@Immutable
data class ResearchTableCost(
    val tableImage: String? = null,
    val tableName: String? = null,
    val itemImage: String? = null,
    val itemName: String? = null,
    val itemAmount: Int? = null,
    val scrapImage: String? = null,
    val scrapName: String? = null,
    val scrapAmount: Int? = null,
    val outputImage: String? = null,
    val outputName: String? = null
)

@Serializable
@Immutable
data class TechTreeCost(
    val workbenchImage: String? = null,
    val workbenchName: String? = null,
    val scrapImage: String? = null,
    val scrapName: String? = null,
    val scrapAmount: Int? = null,
    val outputName: String? = null
)

@Serializable
@Immutable
data class Crafting(
    val craftingRecipe: CraftingRecipe? = null,
    val researchTableCost: ResearchTableCost? = null,
    val techTreeCost: TechTreeCost? = null
)

@Serializable
@Immutable
data class TableRecipeIngredient(
    val image: String? = null,
    val name: String? = null,
    val amount: Int? = null,
)

@Serializable
@Immutable
data class TableRecipe(
    val tableImage: String? = null,
    val tableName: String? = null,
    val ingredients: List<TableRecipeIngredient>? = null,
    val outputImage: String? = null,
    val outputName: String? = null,
    val outputAmount: Int? = null,
    val totalCost: List<TableRecipeIngredient>? = null,
)

@Serializable
@Immutable
data class RecyclerOutput(
    val image: String? = null,
    val name: String? = null,
    val amount: Double? = null
)

/**
 * One recycling machine and what it gives back.
 *
 * [key] is the payload slug (`safezone_recycler`, `radtown_recycler`,
 * `shredder_powered`, ...) and is the stable identity used for list keys and
 * for looking up a translated title; [name] is the display name shipped with
 * the payload and is the fallback for machines the app has no string for.
 */
@Serializable
@Immutable
data class Recycler(
    val key: String,
    val name: String? = null,
    val image: String? = null,
    val guarantedOutput: List<RecyclerOutput>? = null,
    val extraChanceOutput: List<RecyclerOutput>? = null
)

@Serializable
@Immutable
data class StartingItem(
    val icon: String? = null,
    val name: String? = null
)

@Serializable
@Immutable
data class RaidCalculatorItem(
    val icon: String? = null,
    val name: String? = null,
    val amount: Int? = null
)

@Serializable
@Immutable
data class RaidCalculatorResource(
    val icon: String? = null,
    val name: String? = null,
    val amount: Int? = null,
    val mixingTableAmount: Int? = null
)

@Serializable
@Immutable
data class RaidCalculatorEntry(
    val startingItem: StartingItem? = null,
    val timeToRaid: Int? = null,
    val amount: List<RaidCalculatorItem>? = null,
    val rawMaterialCost: List<RaidCalculatorResource>? = null
)

@Serializable
@Immutable
data class RaidTool(
    val icon: String? = null,
    val name: String? = null,
    val slug: String? = null,
    val id: String? = null,
)

@Serializable
@Immutable
data class RaidBullet(
    val id: String? = null,
    val name: String? = null,
    val slug: String? = null,
)

@Serializable
@Immutable
data class RaidCostResource(
    val icon: String? = null,
    val name: String? = null,
    val slug: String? = null,
    val amount: Double? = null,
    val mixingTableAmount: Double? = null,
)

@Serializable
@Immutable
data class RaidingCostEntry(
    val raidTool: RaidTool? = null,
    val bullet: RaidBullet? = null,
    val amount: Double? = null,
    val timeToRaid: Int? = null,
    val damageType: String? = null,
    val extraInfoKey: String? = null,
    val raidCost: List<RaidCostResource>? = null,
    val rawMaterialCost: List<RaidCostResource>? = null,
)

@Serializable
@Immutable
data class RaidingCosts(
    val explosive: List<RaidingCostEntry>? = null,
    val bullet: List<RaidingCostEntry>? = null,
    val melee: List<RaidingCostEntry>? = null,
)

@Serializable
@Immutable
data class Raiding(
    val raidCalculator: List<RaidCalculatorEntry>? = null,
    val raidingCosts: RaidingCosts? = null,
)
