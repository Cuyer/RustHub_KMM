package pl.cuyer.rusthub.presentation.features.monument

import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.CctvCamera
import pl.cuyer.rusthub.domain.model.Monument
import pl.cuyer.rusthub.domain.model.MonumentPuzzle
import pl.cuyer.rusthub.domain.model.MonumentSpawns
import pl.cuyer.rusthub.domain.model.PuzzleRequirement
import pl.cuyer.rusthub.domain.model.SpawnGroup
import pl.cuyer.rusthub.domain.model.UsableEntity
import pl.cuyer.rusthub.presentation.model.DetailUi
import pl.cuyer.rusthub.domain.model.Mining as MonumentMiningModel

@Immutable
data class MonumentDetailsState(
    val monument: Monument? = null,
    val isLoading: Boolean = true,
    val slug: String? = null,
    val attributeDetails: ImmutableList<DetailUi> = persistentListOf(),
    val pages: ImmutableList<MonumentDetailsPageUi> = persistentListOf(),
)

@Immutable
sealed class MonumentDetailsPageUi(val title: StringResource) {
    data class Map(val mapUrls: List<String>) :
        MonumentDetailsPageUi(SharedRes.strings.map)

    data class Attributes(val details: ImmutableList<DetailUi>) :
        MonumentDetailsPageUi(SharedRes.strings.attributes)

    data class Spawns(val spawns: MonumentSpawns) :
        MonumentDetailsPageUi(SharedRes.strings.spawns)

    data class CctvCameras(val cameras: ImmutableList<CctvCamera>) :
        MonumentDetailsPageUi(SharedRes.strings.cctv_cameras)

    data class UsableEntities(val entities: List<UsableEntity>) :
        MonumentDetailsPageUi(SharedRes.strings.usable_entities)

    data class MiningSection(val mining: MonumentMiningModel) :
        MonumentDetailsPageUi(SharedRes.strings.mining)

    data class PuzzlesSection(val puzzles: ImmutableList<MonumentPuzzleUi>) :
        MonumentDetailsPageUi(SharedRes.strings.puzzles)
}

@Immutable
data class MonumentPuzzleUi(
    val needToBring: ImmutableList<PuzzleRequirement> = persistentListOf(),
    val needToActivate: ImmutableList<PuzzleRequirement> = persistentListOf(),
    val entityGroups: ImmutableList<SpawnGroup> = persistentListOf(),
)

internal fun Monument.toMonumentDetailsPages(
    attributeDetails: ImmutableList<DetailUi>
): ImmutableList<MonumentDetailsPageUi> {
    return buildList {
        attributeDetails.takeIf { it.isNotEmpty() }
            ?.let { add(MonumentDetailsPageUi.Attributes(it)) }
        spawns?.takeIf { it.hasContent() }?.let { add(MonumentDetailsPageUi.Spawns(it)) }
        cctvCameras?.takeIf { it.isNotEmpty() }
            ?.let { add(MonumentDetailsPageUi.CctvCameras(it.toImmutableList())) }
        usableEntities?.takeIf { it.isNotEmpty() }
            ?.let { add(MonumentDetailsPageUi.UsableEntities(it)) }
        mining?.takeIf { it.hasContent() }?.let { add(MonumentDetailsPageUi.MiningSection(it)) }
        puzzles
            ?.map(MonumentPuzzle::toUi)
            ?.takeIf { it.isNotEmpty() }
            ?.let { add(MonumentDetailsPageUi.PuzzlesSection(it.toImmutableList())) }
        mapUrls?.takeIf { it.isNotEmpty() }?.let { add(MonumentDetailsPageUi.Map(it)) }
    }.toImmutableList()
}

private fun MonumentPuzzle.toUi(): MonumentPuzzleUi {
    return MonumentPuzzleUi(
        needToBring = needToBring.orEmpty().toImmutableList(),
        needToActivate = needToActivate.orEmpty().toImmutableList(),
        entityGroups = entities.orEmpty().flatten().toImmutableList()
    )
}

private fun MonumentSpawns.hasContent(): Boolean {
    return listOfNotNull(container, collectable, scientist, vehicle).any { it.isNotEmpty() }
}

private fun MonumentMiningModel.hasContent(): Boolean {
    return item != null || !productionItems.isNullOrEmpty() || timePerFuelSeconds != null
}
