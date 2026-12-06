package pl.cuyer.rusthub.presentation.model

import kotlinx.collections.immutable.persistentListOf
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
}
