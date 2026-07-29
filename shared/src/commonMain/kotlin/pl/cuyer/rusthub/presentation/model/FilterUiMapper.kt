package pl.cuyer.rusthub.presentation.model

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.SharedRes
import pl.cuyer.rusthub.domain.model.Order
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.model.ServerQuery
import pl.cuyer.rusthub.domain.model.displayName
import pl.cuyer.rusthub.util.StringProvider

fun ServerQuery?.toUi(
    stringProvider: StringProvider,
    maps: List<String> = emptyList(),
    flags: List<String> = emptyList(),
    regions: List<String> = emptyList(),
    difficulties: List<String> = emptyList(),
    schedules: List<String> = emptyList(),
    playerCount: Int,
    groupLimit: Int,
    ranking: Int
): FilterUi {

    val serverTypeFilters = normalizeServerTypeFilters(
        official = this?.official,
        modded = this?.modded,
    )

    return FilterUi(
        lists = persistentListOf(
            FilterDropdownOption(
                label = stringProvider.get(SharedRes.strings.map),
                options = maps.toImmutableList(),
                selectedIndex = maps.indexOf(this?.map?.displayName ?: "").takeIf { it >= 0 }
            ),
            FilterDropdownOption(
                label = stringProvider.get(SharedRes.strings.country),
                options = flags.toImmutableList(),
                selectedIndex = flags.indexOf(this?.flag?.displayName ?: "").takeIf { it >= 0 }
            ),
            FilterDropdownOption(
                label = stringProvider.get(SharedRes.strings.region),
                options = regions.toImmutableList(),
                selectedIndex = regions.indexOf(this?.region?.displayName(stringProvider) ?: "").takeIf { it >= 0 }
            ),
            FilterDropdownOption(
                label = stringProvider.get(SharedRes.strings.difficulty),
                options = difficulties.toImmutableList(),
                selectedIndex = difficulties.indexOf(this?.difficulty?.displayName ?: "").takeIf { it >= 0 }
            ),
            FilterDropdownOption(
                label = stringProvider.get(SharedRes.strings.wipe_schedule),
                options = schedules.toImmutableList(),
                selectedIndex = schedules.indexOf(this?.wipeSchedule?.displayName(stringProvider) ?: "").takeIf { it >= 0 }
            )
        ),
        sort = FilterSortOption(
            label = stringProvider.get(SharedRes.strings.order),
            options = Order.selectable.map { it.displayName(stringProvider) }.toImmutableList(),
            // Drops keys that are no longer offered (e.g. a persisted WIPE):
            // absent from the chips, they fall back to the default sort.
            selected = this?.orders
                ?.map { Order.selectable.indexOf(it) }
                ?.filter { it >= 0 }
                ?.toImmutableList()
                ?: persistentListOf(),
        ),
        checkboxes = persistentListOf(
            FilterCheckboxOption(
                label = stringProvider.get(SharedRes.strings.official),
                isChecked = serverTypeFilters.officialChecked
            ),
            FilterCheckboxOption(
                label = stringProvider.get(SharedRes.strings.modded),
                isChecked = serverTypeFilters.moddedChecked
            )
        ),
        ranges = persistentListOf(
            FilterRangeOption(
                label = stringProvider.get(SharedRes.strings.max_player_count),
                max = playerCount,
                value = this?.playerCount?.toInt()
            ),
            FilterRangeOption(
                label = stringProvider.get(SharedRes.strings.group_limit),
                max = groupLimit,
                value = this?.groupLimit?.toInt()
            ),
            FilterRangeOption(
                label = stringProvider.get(SharedRes.strings.max_ranking),
                max = ranking,
                value = this?.ranking?.toInt()
            )
        ),
        filter = this?.filter ?: ServerFilter.ALL,
        // Localized once here; withDerivedUi only re-derives the selection.
        serverType = FilterServerTypeUi(
            options = persistentListOf(
                stringProvider.get(SharedRes.strings.all),
                stringProvider.get(SharedRes.strings.official),
                stringProvider.get(SharedRes.strings.modded),
            ),
        ),
    ).withDerivedUi()
}
