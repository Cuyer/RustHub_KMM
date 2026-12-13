package pl.cuyer.rusthub.data.electricity.entity

import pl.cuyer.rusthub.data.electricity.CatalogFixtures.electricAndswitch
import kotlin.test.Test
import kotlin.test.assertEquals

/** Doc §7.11. */
class ANDSwitchTest {

    @Test
    fun `an and switch passes the larger input only when both are powered`() {
        assertEquals(listOf("0 off", "0 off", "0 off", "70 on"), gateTable(electricAndswitch))
    }

    @Test
    fun `an and switch consumes nothing and logs no power events`() {
        assertPassive(electricAndswitch)
    }
}
