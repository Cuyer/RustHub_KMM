package pl.cuyer.rusthub.data.network.item.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RaidingDto(
    val raidCalculator: List<RaidCalculatorEntryDto>? = null,
    val raidingCosts: RaidingCostsDto? = null,
)

@Serializable
data class RaidCalculatorEntryDto(
    val startingItem: StartingItemDto? = null,
    val timeToRaid: Int? = null,
    val amount: List<RaidItemDto>? = null,
    val rawMaterialCost: List<RaidResourceDto>? = null,
)

@Serializable
data class RaidingCostsDto(
    val explosive: List<RaidingCostEntryDto>? = null,
    val bullet: List<RaidingCostEntryDto>? = null,
    val melee: List<RaidingCostEntryDto>? = null,
)

@Serializable
data class RaidingCostEntryDto(
    val raidTool: RaidToolDto? = null,
    val bullet: RaidBulletDto? = null,
    val amount: Double? = null,
    val timeToRaid: Int? = null,
    val damageType: String? = null,
    val extraInfoKey: String? = null,
    val raidCost: List<RaidCostResourceDto>? = null,
    val rawMaterialCost: List<RaidCostResourceDto>? = null,
)

@Serializable
data class RaidToolDto(
    val icon: String? = null,
    val name: String? = null,
    val slug: String? = null,
    val id: String? = null,
)

@Serializable
data class RaidBulletDto(
    val id: String? = null,
    val name: String? = null,
    val slug: String? = null,
)

@Serializable
data class RaidCostResourceDto(
    val icon: String? = null,
    val name: String? = null,
    val slug: String? = null,
    val amount: Double? = null,
    @SerialName("mixingTableAmount") val mixingTableAmount: Double? = null,
)
