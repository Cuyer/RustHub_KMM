package pl.cuyer.rusthub.ui.feature.electricity.editor

import pl.cuyer.rusthub.domain.model.electricity.ConveyorFilter
import pl.cuyer.rusthub.domain.model.electricity.ConveyorMode
import pl.cuyer.rusthub.domain.model.electricity.ConveyorSettings
import kotlin.test.Test
import kotlin.test.assertEquals

class PipeCarriesTest {

    private fun carries(settings: ConveyorSettings?) = pipeCarriesText(
        settings = settings,
        name = { it.item ?: "?" },
        everything = "everything",
        allOf = { "all of $it" },
        except = { "all but $it" },
    )

    @Test
    fun `a pipe with no filters carries everything in every mode`() {
        assertEquals("everything", carries(null))
        for (mode in ConveyorMode.entries) {
            assertEquals("everything", carries(ConveyorSettings(mode = mode)), mode.name)
        }
    }

    @Test
    fun `a pipe names its filters as the mode reads them`() {
        val ores = listOf(ConveyorFilter("metal.ore"), ConveyorFilter("sulfur.ore"))

        assertEquals("metal.ore, sulfur.ore", carries(ConveyorSettings(filters = ores)))
        assertEquals(
            "all but metal.ore, sulfur.ore",
            carries(ConveyorSettings(mode = ConveyorMode.EXCEPT, filters = ores)),
        )
        assertEquals(
            "all of metal.ore, sulfur.ore",
            carries(ConveyorSettings(mode = ConveyorMode.ALL, filters = ores)),
        )
    }
}
