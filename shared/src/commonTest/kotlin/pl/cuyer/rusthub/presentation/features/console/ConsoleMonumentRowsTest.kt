package pl.cuyer.rusthub.presentation.features.console

import pl.cuyer.rusthub.domain.model.ConsoleMonument
import kotlin.test.Test
import kotlin.test.assertEquals

class ConsoleMonumentRowsTest {

    @Test
    fun rowsSortByDisplayNameIgnoringCase() {
        // A case-sensitive sort would put every capitalised name before "airfield".
        val rows = consoleMonumentRows(
            monuments = listOf(
                ConsoleMonument("satellite-dish", 1),
                ConsoleMonument("airfield", 1),
                ConsoleMonument("bandit-camp", 1),
            ),
            names = mapOf(
                "satellite-dish" to "Satellite Dish",
                "airfield" to "airfield",
                "bandit-camp" to "Bandit Camp",
            ),
        )

        assertEquals(listOf("airfield", "Bandit Camp", "Satellite Dish"), rows.map { it.name })
    }

    @Test
    fun missingTranslationFallsBackToTheSlugName() {
        val rows = consoleMonumentRows(
            monuments = listOf(ConsoleMonument("large-oil-rig", 1)),
            names = emptyMap(),
        )

        assertEquals(ConsoleMonumentRowUi(slug = "large-oil-rig", name = "Large Oil Rig", count = 1), rows.single())
    }

    @Test
    fun countsAreKept() {
        val rows = consoleMonumentRows(
            monuments = listOf(ConsoleMonument("lighthouse", 2), ConsoleMonument("airfield", 1)),
            names = mapOf("lighthouse" to "Lighthouse", "airfield" to "Airfield"),
        )

        assertEquals(listOf("airfield" to 1, "lighthouse" to 2), rows.map { it.slug to it.count })
    }
}
