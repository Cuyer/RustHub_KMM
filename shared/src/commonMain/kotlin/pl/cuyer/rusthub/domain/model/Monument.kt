@file:UseSerializers(ImmutableListSerializer::class)

package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import pl.cuyer.rusthub.domain.serialization.ImmutableListSerializer

@Serializable
@Immutable
data class Monument(
    val name: String? = null,
    val slug: String? = null,
    val iconUrl: String? = null,
    @SerialName("mapUrl") val mapUrls: List<String>? = null,
    val attributes: MonumentAttributes? = null,
    val spawns: MonumentSpawns? = null,
    @SerialName("cctvCameras") val cctvCameras: List<CctvCamera>? = null,
    @SerialName("usableEntities") val usableEntities: List<UsableEntity>? = null,
    /** The no-build volumes the monument projects. Same shape as [usableEntities]. */
    val blockers: List<UsableEntity>? = null,
    val npcs: List<MonumentNpc>? = null,
    val vendingMachines: List<VendingShop>? = null,
    val renting: List<RentingType>? = null,
    val mining: Mining? = null,
    val puzzles: List<MonumentPuzzle>? = null,
    val mechanics: ReferenceMechanics? = null,
    val language: Language = Language.ENGLISH
)

@Serializable
@Immutable
data class MonumentAttributes(
    val type: MonumentType? = null,
    val isSafezone: Boolean? = null,
    val hasTunnelEntrance: Boolean? = null,
    val hasChinookDropZone: Boolean? = null,
    val allowsPatrolHeliCrash: Boolean? = null,
    val recyclers: Int? = null,
    val barrels: Int? = null,
    val crates: Int? = null,
    val scientists: Int? = null,
    val medianRadiationLevel: Double? = null,
    val maxRadiationLevel: Double? = null,
    val hasRadiation: Boolean? = null
)

@Serializable
@Immutable
data class MonumentSpawns(
    val container: List<SpawnGroup>? = null,
    val collectable: List<SpawnGroup>? = null,
    val scientist: List<SpawnGroup>? = null,
    val vehicle: List<SpawnGroup>? = null,
    val other: List<SpawnGroup>? = null
)

@Serializable
@Immutable
data class SpawnGroup(
    val options: List<SpawnOption>? = null,
    val amount: Int? = null,
    val randomized: Boolean? = null,
    val respawn: String? = null
)

@Serializable
@Immutable
data class SpawnOption(
    val name: String? = null,
    val chance: Double? = null,
    val image: String? = null,
    val randomized: Boolean? = null
)

/**
 * [randomized] marks a camera whose code ends in `*` placeholders
 * ("AUXPOWER****"): the trailing characters differ per server, so the row has
 * no fixed code to copy and no [image] to preview.
 */
@Serializable
@Immutable
data class CctvCamera(
    val identifier: String? = null,
    val image: String? = null,
    val randomized: Boolean? = null
)

@Serializable
@Immutable
data class UsableEntity(
    val name: String? = null,
    val amount: Int? = null,
    val image: String? = null
)

@Serializable
@Immutable
data class MonumentNpc(
    val name: String? = null,
    val image: String? = null,
    val photo: String? = null,
    val missions: ImmutableList<NpcMission>? = null
)

@Serializable
@Immutable
data class NpcMission(
    val name: String? = null,
    val image: String? = null
)

@Serializable
@Immutable
data class VendingShop(
    val name: String? = null,
    val photo: String? = null,
    val items: List<VendingOffer>? = null
)

@Serializable
@Immutable
data class VendingOffer(
    val forSale: VendingItem? = null,
    val cost: VendingItem? = null,
    val restock: String? = null
)

@Serializable
@Immutable
data class VendingItem(
    val name: String? = null,
    val amount: Int? = null,
    val image: String? = null
)

@Serializable
@Immutable
data class RentingType(
    val type: String? = null,
    val name: String? = null,
    val image: String? = null,
    val purchaseCost: RentingCost? = null,
    val rentCostPerDay: RentingCost? = null,
    val unitsAvailable: Int? = null,
    val storageSlots: Int? = null,
    val entities: List<UsableEntity>? = null
)

@Serializable
@Immutable
data class RentingCost(
    val name: String? = null,
    val amount: Int? = null,
    val image: String? = null
)

@Serializable
@Immutable
data class Mining(
    val item: MiningItem? = null,
    val productionItems: List<MiningProduction>? = null,
    val productionItemsAreChoices: Boolean? = null,
    val timePerFuelSeconds: Int? = null
)

@Serializable
@Immutable
data class MiningItem(
    val name: String? = null,
    val amount: Int? = null,
    val image: String? = null
)

@Serializable
@Immutable
data class MiningProduction(
    val name: String? = null,
    val amount: Int? = null,
    val image: String? = null
)

@Serializable
@Immutable
data class MonumentPuzzle(
    val needToBring: List<PuzzleRequirement>? = null,
    val needToActivate: List<PuzzleRequirement>? = null,
    val entities: List<List<SpawnGroup>>? = null
)

@Serializable
@Immutable
data class PuzzleRequirement(
    val name: String? = null,
    val amount: Int? = null,
    val image: String? = null
)

@Serializable
@Immutable
enum class MonumentType {
    @SerialName("Small") SMALL,
    @SerialName("Safe Zones") SAFE_ZONES,
    @SerialName("Oceanside") OCEANSIDE,
    @SerialName("Medium") MEDIUM,
    @SerialName("Roadside") ROADSIDE,
    @SerialName("Offshore") OFFSHORE,
    @SerialName("Deep Sea") DEEP_SEA,
    @SerialName("Large") LARGE
}

@Serializable
@Immutable
enum class MonumentSyncState { PENDING, DONE }
