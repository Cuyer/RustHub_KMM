package pl.cuyer.rusthub.presentation.features.electricity.circuits

import dev.icerock.moko.resources.StringResource
import pl.cuyer.rusthub.data.electricity.CatalogFixtures
import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import kotlin.test.Test
import kotlin.test.assertEquals

class CircuitCardsTest {

    private val catalog = CatalogFixtures.all

    /** English names by circuit, matched by identity: host tests merge no resources. */
    private val english = mapOf(
        "night_lights" to "Night lights",
        "solar_battery" to "Solar with a battery",
        "turret_defense" to "Turrets on a battery",
        "hbhf_alarm" to "HBHF alarm",
        "pad_trap" to "Pressure pad trap",
        "button_toggle" to "One button, on and off",
        "timer_light" to "Light on a timer",
        "smart_lights" to "Lights on a smart switch",
        "farm_sprinklers" to "Farm sprinklers",
        "sea_water" to "Fresh water from the sea",
        "sprinkler_switch" to "Sprinklers on a switch",
        "industrial_box_to_box" to "Box to box",
        "industrial_two_furnaces" to "Feed two furnaces",
        "industrial_ore_sorter" to "Ore sorter",
        "industrial_furnace_topup" to "Keep a furnace topped up",
    )

    private val resolve: (StringResource) -> String = { res ->
        val circuit = ElectricityCircuits.all.first { it.name === res || it.description === res }
        if (circuit.name === res) english.getValue(circuit.id) else "about ${circuit.id}"
    }

    private fun card(id: String, catalog: Map<String, ElectricityComponent> = this.catalog) =
        circuitCards(listOf(ElectricityCircuits.byId(id)!!), catalog, resolve).single()

    @Test
    fun `card counts parts and missing parts`() {
        val card = card("pad_trap", catalog - "electric.teslacoil")
        assertEquals(3, card.partCount)
        assertEquals(1, card.missingCount)
        assertEquals("Pressure pad trap", card.name)
        assertEquals("about pad_trap", card.description)
    }

    @Test
    fun `card shows up to four distinct icons`() {
        val card = card("smart_lights")
        assertEquals(4, card.icons.size)
        assertEquals(catalog.getValue("electric.solarpanel.large").iconUrl, card.icons.first())
    }

    @Test
    fun `circuit search matches names ignoring case and spaces`() {
        val cards = circuitCards(ElectricityCircuits.all, catalog, resolve)
        assertEquals(listOf("night_lights"), cards.search("  NIGHT ").map { it.id })
        assertEquals(ElectricityCircuits.all.size, cards.search(" ").size)
    }
}
