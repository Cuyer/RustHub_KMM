package pl.cuyer.rusthub.presentation.features.mechanics

import androidx.compose.runtime.Immutable
import dev.icerock.moko.resources.StringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
data class MechanicsPageUi(
    val id: String,
    val title: StringResource,
    val summary: StringResource,
    val metrics: ImmutableList<MechanicMetricUi> = persistentListOf(),
    val groups: ImmutableList<MechanicGroupUi> = persistentListOf(),
)

@Immutable
data class MechanicMetricUi(val label: StringResource, val value: String)

@Immutable
data class MechanicGroupUi(
    val id: String,
    val title: String,
    val summary: String? = null,
    val metrics: ImmutableList<MechanicMetricUi> = persistentListOf(),
    val rows: ImmutableList<MechanicRowUi> = persistentListOf(),
    val initiallyExpanded: Boolean = true,
    val image: String? = null,
)

@Immutable
data class MechanicRowUi(
    val id: String,
    val title: String,
    val image: String? = null,
    val subtitle: String? = null,
    val value: String? = null,
    val metrics: ImmutableList<MechanicMetricUi> = persistentListOf(),
)
