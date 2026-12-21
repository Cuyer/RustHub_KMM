package pl.cuyer.rusthub.ui.feature.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.StorageItem
import kotlin.test.Test
import kotlin.test.assertEquals

class ItemPickerTest {

    private fun item(name: String) = StorageItem(name.lowercase(), name, null, 1000, null)

    private val items = listOf(
        "Advanced Scrap Tea", "Basic Scrap Tea", "Scrap", "Scrap Transport Helicopter", "Metal Ore",
    ).map(::item)

    @Test
    fun `an exact name comes first, then names that start with the search, then the rest`() {
        assertEquals(
            listOf("Scrap", "Scrap Transport Helicopter", "Advanced Scrap Tea", "Basic Scrap Tea"),
            pickerItems(items, " SCRAP ").map { it.name },
        )
    }

    @Test
    fun `an empty search lists every item by name, up to the limit`() {
        assertEquals(
            listOf("Advanced Scrap Tea", "Basic Scrap Tea"),
            pickerItems(items, "", limit = 2).map { it.name },
        )
    }
}
