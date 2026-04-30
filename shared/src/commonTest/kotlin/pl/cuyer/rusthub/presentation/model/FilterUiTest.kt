package pl.cuyer.rusthub.presentation.model

import kotlin.test.Test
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
}
