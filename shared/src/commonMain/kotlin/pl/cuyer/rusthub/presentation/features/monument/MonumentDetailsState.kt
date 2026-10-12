package pl.cuyer.rusthub.presentation.features.monument

import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.attributes
import pl.cuyer.rusthub.blockers
import pl.cuyer.rusthub.cctv_cameras
import pl.cuyer.rusthub.map
import pl.cuyer.rusthub.mining
import pl.cuyer.rusthub.npcs
import pl.cuyer.rusthub.puzzles
import pl.cuyer.rusthub.renting
import pl.cuyer.rusthub.spawns
import pl.cuyer.rusthub.usable_entities
import pl.cuyer.rusthub.vending_machines
import pl.cuyer.rusthub.domain.model.CctvCamera
import pl.cuyer.rusthub.domain.model.Language
import pl.cuyer.rusthub.domain.model.Monument
import pl.cuyer.rusthub.domain.model.MonumentNpc
import pl.cuyer.rusthub.domain.model.MonumentPuzzle
import pl.cuyer.rusthub.domain.model.MonumentSpawns
import pl.cuyer.rusthub.domain.model.PuzzleRequirement
import pl.cuyer.rusthub.domain.model.RentingType
import pl.cuyer.rusthub.domain.model.SpawnGroup
import pl.cuyer.rusthub.domain.model.SpawnOption
import pl.cuyer.rusthub.domain.model.UsableEntity
import pl.cuyer.rusthub.domain.model.VendingShop
import pl.cuyer.rusthub.presentation.model.DetailUi
import pl.cuyer.rusthub.presentation.features.mechanics.MechanicsPageUi
import pl.cuyer.rusthub.domain.model.Mining as MonumentMiningModel

@Immutable
data class MonumentDetailsState(
    val monument: Monument? = null,
    val isLoading: Boolean = true,
    val slug: String? = null,
    val language: Language? = null,
    val attributeDetails: ImmutableList<DetailUi> = persistentListOf(),
    val pages: ImmutableList<MonumentDetailsPageUi> = persistentListOf(),
)

sealed interface MonumentDetailsAction {
    data object OnRetry : MonumentDetailsAction
    data object OnForeground : MonumentDetailsAction
    data class OnLanguageChange(val language: Language) : MonumentDetailsAction
}

/**
 * One page of the monument details pager.
 *
 * @param title the tab label.
 * @param count how many entries the page holds, or `null` when the page is not a collection and a
 * number would be meaningless. Attributes is a fixed fact sheet, Mining is a single machine, and
 * Map is one illustration plus its legend - a "1" against those would say nothing, while a "12"
 * against Spawns or Vending machines is exactly what a player is deciding between when they pick a
 * tab. Each variant derives its own count from the data it already carries, so the badge cannot
 * drift away from the list it describes.
 */
@Immutable
sealed class MonumentDetailsPageUi(
    val title: StringResource,
    val count: Int? = null,
) {
    @Immutable
    data class Mechanics(val content: MechanicsPageUi) :
        MonumentDetailsPageUi(content.title)

    @Immutable
    data class Map(val mapUrls: ImmutableList<String>) :
        MonumentDetailsPageUi(SharedRes.strings.map)
    @Immutable
    data class Attributes(val details: ImmutableList<DetailUi>) :
        MonumentDetailsPageUi(SharedRes.strings.attributes)
    @Immutable
    data class Spawns(val spawns: MonumentSpawnsUi) :
        MonumentDetailsPageUi(SharedRes.strings.spawns, spawns.groupCount)
    @Immutable
    data class CctvCameras(val cameras: ImmutableList<CctvCamera>) :
        MonumentDetailsPageUi(SharedRes.strings.cctv_cameras, cameras.size)
    @Immutable
    data class UsableEntities(val entities: ImmutableList<UsableEntity>) :
        MonumentDetailsPageUi(SharedRes.strings.usable_entities, entities.size)

    /**
     * The no-build volumes the monument projects. Same shape as
     * [UsableEntities] - name, icon, count - so it renders through the same
     * page rather than getting a near-identical one of its own.
     */
    @Immutable
    data class Blockers(val blockers: ImmutableList<UsableEntity>) :
        MonumentDetailsPageUi(SharedRes.strings.blockers, blockers.size)
    @Immutable
    data class Npcs(val npcs: ImmutableList<MonumentNpc>) :
        MonumentDetailsPageUi(SharedRes.strings.npcs, npcs.size)
    @Immutable
    data class VendingMachines(val shops: ImmutableList<VendingShop>) :
        MonumentDetailsPageUi(SharedRes.strings.vending_machines, shops.size)
    @Immutable
    data class Renting(val types: ImmutableList<RentingType>) :
        MonumentDetailsPageUi(SharedRes.strings.renting, types.size)

    @Immutable
    data class MiningSection(val mining: MonumentMiningModel) :
        MonumentDetailsPageUi(SharedRes.strings.mining)
    @Immutable
    data class PuzzlesSection(val puzzles: ImmutableList<MonumentPuzzleUi>) :
        MonumentDetailsPageUi(SharedRes.strings.puzzles, puzzles.size)
}

/**
 * A single entry of the details tab row.
 *
 * The tab row only ever needs the label and the badge, so it collects those instead of holding
 * the whole page: a pager page can be several hundred rows of spawn tables, and the row would
 * otherwise recompose whenever any of that changed.
 */
@Immutable
data class MonumentDetailsTabUi(
    val title: StringResource,
    val count: Int?,
)

internal fun List<MonumentDetailsPageUi>.toMonumentDetailsTabs():
    ImmutableList<MonumentDetailsTabUi> {
    return map { page -> MonumentDetailsTabUi(title = page.title, count = page.count) }
        .toImmutableList()
}

@Immutable
data class MonumentPuzzleUi(
    val needToBring: ImmutableList<PuzzleRequirement> = persistentListOf(),
    val needToActivate: ImmutableList<PuzzleRequirement> = persistentListOf(),
    val entityGroups: ImmutableList<SpawnGroupUi> = persistentListOf(),
)

@Immutable
data class MonumentSpawnsUi(
    val container: ImmutableList<SpawnGroupUi> = persistentListOf(),
    val collectable: ImmutableList<SpawnGroupUi> = persistentListOf(),
    val scientist: ImmutableList<SpawnGroupUi> = persistentListOf(),
    val vehicle: ImmutableList<SpawnGroupUi> = persistentListOf(),
    val other: ImmutableList<SpawnGroupUi> = persistentListOf(),
) {
    /**
     * Every spawn group across the five buckets. The page renders the buckets one after another
     * under their own headings, so the number a player sees on the tab has to be the total, not
     * the size of any one bucket.
     */
    val groupCount: Int
        get() = container.size + collectable.size + scientist.size + vehicle.size + other.size

    val hasRandomized: Boolean
        get() = container.any { it.randomized == true } ||
            collectable.any { it.randomized == true } ||
            scientist.any { it.randomized == true } ||
            vehicle.any { it.randomized == true } ||
            other.any { it.randomized == true }
}

@Immutable
data class SpawnGroupUi(
    val key: String,
    val options: ImmutableList<SpawnOptionUi> = persistentListOf(),
    val amount: Int? = null,
    val randomized: Boolean? = null,
    val respawn: String? = null,
)

@Immutable
data class SpawnOptionUi(
    val key: String,
    val name: String? = null,
    val chance: Double? = null,
    val image: String? = null,
    val randomized: Boolean? = null,
)

internal fun Monument.toMonumentDetailsPages(
    attributeDetails: ImmutableList<DetailUi>,
    mechanicsPages: ImmutableList<MechanicsPageUi> = persistentListOf(),
): ImmutableList<MonumentDetailsPageUi> {
    return buildList {
        attributeDetails.takeIf { it.isNotEmpty() }
            ?.let { add(MonumentDetailsPageUi.Attributes(it)) }
        mechanicsPages.forEach { add(MonumentDetailsPageUi.Mechanics(it)) }
        spawns?.takeIf { it.hasContent() }?.let { add(MonumentDetailsPageUi.Spawns(it.toUi())) }
        renting?.takeIf { it.isNotEmpty() }
            ?.let { add(MonumentDetailsPageUi.Renting(it.toImmutableList())) }
        npcs?.takeIf { it.isNotEmpty() }
            ?.let { add(MonumentDetailsPageUi.Npcs(it.toImmutableList())) }
        vendingMachines?.takeIf { it.isNotEmpty() }
            ?.let { add(MonumentDetailsPageUi.VendingMachines(it.toImmutableList())) }
        cctvCameras?.takeIf { it.isNotEmpty() }
            ?.let { add(MonumentDetailsPageUi.CctvCameras(it.toImmutableList())) }
        usableEntities?.takeIf { it.isNotEmpty() }
            ?.let { add(MonumentDetailsPageUi.UsableEntities(it.toImmutableList())) }
        blockers?.takeIf { it.isNotEmpty() }
            ?.let { add(MonumentDetailsPageUi.Blockers(it.toImmutableList())) }
        mining?.takeIf { it.hasContent() }?.let { add(MonumentDetailsPageUi.MiningSection(it)) }
        puzzles
            ?.map(MonumentPuzzle::toUi)
            ?.takeIf { it.isNotEmpty() }
            ?.let { add(MonumentDetailsPageUi.PuzzlesSection(it.toImmutableList())) }
        mapUrls?.takeIf { it.isNotEmpty() }
            ?.let { add(MonumentDetailsPageUi.Map(it.toImmutableList())) }
    }.toImmutableList()
}

private fun MonumentPuzzle.toUi(): MonumentPuzzleUi {
    return MonumentPuzzleUi(
        needToBring = needToBring.orEmpty().toImmutableList(),
        needToActivate = needToActivate.orEmpty().toImmutableList(),
        entityGroups = entities.orEmpty().flatten().toSpawnGroupUi("puzzle")
    )
}

private fun MonumentSpawns.toUi(): MonumentSpawnsUi {
    return MonumentSpawnsUi(
        container = container.toSpawnGroupUi("container"),
        collectable = collectable.toSpawnGroupUi("collectable"),
        scientist = scientist.toSpawnGroupUi("scientist"),
        vehicle = vehicle.toSpawnGroupUi("vehicle"),
        other = other.toSpawnGroupUi("other"),
    )
}

private fun List<SpawnGroup>?.toSpawnGroupUi(section: String): ImmutableList<SpawnGroupUi> {
    return orEmpty()
        .mapIndexed { index, group ->
            SpawnGroupUi(
                key = group.key(section, index),
                options = group.options.orEmpty()
                    .mapIndexed { optionIndex, option ->
                        option.toUi("$section-$index-$optionIndex")
                    }
                    .toImmutableList(),
                amount = group.amount,
                randomized = group.randomized,
                respawn = group.respawn,
            )
        }
        .toImmutableList()
}

private fun SpawnGroup.key(section: String, index: Int): String {
    val optionsKey = options.orEmpty().joinToString("|") { option ->
        "${option.name.orEmpty()}:${option.image.orEmpty()}:${option.chance}:${option.randomized}"
    }
    return "$section-$index-$amount-$randomized-$respawn-$optionsKey"
}

private fun SpawnOption.toUi(prefix: String): SpawnOptionUi {
    return SpawnOptionUi(
        key = "$prefix-${name.orEmpty()}-${image.orEmpty()}-$chance-$randomized",
        name = name,
        chance = chance,
        image = image,
        randomized = randomized,
    )
}

private fun MonumentSpawns.hasContent(): Boolean {
    return listOfNotNull(container, collectable, scientist, vehicle).any { it.isNotEmpty() }
}

private fun MonumentMiningModel.hasContent(): Boolean {
    return item != null || !productionItems.isNullOrEmpty() || timePerFuelSeconds != null
}
