package pl.cuyer.rusthub.presentation.model

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import pl.cuyer.rusthub.domain.model.Order
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.presentation.features.server.ServerAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FilterUiTest {
    @Test
    fun keepsOfficialFilterWhenModdedIsUnset() {
        val selection = normalizeServerTypeFilters(
            official = true,
            modded = false,
        )

        assertTrue(selection.officialChecked)
        assertFalse(selection.moddedChecked)
    }

    @Test
    fun keepsModdedFilterWhenOfficialIsUnset() {
        val selection = normalizeServerTypeFilters(
            official = false,
            modded = true,
        )

        assertFalse(selection.officialChecked)
        assertTrue(selection.moddedChecked)
    }

    @Test
    fun prefersModdedWhenPersistedFiltersContainBothValues() {
        val selection = normalizeServerTypeFilters(
            official = true,
            modded = true,
        )

        assertNull(selection.official)
        assertTrue(selection.moddedChecked)
    }

    @Test
    fun keepsUnsetFiltersUnset() {
        val selection = normalizeServerTypeFilters(
            official = null,
            modded = null,
        )

        assertNull(selection.official)
        assertNull(selection.modded)
    }

    private fun boxes(official: Boolean = false, modded: Boolean = false, verified: Boolean = false) =
        persistentListOf(
            FilterCheckboxOption("Official", official),
            FilterCheckboxOption("Modded", modded),
            FilterCheckboxOption("Verified", verified),
        )

    @Test
    fun verifiedCheckboxMapsToQueryVerifiedTrue() {
        assertEquals(true, boxes(verified = true).verifiedSelection())
        assertNull(boxes(verified = false).verifiedSelection())
        // A filter saved before Verified existed has only the two type boxes.
        assertNull(persistentListOf(FilterCheckboxOption("Official", true)).verifiedSelection())
    }

    @Test
    fun togglingVerifiedDoesNotClearOfficialOrModded() {
        val withOfficial = boxes(official = true).withCheckbox(CHECKBOX_VERIFIED, true)
        assertEquals(listOf(true, false, true), withOfficial?.map { it.isChecked })
        val withModded = boxes(modded = true, verified = true).withCheckbox(CHECKBOX_VERIFIED, false)
        assertEquals(listOf(false, true, false), withModded?.map { it.isChecked })
    }

    @Test
    fun checkingOfficialStillClearsModdedButKeepsVerified() {
        val result = boxes(modded = true, verified = true).withCheckbox(CHECKBOX_OFFICIAL, true)
        assertEquals(listOf(true, false, true), result?.map { it.isChecked })
        val back = boxes(official = true, verified = true).withCheckbox(CHECKBOX_MODDED, true)
        assertEquals(listOf(false, true, true), back?.map { it.isChecked })
    }

    @Test
    fun settingACheckboxToItsCurrentValueIsNoChange() {
        assertNull(boxes(verified = true).withCheckbox(CHECKBOX_VERIFIED, true))
        assertNull(boxes().withCheckbox(7, true))
    }

    private val rank = Order.selectable.indexOf(Order.RANK)
    private val players = Order.selectable.indexOf(Order.PLAYER_COUNT)

    @Test
    fun lastWipeIsTheSortWhileNoOtherIsPicked() {
        val sort = FilterSortOption()
        assertEquals(listOf(DEFAULT_SORT), sort.selected)
        assertEquals(sort, sort.toggled(DEFAULT_SORT))

        val picked = sort.toggled(rank).toggled(players)
        assertEquals(listOf(rank, players), picked.selected)
        assertEquals(sort, picked.toggled(rank).toggled(players))
        assertEquals(sort, picked.toggled(DEFAULT_SORT))
    }

    @Test
    fun storedSortsLightTheirChipsInPriorityOrder() {
        assertEquals(listOf(DEFAULT_SORT), null.toSortSelection())
        assertEquals(listOf(DEFAULT_SORT), listOf(Order.WIPE).toSortSelection())
        assertEquals(
            listOf(players, rank),
            listOf(Order.PLAYER_COUNT, Order.WIPE, Order.RANK).toSortSelection(),
        )
    }

    private fun opened(ranking: Int?, filter: ServerFilter = ServerFilter.ALL) = FilterUi(
        ranges = persistentListOf(
            FilterRangeOption("Players", 800, null),
            FilterRangeOption("Group", 6, null),
            FilterRangeOption(
                label = "Ranking",
                max = 20_000,
                value = ranking,
                buckets = FilterBuckets.ranking(20_000) { "Top $it" },
            ),
        ),
        sort = FilterSortOption(options = Order.selectable.map { it.name }.toImmutableList()),
        filter = filter,
    ).withDerivedUi()

    @Test
    fun activeChipsNameWhatTheListOpensOnAndTheCapCounts() {
        val filters = opened(ranking = 500)
        assertEquals(listOf("WIPE", "Top 500"), filters.activeChips.map { it.label })
        // The default sort has nothing to take away; the cap does.
        assertNull(filters.activeChips.first().removeAction)
        assertEquals(
            ServerAction.OnRangeChange(RANGE_RANKING, null),
            filters.activeChips.last().removeAction,
        )
        assertEquals(1, filters.activeFiltersCount())
        assertEquals(1, opened(ranking = 100).activeFiltersCount())
        assertEquals(0, opened(ranking = null).activeFiltersCount())
    }

    @Test
    fun followedListsShowNoRankingCap() {
        val favourites = opened(ranking = 100, filter = ServerFilter.FAVOURITES)
        assertEquals(listOf("WIPE"), favourites.activeChips.map { it.label })
        assertEquals(0, favourites.activeFiltersCount())
    }
}
