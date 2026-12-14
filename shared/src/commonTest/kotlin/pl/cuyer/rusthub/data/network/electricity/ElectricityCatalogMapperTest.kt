package pl.cuyer.rusthub.data.network.electricity

import pl.cuyer.rusthub.data.network.electricity.CatalogJsonFixtures.AND_SWITCH
import pl.cuyer.rusthub.data.network.electricity.CatalogJsonFixtures.POOL
import pl.cuyer.rusthub.data.network.electricity.CatalogJsonFixtures.WATER_PUMP
import pl.cuyer.rusthub.data.network.electricity.CatalogJsonFixtures.andSwitch
import pl.cuyer.rusthub.data.network.electricity.CatalogJsonFixtures.json
import pl.cuyer.rusthub.data.network.electricity.CatalogJsonFixtures.waterPump
import pl.cuyer.rusthub.data.network.electricity.mapper.toComponentOrNull
import pl.cuyer.rusthub.data.network.electricity.mapper.toComponents
import pl.cuyer.rusthub.data.network.electricity.model.ElectricityCatalogItemDto
import pl.cuyer.rusthub.data.network.electricity.model.ElectricityCatalogResponseDto
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.IoPort
import pl.cuyer.rusthub.domain.model.electricity.PortDirection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class ElectricityCatalogMapperTest {

    private fun item(text: String): ElectricityCatalogItemDto =
        json.decodeFromString(ElectricityCatalogItemDto.serializer(), text)

    /** One item with a single port and no `types`. */
    private fun port(
        type: String = "Fluidic",
        direction: String = "Output",
        name: String = "Water Output",
    ): ElectricityCatalogItemDto = item(
        """{"id":1,"short_name":"test.port","io":{"connections":""" +
            """[{"type":"$type","direction":"$direction","name":"$name"}]}}""",
    )

    @Test
    fun `maps the water pump with both kinds and its numbers`() {
        assertEquals(waterPump, item(WATER_PUMP).toComponentOrNull())
    }

    @Test
    fun `keeps the catalog port order`() {
        val component = item(AND_SWITCH).toComponentOrNull()

        assertEquals(listOf("Input A", "Input B"), component?.inputs?.map { it.name })
        assertEquals(listOf("Power Out"), component?.outputs?.map { it.name })
    }

    @Test
    fun `matches kinds and directions ignoring case`() {
        assertEquals(
            listOf(IoPort("Water Output", PortDirection.OUTPUT, IoKind.FLUID)),
            port(type = "fluidic", direction = "OUTPUT").toComponentOrNull()?.ports,
        )
    }

    @Test
    fun `drops an item with an unknown port kind`() {
        assertNull(port(type = "Pneumatic").toComponentOrNull())
    }

    @Test
    fun `drops the whole item when one of several ports is unknown`() {
        // Dropping only the unreadable port would shift the game's slot order (spec §2).
        val pump = WATER_PUMP.replace(
            "\"type\":\"Fluidic\",\"direction\":\"Output\"",
            "\"type\":\"Pneumatic\",\"direction\":\"Output\"",
        )
        assertNotEquals(WATER_PUMP, pump)

        assertNull(item(pump).toComponentOrNull())
        assertEquals(
            listOf(andSwitch),
            ElectricityCatalogResponseDto(listOf(item(pump), item(AND_SWITCH))).toComponents(),
        )
    }

    @Test
    fun `drops an item with an unknown direction`() {
        assertNull(port(direction = "Both").toComponentOrNull())
    }

    @Test
    fun `drops an item with a blank port name`() {
        assertNull(port(name = " ").toComponentOrNull())
    }

    @Test
    fun `drops an item without ports`() {
        assertNull(item(POOL).toComponentOrNull())
    }

    @Test
    fun `drops an item without a short name`() {
        val withoutShortName = WATER_PUMP.replace("\"short_name\":\"waterpump\",", "")

        assertNull(item(withoutShortName).toComponentOrNull())
    }

    @Test
    fun `drops an item whose types list an unknown kind`() {
        val text = """{"id":1,"short_name":"test.types","io":{"types":["Pneumatic"],""" +
            """"connections":[{"type":"Electric","direction":"Input","name":"Power In"}]}}"""

        assertNull(item(text).toComponentOrNull())
    }

    @Test
    fun `takes the kinds from the ports when types are missing`() {
        assertEquals(setOf(IoKind.FLUID), port().toComponentOrNull()?.kinds)
    }

    @Test
    fun `falls back to the short name when the name is missing`() {
        assertEquals("test.port", port().toComponentOrNull()?.name)
    }

    @Test
    fun `toComponents keeps what it can read and the first of a repeated short name`() {
        val renamedPump = WATER_PUMP.replace("\"Water Pump\"", "\"Other\"")
        val response = json.decodeFromString(
            ElectricityCatalogResponseDto.serializer(),
            """{"items":[$AND_SWITCH,$POOL,$WATER_PUMP,$renamedPump]}""",
        )

        assertEquals(listOf(andSwitch, waterPump), response.toComponents())
    }
}
