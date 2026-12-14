package pl.cuyer.rusthub

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalSerializationApi::class)
class UserPreferencesProtoTest {

    @Test
    fun `the Base segment survives a proto round trip`() {
        val bytes = ProtoBuf.encodeToByteArray(UserPreferencesProto(baseSegmentFarming = true))

        val decoded = ProtoBuf.decodeFromByteArray<UserPreferencesProto>(bytes)

        assertEquals(true, decoded.baseSegmentFarming)
    }

    @Test
    fun `preferences saved before the field existed open Electricity`() {
        val bytes = ProtoBuf.encodeToByteArray(UserPreferencesProto(consoleRecommended = true))

        val decoded = ProtoBuf.decodeFromByteArray<UserPreferencesProto>(bytes)

        assertEquals(false, decoded.baseSegmentFarming)
        assertEquals(true, decoded.consoleRecommended)
    }
}
