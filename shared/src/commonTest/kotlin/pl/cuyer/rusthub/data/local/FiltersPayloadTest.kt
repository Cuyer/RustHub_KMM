package pl.cuyer.rusthub.data.local

import database.FiltersEntity
import pl.cuyer.rusthub.data.local.mapper.PayloadJson
import pl.cuyer.rusthub.data.local.mapper.toPayload
import pl.cuyer.rusthub.data.local.mapper.toServerQuery
import pl.cuyer.rusthub.data.local.payload.FiltersPayload
import pl.cuyer.rusthub.domain.model.Order
import pl.cuyer.rusthub.domain.model.Region
import pl.cuyer.rusthub.domain.model.ServerFilter
import pl.cuyer.rusthub.domain.model.ServerQuery
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FiltersPayloadTest {
    @Test
    fun payloadRoundTripsVerified() {
        val query = ServerQuery(official = true, verified = true, orders = listOf(Order.PLAYER_COUNT))
        val json = PayloadJson.encodeToString(FiltersPayload.serializer(), query.toPayload())
        assertEquals(query, PayloadJson.decodeFromString(FiltersPayload.serializer(), json).toServerQuery())
    }

    @Test
    fun payloadSavedBeforeVerifiedExistedDecodesToNull() {
        val old = """{"official":true,"orders":["PLAYER_COUNT"]}"""
        val query = PayloadJson.decodeFromString(FiltersPayload.serializer(), old).toServerQuery()
        assertNull(query.verified)
        assertEquals(true, query.official)
    }

    private fun row(payload: String) = FiltersEntity(id = "default", payload = payload).toServerQuery()

    @Test
    fun rowNobodyTouchedTakesTheNewDefaultAndKeepsItsTab() {
        assertEquals(ServerQuery.Default, row("{}"))
        assertEquals(
            ServerQuery.Default.copy(filter = ServerFilter.FAVOURITES),
            row("""{"filter":"FAVOURITES"}"""),
        )
    }

    @Test
    fun rowWithAPickKeepsShowingWhatWasPicked() {
        assertEquals(ServerQuery(region = Region.EUROPE), row("""{"region":"EUROPE"}"""))
        assertEquals(ServerQuery(orders = listOf(Order.RANK)), row("""{"order":"RANK"}"""))
        assertEquals(
            ServerQuery(orders = listOf(Order.NEXT_WIPE)),
            row("""{"filter":"WIPING_SOON"}"""),
        )
    }

    @Test
    fun takingTheTop500OffIsRemembered() {
        val withoutCap = ServerQuery.Default.copy(ranking = null)
        val json = PayloadJson.encodeToString(FiltersPayload.serializer(), withoutCap.toPayload())
        assertEquals(withoutCap, row(json))
    }
}
