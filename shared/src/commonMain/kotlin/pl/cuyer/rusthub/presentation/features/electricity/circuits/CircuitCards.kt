package pl.cuyer.rusthub.presentation.features.electricity.circuits

import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent

/** A circuit as the Circuits tab lists it (doc §10.12). */
@Immutable
data class CircuitCard(
    val id: String,
    val name: String,
    val description: String,
    /** Up to four distinct parts' icons, in part order. */
    val icons: ImmutableList<String?>,
    val partCount: Int,
    /** Parts the cached catalog lacks; Insert leaves them out. */
    val missingCount: Int,
)

/** The cards for [circuits], their texts read through [resolve]. */
fun circuitCards(
    circuits: List<ElectricityCircuit>,
    catalog: Map<String, ElectricityComponent>,
    resolve: (StringResource) -> String,
): ImmutableList<CircuitCard> = circuits.map { circuit ->
    CircuitCard(
        id = circuit.id,
        name = resolve(circuit.name),
        description = resolve(circuit.description),
        icons = circuit.parts.map { it.shortName }.distinct().take(MAX_CARD_ICONS)
            .map { catalog[it]?.iconUrl }
            .toImmutableList(),
        partCount = circuit.parts.size,
        missingCount = circuit.parts.count { it.shortName !in catalog },
    )
}.toImmutableList()

/** Cards whose name holds [query], ignoring case and surrounding spaces; all when blank. */
fun List<CircuitCard>.search(query: String): List<CircuitCard> {
    val needle = query.trim()
    if (needle.isEmpty()) return this
    return filter { it.name.contains(needle, ignoreCase = true) }
}

private const val MAX_CARD_ICONS = 4
