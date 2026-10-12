package pl.cuyer.rusthub.presentation.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.barrels
import pl.cuyer.rusthub.chinook_drop_zone
import pl.cuyer.rusthub.crates
import pl.cuyer.rusthub.max_radiation_level
import pl.cuyer.rusthub.median_radiation_level
import pl.cuyer.rusthub.no
import pl.cuyer.rusthub.patrol_heli_crash
import pl.cuyer.rusthub.radiation
import pl.cuyer.rusthub.recyclers
import pl.cuyer.rusthub.safe_zone
import pl.cuyer.rusthub.scientists
import pl.cuyer.rusthub.tunnel_entrance
import pl.cuyer.rusthub.type
import pl.cuyer.rusthub.yes
import pl.cuyer.rusthub.domain.model.ItemAttribute
import pl.cuyer.rusthub.domain.model.MonumentAttributes
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.domain.model.toNameRes
import pl.cuyer.rusthub.util.StringProvider

@Immutable
data class DetailUi(
    val title: String,
    val value: String
)

fun List<ItemAttribute>.toDetailUi(stringProvider: StringProvider): ImmutableList<DetailUi> {
    return mapNotNull { attribute ->
        attribute.value?.let { value ->
            DetailUi(
                title = attribute.type.toNameRes(stringProvider),
                value = value
            )
        }
    }
        .sortedBy(DetailUi::title)
        .toImmutableList()
}

fun MonumentAttributes.toDetailUi(stringProvider: StringProvider): ImmutableList<DetailUi> {
    return buildList {
        type?.let {
            add(
                DetailUi(
                    title = stringProvider.get(SharedRes.strings.type),
                    value = it.displayName(stringProvider)
                )
            )
        }
        isSafezone?.let {
            add(
                DetailUi(
                    title = stringProvider.get(SharedRes.strings.safe_zone),
                    value = stringProvider.get(if (it) SharedRes.strings.yes else SharedRes.strings.no)
                )
            )
        }
        hasTunnelEntrance?.let {
            add(
                DetailUi(
                    title = stringProvider.get(SharedRes.strings.tunnel_entrance),
                    value = stringProvider.get(if (it) SharedRes.strings.yes else SharedRes.strings.no)
                )
            )
        }
        hasChinookDropZone?.let {
            add(
                DetailUi(
                    title = stringProvider.get(SharedRes.strings.chinook_drop_zone),
                    value = stringProvider.get(if (it) SharedRes.strings.yes else SharedRes.strings.no)
                )
            )
        }
        allowsPatrolHeliCrash?.let {
            add(
                DetailUi(
                    title = stringProvider.get(SharedRes.strings.patrol_heli_crash),
                    value = stringProvider.get(if (it) SharedRes.strings.yes else SharedRes.strings.no)
                )
            )
        }
        recyclers?.let {
            add(DetailUi(stringProvider.get(SharedRes.strings.recyclers), it.toString()))
        }
        barrels?.let {
            add(DetailUi(stringProvider.get(SharedRes.strings.barrels), it.toString()))
        }
        crates?.let {
            add(DetailUi(stringProvider.get(SharedRes.strings.crates), it.toString()))
        }
        scientists?.let {
            add(DetailUi(stringProvider.get(SharedRes.strings.scientists), it.toString()))
        }
        medianRadiationLevel?.let {
            add(
                DetailUi(
                    stringProvider.get(SharedRes.strings.median_radiation_level),
                    it.toString()
                )
            )
        }
        maxRadiationLevel?.let {
            add(
                DetailUi(
                    stringProvider.get(SharedRes.strings.max_radiation_level),
                    it.toString()
                )
            )
        }
        hasRadiation?.let {
            add(
                DetailUi(
                    title = stringProvider.get(SharedRes.strings.radiation),
                    value = stringProvider.get(if (it) SharedRes.strings.yes else SharedRes.strings.no)
                )
            )
        }
    }
        .sortedBy(DetailUi::title)
        .toImmutableList()
}
