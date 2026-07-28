package pl.cuyer.rusthub.data.network.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Wipe cadence as the API reports it.
 *
 * [UNKNOWN] is not a value the server sends — it is where a cadence this build
 * does not recognise lands. Without it a single new constant added server-side
 * would throw while parsing the server list and the filter options on every
 * installed app: kotlinx.serialization rejects unknown enum constants outright,
 * and `ignoreUnknownKeys` only covers unknown *keys*. Filter options are the
 * sharpest edge — `wipe_schedules` is a non-null list, so one unrecognised
 * entry fails the whole response.
 *
 * Mappers drop [UNKNOWN] rather than surface it, so an older build quietly
 * ignores cadences it has no name for instead of breaking.
 */
@Serializable(with = WipeScheduleDtoSerializer::class)
enum class WipeScheduleDto {
    DAILY,
    TWICE_WEEKLY,
    WEEKLY,
    BIWEEKLY,
    MONTHLY,
    UNKNOWN
}

private object WipeScheduleDtoSerializer : KSerializer<WipeScheduleDto> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("WipeScheduleDto", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): WipeScheduleDto {
        val name = decoder.decodeString()
        return WipeScheduleDto.entries.firstOrNull { it.name == name } ?: WipeScheduleDto.UNKNOWN
    }

    override fun serialize(encoder: Encoder, value: WipeScheduleDto) {
        encoder.encodeString(value.name)
    }
}
