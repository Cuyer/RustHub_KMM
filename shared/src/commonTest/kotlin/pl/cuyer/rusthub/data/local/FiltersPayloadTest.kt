package pl.cuyer.rusthub.data.local

import pl.cuyer.rusthub.data.local.mapper.PayloadJson
import pl.cuyer.rusthub.data.local.mapper.toPayload
import pl.cuyer.rusthub.data.local.mapper.toServerQuery
import pl.cuyer.rusthub.data.local.payload.FiltersPayload
import pl.cuyer.rusthub.domain.model.Order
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
}
